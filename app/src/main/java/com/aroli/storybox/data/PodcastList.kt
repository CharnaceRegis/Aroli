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
private const val ADDED_PREFIX = "perso-"

val PodcastSource.isAdded: Boolean get() = id.startsWith(ADDED_PREFIX)

/** Une adresse https par ligne ; tout le reste (commentaires compris) est ignoré. */
fun parsePodcastList(text: String): List<PodcastSource> =
    text.removePrefix("\uFEFF").lineSequence()
        .mapNotNull { it.trim().toHttpUrlOrNull()?.takeIf { url -> url.isHttps } }
        .distinct()
        .take(MAX_LISTED)
        .map { url ->
            // Une adresse connue garde son identifiant : cache, téléchargements et case cochée suivent.
            PODCAST_SOURCES.firstOrNull { it.url == url.toString() } ?: run {
                // L'identifiant entre dans un chemin : seul le hachage de l'adresse y passe.
                val hash = MessageDigest.getInstance("SHA-256").digest(url.toString().toByteArray())
                    .joinToString("") { "%02x".format(it) }
                PodcastSource(ADDED_PREFIX + hash, url.toString(), url.host)
            }
        }
        .toList()

/** La liste de podcasts.txt, à la racine du dossier choisi ; sans ce fichier, les podcasts d'origine. */
fun podcastSources(context: Context, folderUri: String?): List<PodcastSource> {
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
    }.getOrDefault(PODCAST_SOURCES)
}

/** Un podcast ajouté prend le titre de son flux, une fois celui-ci reçu. */
fun podcastName(directory: File, source: PodcastSource): String =
    if (!source.isAdded) source.name
    else readFeed(directory, source)?.title?.take(60)?.ifBlank { null } ?: source.name
