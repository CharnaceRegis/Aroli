package com.aroli.storybox.data

import java.io.IOException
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

data class LibraryEntry(val name: String, val isDirectory: Boolean, val size: Long?)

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
