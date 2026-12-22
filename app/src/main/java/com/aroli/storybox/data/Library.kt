package com.aroli.storybox.data

import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.StringReader
import java.util.concurrent.TimeUnit
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.w3c.dom.Element
import org.xml.sax.InputSource

/** Le dossier des livres sur Koofr : un sous-dossier par livre. */
val LIBRARY_URL: HttpUrl = "https://app.koofr.net/dav/Koofr/aroli/".toHttpUrl()

internal const val MAX_LISTING_BYTES = 2L * 1024 * 1024

private const val DAV = "DAV:"

private const val PROPFIND_BODY =
    """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/><d:getcontentlength/></d:prop></d:propfind>"""

/** Pas une data class : son toString() montrerait le mot de passe. */
class LibraryCredentials(val email: String, val password: String)

/** [folder] : sous-dossier du livre où va le fichier, null pour sa racine. Jamais lu sur le réseau. */
data class LibraryEntry(val name: String, val isDirectory: Boolean, val size: Long?, val folder: String? = null)

sealed interface LibraryListing {
    data class Success(val entries: List<LibraryEntry>) : LibraryListing
    data object BadCredentials : LibraryListing
    data object NoFolder : LibraryListing
    data object NoNetwork : LibraryListing
    data class Failed(val code: Int) : LibraryListing
}

/** Un nom venu du serveur devient un nom de dossier ou de fichier sur la boîte. */
fun isSafeName(name: String): Boolean =
    name.isNotBlank() && !name.startsWith(".") && name.none { it == '/' || it == '\\' || it.isISOControl() }

/** Lit la réponse à un PROPFIND sur [folder]. Renvoie null si elle est refusée ou illisible. */
fun parseListing(xml: String, folder: HttpUrl): List<LibraryEntry>? {
    // DOCTYPE refusé ici, comme pour les flux de podcasts : le parseur d'Android
    // n'accepte pas les réglages de durcissement.
    if (xml.length >= MAX_LISTING_BYTES || xml.contains("<!DOCTYPE", ignoreCase = true)) return null
    return try {
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val source = InputSource(StringReader(xml.removePrefix("\uFEFF")))
        val root = factory.newDocumentBuilder().parse(source).documentElement
        if (root.namespaceURI != DAV || root.localName != "multistatus") return null
        root.davElements("response").mapNotNull { parseEntry(it, folder) }
    } catch (e: Exception) {
        null
    } catch (e: StackOverflowError) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}

private fun parseEntry(response: Element, folder: HttpUrl): LibraryEntry? {
    val href = response.davElements("href").firstOrNull()?.textContent?.trim() ?: return null
    return LibraryEntry(
        name = childName(folder, href) ?: return null,
        isDirectory = response.davElements("collection").isNotEmpty(),
        size = response.davElements("getcontentlength").firstOrNull()?.textContent?.trim()?.toLongOrNull(),
    )
}

/** Le nom de l'enfant direct de [folder] que désigne [href], ou null. */
private fun childName(folder: HttpUrl, href: String): String? {
    val url = folder.resolve(href) ?: return null
    if (url.scheme != folder.scheme || url.host != folder.host || url.port != folder.port) return null
    // Segments décodés un à un : un %2F reste dans son segment et le nom est refusé.
    val parent = folder.pathSegments.dropLastWhile { it.isEmpty() }
    val path = url.pathSegments.dropLastWhile { it.isEmpty() }
    if (path.size != parent.size + 1 || path.subList(0, parent.size) != parent) return null
    return path.last().takeIf(::isSafeName)
}

private fun Element.davElements(name: String): List<Element> {
    val nodes = getElementsByTagNameNS(DAV, name)
    return (0 until nodes.length).map { nodes.item(it) as Element }
}

/** Le mot de passe part avec cette seule requête, et seulement vers Koofr en HTTPS. */
internal fun libraryRequest(url: HttpUrl, credentials: LibraryCredentials): Request.Builder {
    require(url.isHttps && url.host == LIBRARY_URL.host && url.port == LIBRARY_URL.port) {
        "adresse hors de la bibliothèque"
    }
    return Request.Builder()
        .url(url)
        .header("Authorization", Credentials.basic(credentials.email, credentials.password, Charsets.UTF_8))
}

// Client à part : celui des podcasts ne doit jamais voir le mot de passe.
private val libraryClient by lazy {
    OkHttpClient.Builder()
        .followSslRedirects(false)  // jamais de redirection vers HTTP
        .callTimeout(30, TimeUnit.SECONDS)
        .build()
}

/** Les livres et fichiers posés directement dans [folder]. */
suspend fun listLibrary(
    credentials: LibraryCredentials,
    folder: HttpUrl = LIBRARY_URL,
): LibraryListing = withContext(Dispatchers.IO) {
    val request = libraryRequest(folder, credentials)
        .header("Depth", "1")
        .method("PROPFIND", PROPFIND_BODY.toRequestBody("application/xml".toMediaType()))
        .build()
    try {
        libraryClient.newCall(request).execute().use { response ->
            // La taille se mesure à la lecture : Content-Length peut manquer ou mentir.
            val source = response.body?.source()
            val body = source?.takeUnless { it.request(MAX_LISTING_BYTES) }?.readUtf8()
            libraryListing(response.code, body, folder)
        }
    } catch (e: IOException) {
        LibraryListing.NoNetwork
    }
}

internal fun libraryListing(code: Int, body: String?, folder: HttpUrl): LibraryListing = when (code) {
    207 -> body?.let { parseListing(it, folder) }?.let { LibraryListing.Success(it) } ?: LibraryListing.Failed(code)
    401, 403 -> LibraryListing.BadCredentials
    404 -> LibraryListing.NoFolder
    else -> LibraryListing.Failed(code)
}

/** Ce que Koofr répond à la lecture de podcasts.txt, à la racine de aroli/. */
sealed interface CatalogueResponse {
    data class Found(val text: String) : CatalogueResponse
    data object Missing : CatalogueResponse
    data class Failed(val message: String) : CatalogueResponse
}

internal const val MAX_CATALOGUE_BYTES = 64L * 1024

internal fun catalogueResponse(code: Int, body: String?): CatalogueResponse = when (code) {
    200 -> body?.let { CatalogueResponse.Found(it) }
        ?: CatalogueResponse.Failed("podcasts.txt de Koofr trop gros ou illisible")
    404 -> CatalogueResponse.Missing
    401, 403 -> CatalogueResponse.Failed(libraryMessage(LibraryListing.BadCredentials))
    else -> CatalogueResponse.Failed(libraryMessage(LibraryListing.Failed(code)))
}

/** Lit podcasts.txt sur Koofr : le mot de passe passe par [libraryRequest], comme pour les livres. */
suspend fun fetchCatalogue(credentials: LibraryCredentials): CatalogueResponse = withContext(Dispatchers.IO) {
    val url = LIBRARY_URL.newBuilder().addPathSegment("podcasts.txt").build()
    val request = libraryRequest(url, credentials).build()
    try {
        libraryClient.newCall(request).execute().use { response ->
            // La taille se mesure à la lecture : Content-Length peut manquer ou mentir.
            val source = response.body?.source()?.takeIf { response.code == 200 }
            val body = source?.takeUnless { it.request(MAX_CATALOGUE_BYTES + 1) }?.readUtf8()
            catalogueResponse(response.code, body)
        }
    } catch (e: IOException) {
        CatalogueResponse.Failed(shelfMessage(LibraryListing.NoNetwork))
    }
}

/** Ce que le menu parent affiche après « Tester la connexion ». */
fun libraryMessage(listing: LibraryListing): String = when (listing) {
    is LibraryListing.Success -> {
        val books = listing.entries.count { it.isDirectory }
        "✓ $books ${if (books > 1) "livres trouvés" else "livre trouvé"}"
    }
    LibraryListing.BadCredentials -> "E-mail ou mot de passe d'application refusé"
    LibraryListing.NoFolder -> "Dossier « aroli » introuvable dans Koofr"
    LibraryListing.NoNetwork -> "Pas de connexion à Koofr : vérifier le Wi-Fi"
    is LibraryListing.Failed -> "Réponse de Koofr illisible (code ${listing.code})"
}

/** Résultat de « Tester la connexion » ; [ok] dit que Koofr a accepté le compte. */
class LibraryCheck(val message: String, val ok: Boolean)

/**
 * Essaie le mot de passe saisi ou, à défaut, celui déjà enregistré.
 * N'enregistre que si Koofr l'accepte : une faute de frappe n'écrase pas le bon.
 */
suspend fun checkLibraryAccount(
    email: String,
    typedPassword: String,
    savedPassword: String?,
    list: suspend (LibraryCredentials) -> LibraryListing,
    save: suspend (email: String, password: String) -> Unit,
): LibraryCheck {
    val secret = typedPassword.trim().ifEmpty { savedPassword.orEmpty() }
    if (secret.isEmpty()) return LibraryCheck("Saisir le mot de passe d'application", ok = false)
    val listing = list(LibraryCredentials(email.trim(), secret))
    val ok = listing is LibraryListing.Success
    if (ok) save(email, typedPassword)
    return LibraryCheck(libraryMessage(listing), ok)
}

/** Fichier posé dans chaque dossier créé par l'appli : sans lui, rien n'est effaçable. */
internal const val MARKER = ".aroli"

// Caractères qu'Android remplace par « _ » dans un nom de fichier.
private const val FORBIDDEN = "\"*/:<>?\\|"

// Marge sous les 255 octets d'un nom, pour le « . » et le « .part » ajoutés.
private const val MAX_NAME_BYTES = 240

private fun extensionOf(name: String) = name.substringAfterLast('.', "").lowercase()

/** Les fichiers à emprunter : audio et images, ou rien si le livre n'a pas d'audio. */
fun bookFiles(entries: List<LibraryEntry>): List<LibraryEntry> {
    val files = entries.filter { !it.isDirectory }
    if (files.none { extensionOf(it.name) in SUPPORTED_AUDIO_EXTENSIONS }) return emptyList()
    return files.filter { extensionOf(it.name) in SUPPORTED_AUDIO_EXTENSIONS + SUPPORTED_IMAGE_EXTENSIONS }
}

/** Le livre est une aventure : même règle que sur la boîte. */
fun isAdventureListing(entries: List<LibraryEntry>): Boolean =
    entries.any { !it.isDirectory && it.name == ADVENTURE_CHOICES }

/**
 * Les fichiers d'une aventure : `choices.json`, les images et les chapitres lisibles sur la boîte,
 * ou rien s'il manque `choices.json` ou tout chapitre. Le JSON n'est pas lu ici.
 */
fun adventureFiles(root: List<LibraryEntry>, chapters: List<LibraryEntry>): List<LibraryEntry> {
    val choices = root.firstOrNull { !it.isDirectory && it.name == ADVENTURE_CHOICES } ?: return emptyList()
    if ((choices.size ?: 0) > MAX_ADVENTURE_BYTES) return emptyList()
    // Mêmes noms que la lecture locale : « <id>.mp3 », en minuscules.
    val audio = chapters
        .filter { !it.isDirectory && it.name.endsWith(".mp3") && CHAPTER_ID.matches(it.name.removeSuffix(".mp3")) }
        .map { it.copy(folder = ADVENTURE_CHAPTERS) }
    if (audio.isEmpty()) return emptyList()
    val images = root.filter { !it.isDirectory && extensionOf(it.name) in SUPPORTED_IMAGE_EXTENSIONS }
    return listOf(choices) + images + audio
}

/** Le nom que portera le dossier du livre : déjà tel qu'Android l'accepte. */
fun localName(book: String): String {
    var name = book.map { if (it in FORBIDDEN) '_' else it }.joinToString("")
    while (name.toByteArray().size > MAX_NAME_BYTES) name = name.dropLast(1)
    return name.trimEnd { it.isHighSurrogate() }
}

private fun partName(book: String) = ".${localName(book)}.part"

/** Un dossier à la racine de celui choisi par le parent ; [marked] : créé par l'appli. */
data class BoxFolder(val id: String, val name: String, val marked: Boolean)

/** Les écritures dans le dossier choisi. Les identifiants sont ceux des dossiers. */
interface BookStorage {
    fun folders(): List<BoxFolder>
    /** Crée [name] dans [parentId], ou à la racine du dossier choisi quand il est null. */
    fun createFolder(name: String, parentId: String? = null): String
    fun create(folderId: String, name: String): OutputStream
    fun rename(folderId: String, name: String)
    fun delete(folderId: String)
}

enum class BookState { TO_TAKE, DOWNLOADING, BORROWED, ON_BOX }

fun bookState(book: String, folders: List<BoxFolder>, downloading: String?): BookState {
    if (book == downloading) return BookState.DOWNLOADING
    // Le stockage de la boîte ne distingue pas la casse.
    val folder = folders.firstOrNull { it.name.equals(localName(book), ignoreCase = true) }
    return when {
        folder == null -> BookState.TO_TAKE
        folder.marked -> BookState.BORROWED
        else -> BookState.ON_BOX
    }
}

/** Les restes de téléchargements interrompus. Un dossier sans marque n'est jamais visé. */
fun partsToPurge(folders: List<BoxFolder>, downloading: String?): List<BoxFolder> {
    val current = downloading?.let(::partName)
    return folders.filter {
        it.marked && it.name.startsWith(".") && it.name.endsWith(".part") &&
            !it.name.equals(current, ignoreCase = true)
    }
}

/** Le dossier que « Retirer » effacerait, ou null : sans la marque, rien n'est visé. */
fun removableFolder(book: String, folders: List<BoxFolder>): BoxFolder? =
    folders.firstOrNull { it.marked && it.name.equals(localName(book), ignoreCase = true) }

/** Relit la boîte juste avant d'effacer : la marque a pu disparaître depuis l'affichage. */
internal fun removeBook(storage: BookStorage, book: String) {
    removableFolder(book, storage.folders())?.let { storage.delete(it.id) }
}

/** Les livres empruntés que [online] ne liste pas : sans Wi-Fi, ou retirés de Koofr. */
fun borrowedOnly(online: List<String>, folders: List<BoxFolder>): List<String> {
    val listed = online.map { localName(it).lowercase() }.toSet()
    return folders.filter { it.marked && !it.name.startsWith(".") && it.name.lowercase() !in listed }.map { it.name }
}

/** Ce que la bibliothèque affiche à l'enfant quand Koofr ne répond pas. */
fun shelfMessage(listing: LibraryListing): String =
    if (listing == LibraryListing.NoNetwork) "Pas de Wi-Fi" else libraryMessage(listing)

/** La taille du livre, vérifiée avant tout téléchargement. */
internal fun checkedSize(files: List<LibraryEntry>, freeBytes: Long): Long {
    var total = 0L
    for (file in files) {
        val size = file.size ?: throw IOException("taille inconnue")
        if (size <= 0) throw IOException("taille refusée : $size")
        total += size
        if (total < 0) throw IOException("taille refusée")  // débordement
    }
    if (freeBytes - total < MIN_FREE_BYTES) throw NotEnoughSpaceException()
    return total
}

/** Copie [input] et échoue si la taille reçue n'est pas celle annoncée. */
private fun copyExactly(input: InputStream, output: OutputStream, announced: Long, onBytes: (Int) -> Unit) {
    var received = 0L
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        if (received + read > announced) throw IOException("fichier plus gros qu'annoncé")
        output.write(buffer, 0, read)
        received += read
        onBytes(read)
    }
    if (received != announced) throw IOException("fichier incomplet")
}

/**
 * Écrit le livre dans un dossier masqué, renommé seulement quand tout est là.
 * En cas d'échec ou d'annulation (levée par [onProgress]), le dossier est effacé.
 */
internal fun borrowBook(
    storage: BookStorage,
    book: String,
    files: List<LibraryEntry>,
    freeBytes: Long,
    open: (LibraryEntry) -> InputStream,
    onProgress: (Int) -> Unit,
) {
    val total = checkedSize(files, freeBytes)
    val part = storage.createFolder(partName(book))
    var done = false
    try {
        storage.create(part, MARKER).close()  // en premier : la purge reconnaît ses restes
        var received = 0L
        var chapters: String? = null
        for (file in files) {
            // Le sous-dossier est créé après la marque, et seulement le nôtre.
            val folder = when (file.folder) {
                null -> part
                ADVENTURE_CHAPTERS -> chapters ?: storage.createFolder(ADVENTURE_CHAPTERS, part).also { chapters = it }
                else -> throw IOException("dossier refusé")
            }
            open(file).use { input ->
                storage.create(folder, file.name).use { output ->
                    copyExactly(input, output, checkNotNull(file.size)) { bytes ->
                        received += bytes
                        onProgress((received * 100 / total).toInt())
                    }
                }
            }
        }
        storage.rename(part, localName(book))
        done = true
    } finally {
        if (!done) storage.delete(part)
    }
}

/** L'adresse d'un livre ou d'un de ses dossiers (avec « / » final), ou de l'un de ses fichiers. */
internal fun bookUrl(book: String, file: String = "", folder: String? = null): HttpUrl =
    LIBRARY_URL.newBuilder().addPathSegment(book).apply { folder?.let(::addPathSegment) }.addPathSegment(file).build()

// Pas de délai total : un livre prend plusieurs minutes. Le délai de lecture reste.
private val downloadClient by lazy { libraryClient.newBuilder().callTimeout(0, TimeUnit.SECONDS).build() }

/** Le contenu d'un fichier de la bibliothèque ; fermer le flux libère la connexion. */
internal fun openLibraryFile(url: HttpUrl, credentials: LibraryCredentials): InputStream {
    val request = libraryRequest(url, credentials).header("Accept-Encoding", "identity").build()
    val response = downloadClient.newCall(request).execute()
    val body = response.body
    if (response.code != 200 || body == null) {
        response.close()
        throw IOException("réponse ${response.code}")
    }
    return body.byteStream()
}
