package com.aroli.storybox.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val SUPPORTED_AUDIO_EXTENSIONS = setOf("mp3", "ogg", "m4a", "m4b", "wav")
private val SUPPORTED_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png")

/** One row of the batched SAF children query - avoids per-file ContentResolver round-trips. */
private data class DocEntry(val documentId: String, val name: String, val isDirectory: Boolean)

/**
 * Lists audio files from a single SAF folder tree picked once by the parent.
 * Supports recursive folder navigation: folders with audio/subfolders shown with isFolder=true.
 * Cover art: looks for same-name sibling image file (instant, no ID3 extraction which is slow).
 */
class LocalFolderRepository(
    private val context: Context,
    private val folderUri: Uri,
) : StoryRepository, FolderNavigableRepository {

    /** Current position in the folder tree. Starts at root, updated by navigateInto/navigateBack. */
    private var currentFolderUri: Uri = folderUri

    /** Navigation history to support navigateBack. */
    private val navigationHistory = mutableListOf<Uri>()

    override suspend fun list(): List<StoryItem> = withContext(Dispatchers.IO) {
        val parentDocumentId = if (DocumentsContract.isDocumentUri(context, currentFolderUri)) {
            DocumentsContract.getDocumentId(currentFolderUri)
        } else {
            DocumentsContract.getTreeDocumentId(currentFolderUri)
        }
        val entries = children(parentDocumentId)

        fun uriFor(documentId: String) = DocumentsContract.buildDocumentUriUsingTree(currentFolderUri, documentId)
        fun extensionOf(name: String) = name.substringAfterLast('.', "").lowercase()

        val result = mutableListOf<StoryItem>()
        // Couverture du livre ouvert, pour les chapitres sans image à leur nom.
        val bookCover = if (canNavigateBack()) coverOf(entries) else null

        // List audio files (direct playables)
        val audioEntries = entries.filter { !it.isDirectory && extensionOf(it.name) in SUPPORTED_AUDIO_EXTENSIONS }
            .sortedWith(compareBy(naturalOrder) { it.name })
        val baseNames = audioEntries.map { it.name.substringBeforeLast('.') }
        val titles = if (canNavigateBack()) chapterTitles(baseNames) else baseNames.map(::cleanTitle)
        audioEntries.forEachIndexed { index, entry ->
            val baseName = entry.name.substringBeforeLast('.')
            val sibling = entries.firstOrNull {
                !it.isDirectory && extensionOf(it.name) in SUPPORTED_IMAGE_EXTENSIONS && it.name.substringBeforeLast('.') == baseName
            }
            result.add(
                StoryItem(
                    id = uriFor(entry.documentId).toString(),
                    title = titles[index],
                    audioUri = uriFor(entry.documentId).toString(),
                    imageUri = (sibling ?: bookCover)?.let { uriFor(it.documentId).toString() },
                    isFolder = false,
                )
            )
        }

        // ponytail: une requête par dossier pour sa couverture ; à différer si la bibliothèque grossit.
        val folderEntries = entries.filter { it.isDirectory }.sortedWith(compareBy(naturalOrder) { it.name })
        folderEntries.forEach { entry ->
            result.add(
                StoryItem(
                    id = uriFor(entry.documentId).toString(),
                    title = cleanTitle(entry.name),
                    audioUri = "",  // Folders don't have audio
                    imageUri = coverOf(children(entry.documentId))?.let { uriFor(it.documentId).toString() },
                    isFolder = true,
                )
            )
        }

        result
    }

    // Single batched query for all children's name/mime-type/id - each DocumentFile property
    // access (isFile/name/isDirectory) is otherwise a separate IPC round-trip to the SAF
    // provider, which was the real bottleneck (100s of calls for a 23-file folder).
    private fun children(documentId: String): List<DocEntry> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(currentFolderUri, documentId)
        val entries = mutableListOf<DocEntry>()
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            ),
            null, null, null,
        )?.use { cursor ->
            val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                entries.add(
                    DocEntry(
                        documentId = cursor.getString(idIdx),
                        name = cursor.getString(nameIdx) ?: "",
                        isDirectory = cursor.getString(mimeIdx) == DocumentsContract.Document.MIME_TYPE_DIR,
                    )
                )
            }
        }
        return entries
    }

    private fun coverOf(entries: List<DocEntry>): DocEntry? {
        val images = entries.filter { !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in SUPPORTED_IMAGE_EXTENSIONS }
            .sortedWith(compareBy(naturalOrder) { it.name })
        return images.firstOrNull { it.name.substringBeforeLast('.').lowercase() in setOf("cover", "folder") }
            ?: images.firstOrNull()
    }

    /** Enter a folder. Expects a StoryItem with isFolder=true. */
    override suspend fun navigateInto(folder: StoryItem) {
        if (!folder.isFolder) return
        navigationHistory.add(currentFolderUri)
        currentFolderUri = Uri.parse(folder.id)
    }

    /** Exit current folder and go back to parent. */
    override suspend fun navigateBack() {
        if (navigationHistory.isNotEmpty()) {
            currentFolderUri = navigationHistory.removeAt(navigationHistory.size - 1)
        }
    }

    /** True if we are inside a subfolder (not at root). */
    override fun canNavigateBack(): Boolean = navigationHistory.isNotEmpty()

    override suspend fun resolvePlayableUri(item: StoryItem): String = item.audioUri
}
