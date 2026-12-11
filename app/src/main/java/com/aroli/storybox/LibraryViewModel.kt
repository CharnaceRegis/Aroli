package com.aroli.storybox

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.request.ImageRequest
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.BoxFolder
import com.aroli.storybox.data.FolderBookStorage
import com.aroli.storybox.data.LibraryCredentials
import com.aroli.storybox.data.LibraryEntry
import com.aroli.storybox.data.LibraryListing
import com.aroli.storybox.data.NotEnoughSpaceException
import com.aroli.storybox.data.bookFiles
import com.aroli.storybox.data.bookUrl
import com.aroli.storybox.data.borrowBook
import com.aroli.storybox.data.borrowedOnly
import com.aroli.storybox.data.cleanTitle
import com.aroli.storybox.data.coverName
import com.aroli.storybox.data.libraryRequest
import com.aroli.storybox.data.listLibrary
import com.aroli.storybox.data.naturalOrder
import com.aroli.storybox.data.openLibraryFile
import com.aroli.storybox.data.partsToPurge
import com.aroli.storybox.data.removableFolder
import com.aroli.storybox.data.removeBook
import com.aroli.storybox.data.shelfMessage
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl

class LibraryBook(val name: String, val files: List<LibraryEntry>, val coverUrl: HttpUrl?) {
    val title = cleanTitle(name)
}

/** Sans le mot de passe : l'écran n'a pas à le connaître. */
data class LibraryUiState(
    val loading: Boolean = false,
    val books: List<LibraryBook> = emptyList(),
    val folders: List<BoxFolder> = emptyList(),
    val freeBytes: Long? = null,
    val canWrite: Boolean = true,
    val message: String? = null,
    val downloading: String? = null,
    val percent: Int = 0,
    val boxChanges: Int = 0,  // l'accueil se recharge quand il augmente
)

/** La bibliothèque vit hors de l'écran : un téléchargement continue si on le quitte. */
class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val settings = AppSettings(application)
    private val _state = MutableStateFlow(LibraryUiState())
    val state: StateFlow<LibraryUiState> = _state.asStateFlow()

    private var credentials: LibraryCredentials? = null
    private var storage: FolderBookStorage? = null
    private var loadJob: Job? = null
    private var downloadJob: Job? = null

    init {
        // Dossier ou compte changé : le téléchargement s'arrête et la liste ne vaut plus rien.
        viewModelScope.launch {
            settings.libraryTarget.drop(1).collect {
                loadJob?.cancel()
                downloadJob?.cancel()
                credentials = null
                storage = null
                _state.update { LibraryUiState(boxChanges = it.boxChanges) }
            }
        }
    }

    fun open() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true, message = null) }
            val folder = settings.folderUri.first()
            val account = settings.libraryCredentials()
            if (folder != null && account != null) {
                val box = FolderBookStorage(getApplication(), Uri.parse(folder))
                storage = box
                credentials = account
                readBox(box, purge = true)
                loadBooks(account)
            }
            _state.update { it.copy(loading = false) }
        }
    }

    private suspend fun readBox(box: FolderBookStorage, purge: Boolean) {
        withContext(Dispatchers.IO) {
            try {
                val canWrite = box.canWrite()
                var folders = box.folders()
                if (purge && canWrite) {
                    // Le téléchargement en cours se lit après la liste : son dossier n'est jamais visé.
                    val parts = partsToPurge(folders, _state.value.downloading)
                    parts.forEach { box.delete(it.id) }
                    folders = folders - parts.toSet()
                }
                val free = box.freeBytes()
                ensureActive()
                _state.update { it.copy(canWrite = canWrite, folders = folders, freeBytes = free) }
            } catch (e: IOException) {
                _state.update { it.copy(canWrite = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RuntimeException) {
                _state.update { it.copy(canWrite = false) }  // autorisation ou dossier perdu
            }
        }
    }

    private suspend fun loadBooks(account: LibraryCredentials) {
        val root = listLibrary(account)
        if (root !is LibraryListing.Success) {
            showBooks(emptyList(), shelfMessage(root))
            return
        }
        var failure: String? = null
        val books = root.entries.filter { it.isDirectory }.map { it.name }.sortedWith(naturalOrder)
            // Quatre requêtes à la fois : une par livre, sans assommer Koofr.
            .chunked(4)
            .flatMap { names ->
                coroutineScope { names.map { async { it to listLibrary(account, bookUrl(it)) } }.awaitAll() }
            }
            .mapNotNull { (name, listing) ->
                if (listing !is LibraryListing.Success) {
                    failure = shelfMessage(listing)
                    return@mapNotNull null
                }
                val files = bookFiles(listing.entries)
                if (files.isEmpty()) return@mapNotNull null
                LibraryBook(name, files, coverName(files.map { it.name })?.let { bookUrl(name, it) })
            }
        showBooks(books, failure)
    }

    /** Ajoute aux livres en ligne les empruntés qui n'y sont pas : ils restent retirables. */
    private fun showBooks(online: List<LibraryBook>, failure: String?) {
        _state.update { state ->
            val kept = borrowedOnly(online.map { it.name }, state.folders).map { LibraryBook(it, emptyList(), null) }
            val books = (online + kept).sortedWith(compareBy(naturalOrder) { it.name })
            state.copy(books = books, message = failure ?: "Aucun livre dans la bibliothèque".takeIf { books.isEmpty() })
        }
    }

    /** Efface un livre emprunté de la boîte ; l'original reste sur Koofr. */
    fun remove(book: LibraryBook) {
        val box = storage ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                try {
                    removeBook(box, book.name)
                } catch (e: IOException) {
                    // La relecture qui suit dit ce qui reste.
                } catch (e: RuntimeException) {
                }
            }
            readBox(box, purge = false)
            _state.update {
                val gone = removableFolder(book.name, it.folders) == null
                it.copy(
                    // Sans fichiers en ligne, rien à reprendre : la carte part avec le dossier.
                    books = if (gone && book.files.isEmpty()) it.books - book else it.books,
                    message = if (gone) it.message.takeUnless { m -> m == REMOVE_FAILED } else REMOVE_FAILED,
                    boxChanges = it.boxChanges + 1,
                )
            }
        }
    }

    /** Un seul téléchargement à la fois. */
    fun download(book: LibraryBook) {
        if (downloadJob?.isCompleted == false) return
        val account = credentials ?: return
        val box = storage ?: return
        _state.update { it.copy(downloading = book.name, percent = 0, message = null) }
        downloadJob = viewModelScope.launch {
            var borrowed = false
            var failure: String? = null
            try {
                withContext(Dispatchers.IO) {
                    borrowBook(box, book.name, book.files, box.freeBytes(), { openLibraryFile(bookUrl(book.name, it), account) }) { percent ->
                        ensureActive()  // annulation : le dossier à moitié écrit est effacé
                        _state.update { it.copy(percent = percent) }
                    }
                }
                borrowed = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: NotEnoughSpaceException) {
                failure = "Plus assez de place sur la boîte"
            } catch (e: IOException) {
                failure = DOWNLOAD_FAILED
            } catch (e: RuntimeException) {
                failure = DOWNLOAD_FAILED
            }
            // Relu avant de libérer la carte : le livre ne repasse pas par « à prendre ».
            readBox(box, purge = false)
            _state.update {
                it.copy(downloading = null, message = failure, boxChanges = it.boxChanges + if (borrowed) 1 else 0)
            }
        }
    }

    /** La jaquette demande le mot de passe : posé sur cette seule requête, jamais sur Coil en général. */
    fun coverRequest(url: HttpUrl): ImageRequest? {
        val account = credentials ?: return null
        val authorization = libraryRequest(url, account).build().header("Authorization") ?: return null
        return ImageRequest.Builder(getApplication())
            .data(url.toString())
            .addHeader("Authorization", authorization)
            .build()
    }

    private companion object {
        const val DOWNLOAD_FAILED = "Le téléchargement a échoué : vérifier le Wi-Fi et réessayer"
        const val REMOVE_FAILED = "Le livre n'a pas pu être retiré"
    }
}
