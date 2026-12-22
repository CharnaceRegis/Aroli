package com.aroli.storybox.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {

    private val account = LibraryCredentials("enfant@example.org", "secret-de-test")

    private fun multistatus(responses: String, head: String = "") =
        """<?xml version="1.0" encoding="utf-8"?>$head
        <D:multistatus xmlns:D="DAV:">$responses</D:multistatus>"""

    private fun folder(href: String) =
        """<D:response><D:href>$href</D:href><D:propstat><D:prop>
        <D:resourcetype><D:collection/></D:resourcetype>
        </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>"""

    private fun file(href: String, size: String) =
        """<D:response><D:href>$href</D:href><D:propstat><D:prop>
        <D:resourcetype/><D:getcontentlength>$size</D:getcontentlength>
        </D:prop><D:status>HTTP/1.1 200 OK</D:status></D:propstat></D:response>"""

    private fun names(vararg hrefs: String) =
        parseListing(multistatus(hrefs.joinToString("") { folder(it) }), LIBRARY_URL)!!.map { it.name }

    @Test
    fun `donne les enfants directs avec nom décodé, type et taille`() {
        val xml = multistatus(
            folder("/dav/Koofr/aroli/") +
                folder("/dav/Koofr/aroli/L'%C3%AEle%20au%20tr%C3%A9sor/") +
                file("/dav/Koofr/aroli/cover.jpg", "1234"),
        )

        assertEquals(
            listOf(
                LibraryEntry("L'île au trésor", isDirectory = true, size = null),
                LibraryEntry("cover.jpg", isDirectory = false, size = 1234),
            ),
            parseListing(xml, LIBRARY_URL),
        )
    }

    @Test
    fun `lit aussi un espace de noms par défaut`() {
        val xml = """<multistatus xmlns="DAV:"><response><href>/dav/Koofr/aroli/a.mp3</href>
            <propstat><prop><getcontentlength>7</getcontentlength></prop></propstat></response></multistatus>"""

        assertEquals(listOf(LibraryEntry("a.mp3", false, 7)), parseListing(xml, LIBRARY_URL))
    }

    @Test
    fun `refuse un DOCTYPE, une réponse trop grosse et un autre document`() {
        assertNull(parseListing(multistatus("", head = "<!DOCTYPE x>"), LIBRARY_URL))
        assertNull(parseListing(multistatus(" ".repeat(MAX_LISTING_BYTES.toInt())), LIBRARY_URL))
        assertNull(parseListing("<html><body>erreur</body></html>", LIBRARY_URL))
        assertNull(parseListing("pas du XML", LIBRARY_URL))
    }

    @Test
    fun `écarte ce qui sort du dossier demandé`() {
        assertEquals(
            listOf("bon"),
            names(
                "https://app.koofr.net/dav/Koofr/aroli/bon/",
                "https://example.org/dav/Koofr/aroli/ailleurs/",
                "http://app.koofr.net/dav/Koofr/aroli/en-clair/",
                "https://app.koofr.net:8443/dav/Koofr/aroli/autre-port/",
                "/dav/Koofr/autre/voisin/",
                "/dav/Koofr/aroli/livre/chapitre/",
                "/dav/Koofr/aroli/../prive/",
                "/dav/Koofr/aroli/%2e%2e/",
                "/dav/Koofr/",
            ),
        )
    }

    @Test
    fun `refuse les noms dangereux après décodage`() {
        assertEquals(
            emptyList<String>(),
            names(
                "/dav/Koofr/aroli/a%2Fb/",
                "/dav/Koofr/aroli/a%5Cb/",
                "/dav/Koofr/aroli/.cache/",
                "/dav/Koofr/aroli/a%0Ab/",
                "/dav/Koofr/aroli/a%00b/",
                "/dav/Koofr/aroli/%20/",
            ),
        )
    }

    @Test
    fun `pose le mot de passe pour Koofr en HTTPS seulement`() {
        val request = libraryRequest(LIBRARY_URL, account).build()

        assertNotNull(request.header("Authorization"))
        assertEquals("", request.url.username)
        assertEquals("", request.url.password)
        listOf(
            "http://app.koofr.net/dav/Koofr/aroli/",
            "https://example.org/dav/Koofr/aroli/",
            "https://app.koofr.net:8443/dav/Koofr/aroli/",
            "https://app.koofr.net.example.org/",
        ).forEach { url ->
            assertThrows(IllegalArgumentException::class.java) { libraryRequest(url.toHttpUrl(), account) }
        }
    }

    @Test
    fun `distingue les réponses de Koofr`() {
        fun listing(code: Int, body: String? = null) = libraryListing(code, body, LIBRARY_URL)

        assertEquals(LibraryListing.BadCredentials, listing(401))
        assertEquals(LibraryListing.BadCredentials, listing(403))
        assertEquals(LibraryListing.NoFolder, listing(404))
        assertEquals(LibraryListing.Failed(500), listing(500))
        assertEquals(LibraryListing.Failed(207), listing(207, "illisible"))
        assertEquals(LibraryListing.Failed(207), listing(207))
        assertEquals(LibraryListing.Success(emptyList()), listing(207, multistatus("")))
    }

    @Test
    fun `compte les livres, pas les fichiers isolés`() {
        fun message(vararg entries: LibraryEntry) = libraryMessage(LibraryListing.Success(entries.toList()))
        val book = LibraryEntry("livre", true, null)

        assertEquals("✓ 0 livre trouvé", message(LibraryEntry("seul.mp3", false, 1)))
        assertEquals("✓ 1 livre trouvé", message(book))
        assertEquals("✓ 2 livres trouvés", message(book, book))
    }

    private class Check(val result: LibraryCheck, val tried: String?, val saved: List<Pair<String, String>>)

    private fun check(typed: String, saved: String?, listing: LibraryListing): Check = runBlocking {
        var tried: String? = null
        val writes = mutableListOf<Pair<String, String>>()
        val result = checkLibraryAccount(
            email = account.email,
            typedPassword = typed,
            savedPassword = saved,
            list = { tried = it.password; listing },
            save = { email, password -> writes += email to password },
        )
        Check(result, tried, writes)
    }

    @Test
    fun `un compte refusé n'écrase pas celui enregistré`() {
        val failures = listOf(LibraryListing.BadCredentials, LibraryListing.NoNetwork, LibraryListing.NoFolder)
        failures.forEach { failure ->
            val refused = check(typed = "faute", saved = "secret-de-test", listing = failure)

            assertEquals(emptyList<Pair<String, String>>(), refused.saved)
            assertEquals(false, refused.result.ok)
            assertEquals(libraryMessage(failure), refused.result.message)
        }
    }

    @Test
    fun `un compte accepté est enregistré, champ vide compris`() {
        val accepted = LibraryListing.Success(emptyList())

        val typed = check(typed = "nouveau", saved = "ancien", listing = accepted)
        assertEquals("nouveau", typed.tried)
        assertEquals(listOf(account.email to "nouveau"), typed.saved)

        // Champ vide : on essaie l'enregistré, et le vide transmis le conserve.
        val kept = check(typed = " ", saved = "ancien", listing = accepted)
        assertEquals("ancien", kept.tried)
        assertEquals(listOf(account.email to " "), kept.saved)
        assertEquals(true, kept.result.ok)
    }

    @Test
    fun `sans aucun mot de passe, rien n'est envoyé`() {
        val none = check(typed = "", saved = null, listing = LibraryListing.NoNetwork)

        assertNull(none.tried)
        assertEquals("Saisir le mot de passe d'application", none.result.message)
    }

    private val plenty = 10L * 1024 * 1024 * 1024

    private fun entry(name: String, size: Long? = 3) = LibraryEntry(name, isDirectory = false, size = size)

    @Test
    fun `ne retient d'un livre que l'audio et les images`() {
        val entries = listOf(entry("01.MP3"), entry("cover.jpg"), entry("lisez-moi.txt"), LibraryEntry("bonus", true, null))

        assertEquals(listOf("01.MP3", "cover.jpg"), bookFiles(entries).map { it.name })
        assertEquals(emptyList<LibraryEntry>(), bookFiles(listOf(entry("cover.jpg"))))
    }

    @Test
    fun `choisit la couverture, nommée de préférence`() {
        assertEquals("Cover.png", coverName(listOf("b.jpg", "Cover.png", "01.mp3")))
        assertEquals("2.jpg", coverName(listOf("10.jpg", "2.jpg")))
        assertNull(coverName(listOf("01.mp3")))
    }

    @Test
    fun `refuse un livre de taille inconnue, nulle ou débordante`() {
        listOf(null, 0L, -1L).forEach { size ->
            assertThrows(IOException::class.java) {
                checkedSize(listOf(entry("a.mp3"), entry("b.mp3", size)), plenty)
            }
        }
        assertThrows(IOException::class.java) {
            checkedSize(listOf(entry("a.mp3", Long.MAX_VALUE), entry("b.mp3", Long.MAX_VALUE)), Long.MAX_VALUE)
        }
    }

    @Test
    fun `laisse 200 Mo libres sur la boîte`() {
        val book = listOf(entry("a.mp3", 100), entry("b.jpg", 20))

        assertEquals(120L, checkedSize(book, MIN_FREE_BYTES + 120))
        assertThrows(NotEnoughSpaceException::class.java) { checkedSize(book, MIN_FREE_BYTES + 119) }
    }

    private class FakeStorage : BookStorage {
        val log = mutableListOf<String>()
        val written = mutableMapOf<String, ByteArrayOutputStream>()
        override fun folders() = emptyList<BoxFolder>()
        override fun createFolder(name: String, parentId: String?) =
            (if (parentId == null) name else "$parentId/$name").also { log += "dossier $it" }
        override fun create(folderId: String, name: String): OutputStream {
            log += "fichier $folderId/$name"
            return ByteArrayOutputStream().also { written[name] = it }
        }
        override fun rename(folderId: String, name: String) {
            log += "renommer $folderId en $name"
        }
        override fun delete(folderId: String) {
            log += "effacer $folderId"
        }
    }

    private fun borrow(
        storage: FakeStorage,
        files: List<LibraryEntry>,
        received: Map<String, String>,
        onProgress: (Int) -> Unit = {},
    ) = borrowBook(storage, "L'île", files, plenty, { received.getValue(it.name).byteInputStream() }, onProgress)

    @Test
    fun `écrit la marque en premier et renomme quand tout est là`() {
        val storage = FakeStorage()
        val progress = mutableListOf<Int>()

        borrow(storage, listOf(entry("1.mp3", 3), entry("c.jpg", 1)), mapOf("1.mp3" to "abc", "c.jpg" to "d")) {
            progress += it
        }

        assertEquals(
            listOf(
                "dossier .L'île.part",
                "fichier .L'île.part/.aroli",
                "fichier .L'île.part/1.mp3",
                "fichier .L'île.part/c.jpg",
                "renommer .L'île.part en L'île",
            ),
            storage.log,
        )
        assertEquals("abc", storage.written.getValue("1.mp3").toString())
        assertEquals(listOf(75, 100), progress)
    }

    @Test
    fun `n'écrit pas plus qu'annoncé et ne garde rien d'un livre incomplet`() {
        listOf("abcd", "ab").forEach { received ->
            val storage = FakeStorage()

            assertThrows(IOException::class.java) {
                borrow(storage, listOf(entry("1.mp3", 3)), mapOf("1.mp3" to received))
            }

            assertTrue(storage.written.getValue("1.mp3").size() <= 3)
            assertFalse(storage.log.any { it.startsWith("renommer") })
            assertEquals("effacer .L'île.part", storage.log.last())
        }
    }

    @Test
    fun `un téléchargement annulé est effacé`() {
        val storage = FakeStorage()

        assertThrows(CancellationException::class.java) {
            borrow(storage, listOf(entry("1.mp3")), mapOf("1.mp3" to "abc")) { throw CancellationException() }
        }

        assertEquals("effacer .L'île.part", storage.log.last())
    }

    @Test
    fun `un livre refusé ne crée rien`() {
        val storage = FakeStorage()

        assertThrows(IOException::class.java) { borrow(storage, listOf(entry("1.mp3", null)), emptyMap()) }

        assertEquals(emptyList<String>(), storage.log)
    }

    private val choices = entry(ADVENTURE_CHOICES, 100)

    @Test
    fun `retient d'une aventure le JSON, les images et les chapitres`() {
        val root = listOf(choices, entry("cover.webp"), entry("intro.mp3"), LibraryEntry(ADVENTURE_CHAPTERS, true, null))

        val files = adventureFiles(root, listOf(entry("c1.mp3"), entry("fin_2.mp3")))

        assertEquals(listOf(ADVENTURE_CHOICES, "cover.webp", "c1.mp3", "fin_2.mp3"), files.map { it.name })
        assertEquals(listOf(null, null, ADVENTURE_CHAPTERS, ADVENTURE_CHAPTERS), files.map { it.folder })
        assertTrue(isAdventureListing(root))
        assertFalse(isAdventureListing(listOf(LibraryEntry(ADVENTURE_CHOICES, true, null), entry("a.mp3"))))
    }

    @Test
    fun `une aventure sans JSON ou sans chapitre n'est pas listée`() {
        assertEquals(emptyList<LibraryEntry>(), adventureFiles(listOf(choices), emptyList()))
        assertEquals(emptyList<LibraryEntry>(), adventureFiles(listOf(entry("cover.jpg")), listOf(entry("c1.mp3"))))
        assertEquals(
            emptyList<LibraryEntry>(),
            adventureFiles(listOf(LibraryEntry(ADVENTURE_CHOICES, true, null)), listOf(entry("c1.mp3"))),
        )
    }

    @Test
    fun `ignore les chapitres que la boîte ne lirait pas`() {
        val refused = listOf(
            "a b.mp3", "../x.mp3", "c1.MP3", "c1.ogg", "x.mp3.mp3", "c1.mp3.", "é.mp3", "${"a".repeat(65)}.mp3", ".mp3",
        ).map { entry(it) } + LibraryEntry("c2.mp3", true, null)

        assertEquals(listOf(ADVENTURE_CHOICES, "c1.mp3"), adventureFiles(listOf(choices), refused + entry("c1.mp3")).map { it.name })
        assertEquals(emptyList<LibraryEntry>(), adventureFiles(listOf(choices), refused))
        assertEquals(2, adventureFiles(listOf(choices), listOf(entry("${"a".repeat(64)}.mp3"))).size)
    }

    @Test
    fun `refuse un JSON annoncé au-delà de 64 Ko`() {
        val chapter = listOf(entry("c1.mp3"))

        assertEquals(2, adventureFiles(listOf(entry(ADVENTURE_CHOICES, MAX_ADVENTURE_BYTES.toLong())), chapter).size)
        assertEquals(
            emptyList<LibraryEntry>(),
            adventureFiles(listOf(entry(ADVENTURE_CHOICES, MAX_ADVENTURE_BYTES + 1L)), chapter),
        )
    }

    @Test
    fun `l'adresse d'un fichier passe par son sous-dossier`() {
        assertEquals(LIBRARY_URL.toString() + "Le%20phare/chapters/c1.mp3", bookUrl("Le phare", "c1.mp3", ADVENTURE_CHAPTERS).toString())
        assertEquals(LIBRARY_URL.toString() + "Le%20phare/chapters/", bookUrl("Le phare", folder = ADVENTURE_CHAPTERS).toString())
        assertEquals(LIBRARY_URL.toString() + "Le%20phare/c.jpg", bookUrl("Le phare", "c.jpg").toString())
        // Un nom piégé reste un seul segment, sous le livre.
        assertEquals(LIBRARY_URL.toString() + "L/chapters/..%2Fx", bookUrl("L", "../x", ADVENTURE_CHAPTERS).toString())
        assertEquals(LIBRARY_URL.toString() + "L/a%5Cb", bookUrl("L", "a\\b").toString())
    }

    @Test
    fun `emprunte une aventure avec ses chapitres dans leur dossier`() {
        val storage = FakeStorage()
        val files = adventureFiles(listOf(entry(ADVENTURE_CHOICES, 2)), listOf(entry("c1.mp3"), entry("c2.mp3")))

        borrow(storage, files, mapOf(ADVENTURE_CHOICES to "{}", "c1.mp3" to "abc", "c2.mp3" to "def"))

        assertEquals(
            listOf(
                "dossier .L'île.part",
                "fichier .L'île.part/.aroli",
                "fichier .L'île.part/choices.json",
                "dossier .L'île.part/chapters",
                "fichier .L'île.part/chapters/c1.mp3",
                "fichier .L'île.part/chapters/c2.mp3",
                "renommer .L'île.part en L'île",
            ),
            storage.log,
        )
        assertEquals("def", storage.written.getValue("c2.mp3").toString())
    }

    @Test
    fun `un chapitre incomplet efface toute l'aventure`() {
        val storage = FakeStorage()
        val files = adventureFiles(listOf(entry(ADVENTURE_CHOICES, 2)), listOf(entry("c1.mp3")))

        assertThrows(IOException::class.java) { borrow(storage, files, mapOf(ADVENTURE_CHOICES to "{}", "c1.mp3" to "ab")) }

        assertFalse(storage.log.any { it.startsWith("renommer") })
        assertEquals("effacer .L'île.part", storage.log.last())
    }

    @Test
    fun `refuse un sous-dossier autre que celui des chapitres`() {
        val storage = FakeStorage()

        assertThrows(IOException::class.java) {
            borrow(storage, listOf(entry("c1.mp3").copy(folder = "..")), mapOf("c1.mp3" to "abc"))
        }

        assertFalse(storage.log.any { it.contains("c1.mp3") })
        assertEquals("effacer .L'île.part", storage.log.last())
    }

    @Test
    fun `calcule l'état d'un livre d'après les dossiers de la boîte`() {
        val folders = listOf(
            BoxFolder("1", "LE LIVRE", marked = true),
            BoxFolder("2", "À la main", marked = false),
            BoxFolder("3", "Qui _ quoi_", marked = true),
        )
        fun state(book: String, downloading: String? = null) = bookState(book, folders, downloading)

        assertEquals(BookState.BORROWED, state("Le livre"))
        assertEquals(BookState.ON_BOX, state("à la main"))
        assertEquals(BookState.BORROWED, state("Qui : quoi?"))
        assertEquals(BookState.TO_TAKE, state("Autre"))
        assertEquals(BookState.DOWNLOADING, state("Autre", downloading = "Autre"))
    }

    @Test
    fun `raccourcit un nom trop long sans couper un caractère`() {
        assertEquals("é".repeat(120), localName("é".repeat(200)))
        assertEquals("a".repeat(239), localName("a".repeat(239) + "📖"))
    }

    @Test
    fun `la purge ne vise que les restes de l'appli`() {
        fun box(name: String, marked: Boolean = true) = BoxFolder(name, name, marked)
        val folders = listOf(
            box(".Reste.part"),
            box(".En cours.part"),
            box(".Copié.part", marked = false),
            box("Livre.part"),
            box(".cache"),
            box("Livre"),
        )

        assertEquals(listOf(".Reste.part"), partsToPurge(folders, downloading = "en cours").map { it.name })
    }

    /** Une boîte dont la racine change d'une lecture à l'autre. */
    private class FakeBox(var root: List<BoxFolder>) : BookStorage {
        val deleted = mutableListOf<String>()
        override fun folders() = root
        override fun createFolder(name: String, parentId: String?) = error("inutile ici")
        override fun create(folderId: String, name: String) = error("inutile ici")
        override fun rename(folderId: String, name: String) = error("inutile ici")
        override fun delete(folderId: String) {
            deleted += folderId
        }
    }

    @Test
    fun `seul un dossier marqué est retirable, même sous le même nom`() {
        val folders = listOf(
            BoxFolder("1", "LE LIVRE", marked = true),
            BoxFolder("2", "À la main", marked = false),
            BoxFolder("3", "Qui _ quoi_", marked = true),
        )

        assertEquals("1", removableFolder("Le livre", folders)?.id)
        assertEquals("3", removableFolder("Qui : quoi?", folders)?.id)
        assertNull(removableFolder("À la main", folders))
        assertNull(removableFolder("Autre", folders))
    }

    @Test
    fun `retirer efface le seul dossier du livre`() {
        val box = FakeBox(listOf(BoxFolder("1", "Autre", marked = true), BoxFolder("2", "Livre", marked = true)))

        removeBook(box, "Livre")

        assertEquals(listOf("2"), box.deleted)
    }

    @Test
    fun `retirer relit la marque juste avant d'effacer`() {
        val box = FakeBox(listOf(BoxFolder("1", "Livre", marked = true)))
        box.root = listOf(BoxFolder("1", "Livre", marked = false))  // changé depuis l'affichage

        removeBook(box, "Livre")

        assertEquals(emptyList<String>(), box.deleted)
    }

    @Test
    fun `ni un nom vide ni un point ne visent la racine`() {
        val box = FakeBox(listOf(BoxFolder("1", "Livre", marked = true)))

        listOf("", ".", "..", "Livre/..").forEach { removeBook(box, it) }

        assertEquals(emptyList<String>(), box.deleted)
    }

    @Test
    fun `sans Koofr, les livres empruntés restent affichés`() {
        val folders = listOf(
            BoxFolder("1", "Emprunté", marked = true),
            BoxFolder("2", "À la main", marked = false),
            BoxFolder("3", ".Reste.part", marked = true),
        )

        assertEquals(listOf("Emprunté"), borrowedOnly(emptyList(), folders))
        assertEquals("Pas de Wi-Fi", shelfMessage(LibraryListing.NoNetwork))
        assertEquals(libraryMessage(LibraryListing.NoFolder), shelfMessage(LibraryListing.NoFolder))
    }

    @Test
    fun `un livre en ligne n'est pas listé deux fois`() {
        val folders = listOf(BoxFolder("1", "Qui _ quoi_", marked = true), BoxFolder("2", "Disparu", marked = true))

        assertEquals(listOf("Disparu"), borrowedOnly(listOf("qui : quoi?"), folders))
    }

    @Test
    fun `la réponse de Koofr à podcasts_txt devient un catalogue, un repli ou une erreur`() {
        assertEquals(CatalogueResponse.Found("x"), catalogueResponse(200, "x"))
        assertEquals(CatalogueResponse.Missing, catalogueResponse(404, null))
        assertTrue(catalogueResponse(200, null) is CatalogueResponse.Failed)  // trop gros
        assertTrue(catalogueResponse(401, null) is CatalogueResponse.Failed)
        assertTrue(catalogueResponse(500, null) is CatalogueResponse.Failed)
    }
}
