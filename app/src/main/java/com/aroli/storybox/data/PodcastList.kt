package com.aroli.storybox.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.security.MessageDigest
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

private const val LIST_NAME = "podcasts.txt"
private const val MAX_LIST_BYTES = 64 * 1024
private const val MAX_LISTED = 30
private const val MAX_NAME_LENGTH = 60
private const val ADDED_PREFIX = "perso-"
private val WHITESPACE = Regex("\\s+")

val PodcastSource.isAdded: Boolean get() = id.startsWith(ADDED_PREFIX)

/**
 * Une adresse https par ligne, suivie d'un nom facultatif ; tout le reste (commentaires compris)
 * est ignoré. [limit] borne le nombre d'émissions lues.
 */
fun parsePodcastList(text: String, limit: Int = MAX_LISTED): List<PodcastSource> =
    text.removePrefix("\uFEFF").lineSequence()
        .mapNotNull { line ->
            val parts = line.trim().split(WHITESPACE, limit = 2)
            val url = parts[0].toHttpUrlOrNull()?.takeIf { it.isHttps } ?: return@mapNotNull null
            url to parts.getOrElse(1) { "" }
        }
        .distinctBy { it.first.toString() }
        .take(limit)
        .map { (url, name) ->
            // Une adresse connue garde son identifiant et son nom : cache, téléchargements et case cochée suivent.
            PODCAST_SOURCES.firstOrNull { it.url == url.toString() } ?: run {
                // L'identifiant entre dans un chemin : seul le hachage de l'adresse y passe.
                val hash = MessageDigest.getInstance("SHA-256").digest(url.toString().toByteArray())
                    .joinToString("") { "%02x".format(it) }
                PodcastSource(ADDED_PREFIX + hash, url.toString(), name.take(MAX_NAME_LENGTH).ifBlank { url.host })
            }
        }
        .toList()

/** Nom du fichier proposé par le bouton d'exemple des réglages parents. */
const val PODCASTS_SAMPLE_NAME = LIST_NAME

/**
 * Un podcasts.txt prêt à l'emploi : le format en commentaires, puis les trois émissions fournies
 * (la liste du fichier remplace les émissions fournies, autant qu'il les reprenne).
 */
fun podcastsSample(): String = buildString {
    appendLine("# Une émission par ligne : l'adresse https du flux RSS, puis un nom facultatif.")
    appendLine("# Les lignes qui commencent par # sont ignorées.")
    appendLine("# Ce fichier remplace les émissions fournies : garder celles qu'on veut.")
    appendLine("# Pour en ajouter une, copier sa ligne ci-dessous, par exemple :")
    appendLine("# https://exemple.org/mon-flux.xml Mon émission")
    appendLine()
    STARTER_PODCASTS.forEach { appendLine("${it.url} ${it.name}") }
}

/** La liste de podcasts.txt, à la racine du dossier choisi ; sans ce fichier, [fallback]. */
fun podcastSources(
    context: Context,
    folderUri: String?,
    fallback: List<PodcastSource> = PODCAST_SOURCES,
): List<PodcastSource> {
    // Fichier absent, illisible ou accès au dossier perdu : l'appli doit continuer sans lui.
    return runCatching {
        val tree = Uri.parse(folderUri!!)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        val documentId = context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
            generateSequence { if (cursor.moveToNext()) cursor.getString(0) to cursor.getString(1) else null }
                .firstOrNull { it.second.equals(LIST_NAME, ignoreCase = true) }?.first
        }
        val file = DocumentsContract.buildDocumentUriUsingTree(tree, documentId!!)
        context.contentResolver.openInputStream(file)!!.use { input ->
            // Lecture bornée : la taille annoncée n'est pas fiable.
            val buffer = ByteArray(MAX_LIST_BYTES)
            var length = 0
            while (length < buffer.size) {
                val read = input.read(buffer, length, buffer.size - length)
                if (read < 0) break
                length += read
            }
            parsePodcastList(String(buffer, 0, length))
        }
    }.getOrDefault(fallback)
}

/** Un podcast ajouté prend le titre de son flux, une fois celui-ci reçu. */
fun podcastName(directory: File, source: PodcastSource): String =
    if (!source.isAdded) source.name
    else readFeed(directory, source)?.title?.take(60)?.ifBlank { null } ?: source.name
