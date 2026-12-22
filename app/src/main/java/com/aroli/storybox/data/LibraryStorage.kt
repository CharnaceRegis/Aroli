package com.aroli.storybox.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.IOException
import java.io.OutputStream

/** Les écritures de la bibliothèque dans le dossier choisi par le parent (SAF). */
class FolderBookStorage(private val context: Context, private val treeUri: Uri) : BookStorage {

    private val resolver get() = context.contentResolver

    /** Faux tant que le dossier a été choisi sans droit d'écriture (version précédente). */
    fun canWrite(): Boolean = resolver.persistedUriPermissions.any { it.uri == treeUri && it.isWritePermission }

    /** Place libre sur le volume du dossier choisi : mémoire interne ou carte SD. */
    fun freeBytes(): Long {
        val volume = DocumentsContract.getTreeDocumentId(treeUri).substringBefore(':')
        val appFolders = context.getExternalFilesDirs(null).filterNotNull()
        // « primary » et « home » n'apparaissent pas dans les chemins : c'est le premier volume.
        val folder = appFolders.firstOrNull { it.absolutePath.contains("/$volume/") } ?: appFolders.firstOrNull()
        return folder?.usableSpace ?: 0L
    }

    private class Child(val documentId: String, val name: String, val isDirectory: Boolean)

    // Requête à part : celle de l'accueil cache les dossiers « .nom » qu'il faut justement voir ici.
    private fun children(documentId: String): List<Child> {
        val cursor = resolver.query(
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId),
            arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE),
            null, null, null,
        ) ?: throw IOException("dossier illisible")
        return cursor.use {
            buildList {
                while (it.moveToNext()) {
                    add(Child(it.getString(0), it.getString(1) ?: "", it.getString(2) == Document.MIME_TYPE_DIR))
                }
            }
        }
    }

    override fun folders(): List<BoxFolder> =
        children(DocumentsContract.getTreeDocumentId(treeUri)).filter { it.isDirectory }.map { folder ->
            val marked = children(folder.documentId).any { !it.isDirectory && it.name == MARKER }
            BoxFolder(folder.documentId, folder.name, marked)
        }

    private fun uriFor(documentId: String) = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)

    private fun createDocument(parentId: String, mimeType: String, name: String): Uri =
        DocumentsContract.createDocument(resolver, uriFor(parentId), mimeType, name)
            ?: throw IOException("création refusée")

    override fun createFolder(name: String, parentId: String?): String = DocumentsContract.getDocumentId(
        createDocument(parentId ?: DocumentsContract.getTreeDocumentId(treeUri), Document.MIME_TYPE_DIR, name),
    )

    // Type neutre : Android garde alors le nom tel quel, sans ajouter d'extension.
    override fun create(folderId: String, name: String): OutputStream =
        resolver.openOutputStream(createDocument(folderId, "application/octet-stream", name))
            ?: throw IOException("écriture refusée")

    override fun rename(folderId: String, name: String) {
        DocumentsContract.renameDocument(resolver, uriFor(folderId), name)
            ?: throw IOException("renommage refusé")
    }

    // Un échec ne doit pas masquer l'erreur d'origine : la purge repassera à la prochaine ouverture.
    override fun delete(folderId: String) {
        try {
            DocumentsContract.deleteDocument(resolver, uriFor(folderId))
        } catch (e: IOException) {
        } catch (e: RuntimeException) {
        }
    }
}
