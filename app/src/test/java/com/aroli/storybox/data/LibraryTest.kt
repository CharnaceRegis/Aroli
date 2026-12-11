package com.aroli.storybox.data

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
}
