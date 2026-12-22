package com.aroli.storybox.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

internal val SUPPORTED_AUDIO_EXTENSIONS = setOf("mp3", "ogg", "m4a", "m4b", "wav")
internal val SUPPORTED_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")

/** La couverture parmi des noms de fichiers : celle nommée « cover » ou « folder », sinon la première. */
internal fun coverName(names: List<String>): String? {
    val images = names.filter { it.substringAfterLast('.', "").lowercase() in SUPPORTED_IMAGE_EXTENSIONS }
        .sortedWith(naturalOrder)
    return images.firstOrNull { it.substringBeforeLast('.').lowercase() in setOf("cover", "folder") }
        ?: images.firstOrNull()
}

/** One row of the batched SAF children query - avoids per-file ContentResolver round-trips. */
private data class DocEntry(val documentId: String, val name: String, val isDirectory: Boolean)

// Gardées tant que l'appli tourne : rouvrir un livre affiche ses durées tout de suite.
private val durations = ConcurrentHashMap<String, Long>()

/** Un dossier d'aventure ouvert. [adventure] est null si son `choices.json` est illisible ou incohérent. */
class LoadedAdventure(
    val adventure: Adventure?,
    /** Identifiant de chapitre vers adresse de son fichier audio. */
    val chapters: Map<String, String>,
    val coverUri: String?,
)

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
                    durationSeconds = durations[uriFor(entry.documentId).toString()],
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

    private fun isAdventure(entries: List<DocEntry>): Boolean =
        entries.any { !it.isDirectory && it.name == ADVENTURE_CHOICES }

    /** Null pour un dossier ordinaire. On n'y navigue pas : ses chapitres ne sont ni listés ni cherchés. */
    override suspend fun adventure(folder: StoryItem): LoadedAdventure? = withContext(Dispatchers.IO) {
        try {
            val entries = children(DocumentsContract.getDocumentId(Uri.parse(folder.id)))
            if (!isAdventure(entries)) return@withContext null
            fun uriFor(entry: DocEntry) = DocumentsContract.buildDocumentUriUsingTree(currentFolderUri, entry.documentId)
            val choices = readBounded(uriFor(entries.first { !it.isDirectory && it.name == ADVENTURE_CHOICES }))
            val audio = entries.firstOrNull { it.isDirectory && it.name == ADVENTURE_CHAPTERS }
                ?.let { children(it.documentId) }.orEmpty()
                .filter { !it.isDirectory && it.name.endsWith(".mp3") }
                .associate { it.name.removeSuffix(".mp3") to uriFor(it).toString() }
            LoadedAdventure(
                adventure = choices?.let(::parseAdventure),
                chapters = audio,
                coverUri = coverOf(entries)?.let { uriFor(it).toString() },
            )
        } catch (e: Exception) {
            null  // dossier illisible : l'ouverture ordinaire le signalera
        }
    }

    /** Null au-delà de la limite : la taille annoncée par le fournisseur ne fait pas foi. */
    private fun readBounded(uri: Uri): String? = context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(MAX_ADVENTURE_BYTES + 1)
        var length = 0
        while (length < buffer.size) {
            val read = input.read(buffer, length, buffer.size - length)
            if (read < 0) break
            length += read
        }
        if (length > MAX_ADVENTURE_BYTES) null else String(buffer, 0, length, Charsets.UTF_8).removePrefix("\uFEFF")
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
        // Les dossiers masqués (téléchargement en cours) n'existent ni à l'accueil ni dans les durées.
        return entries.filterNot { it.isDirectory && it.name.startsWith(".") }
    }

    private fun coverOf(entries: List<DocEntry>): DocEntry? {
        val files = entries.filter { !it.isDirectory }
        val name = coverName(files.map { it.name }) ?: return null
        return files.firstOrNull { it.name == name }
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

    // Ouvre le fichier : trop lent pour list(), l'appelant le demande après l'affichage.
    override suspend fun duration(item: StoryItem): Long? = withContext(Dispatchers.IO) { fileDuration(item.audioUri) }

    override suspend fun trackDurations(folder: StoryItem): Map<String, Long> {
        // Une aventure n'a pas de durée totale : aucun parcours n'écoute tous ses chapitres.
        val adventure = withContext(Dispatchers.IO) {
            try {
                isAdventure(children(DocumentsContract.getDocumentId(Uri.parse(folder.id))))
            } catch (e: RuntimeException) {
                false
            }
        }
        if (adventure) return emptyMap()
        val ids = trackIds(folder)
        return withContext(Dispatchers.IO) { ids.mapNotNull { id -> fileDuration(id)?.let { id to it } }.toMap() }
    }

    override suspend fun trackIds(folder: StoryItem): List<String> = withContext(Dispatchers.IO) {
        try {
            tracks(DocumentsContract.getDocumentId(Uri.parse(folder.id)))
        } catch (e: RuntimeException) {
            emptyList()  // autorisation perdue : rien à remettre à zéro
        }
    }

    /** Pistes d'un dossier, sous-dossiers compris, sous le même identifiant que dans list(). */
    private fun tracks(documentId: String): List<String> = children(documentId).flatMap { entry ->
        when {
            entry.isDirectory -> tracks(entry.documentId)
            entry.name.substringAfterLast('.', "").lowercase() in SUPPORTED_AUDIO_EXTENSIONS ->
                listOf(DocumentsContract.buildDocumentUriUsingTree(currentFolderUri, entry.documentId).toString())
            else -> emptyList()
        }
    }

    private fun fileDuration(uri: String): Long? = durations[uri] ?: readDuration(uri)?.also { durations[uri] = it }

    private fun readDuration(uri: String): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uri))
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.div(1000)
        } catch (e: RuntimeException) {
            null  // fichier illisible : la piste reste sans durée
        } finally {
            retriever.release()
        }
    }
}
