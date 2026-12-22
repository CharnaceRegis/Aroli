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
import com.aroli.storybox.data.PodcastSource
import com.aroli.storybox.data.STARTER_PODCASTS
import com.aroli.storybox.data.CatalogueResponse
import com.aroli.storybox.data.ADVENTURE_CHAPTERS
import com.aroli.storybox.data.adventureFiles
import com.aroli.storybox.data.bookFiles
import com.aroli.storybox.data.isAdventureListing
import com.aroli.storybox.data.bookUrl
import com.aroli.storybox.data.borrowBook
import com.aroli.storybox.data.borrowedOnly
import com.aroli.storybox.data.borrow
import com.aroli.storybox.data.catalogue
import com.aroli.storybox.data.cleanTitle
import com.aroli.storybox.data.coverName
import com.aroli.storybox.data.fetchCatalogue
import com.aroli.storybox.data.knownPodcasts
import com.aroli.storybox.data.episodesSize
import com.aroli.storybox.data.freeEpisodes
import com.aroli.storybox.data.libraryRequest
import com.aroli.storybox.data.listLibrary
import com.aroli.storybox.data.naturalOrder
import com.aroli.storybox.data.openLibraryFile
import com.aroli.storybox.data.partsToPurge
import com.aroli.storybox.data.podcastName
import com.aroli.storybox.data.podcastSources
import com.aroli.storybox.data.readFeed
import com.aroli.storybox.data.removableFolder
import com.aroli.storybox.data.removeBook
import com.aroli.storybox.data.shelfMessage
import com.aroli.storybox.data.unborrow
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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl

class LibraryBook(val name: String, val files: List<LibraryEntry>, val coverUrl: HttpUrl?) {
    val title = cleanTitle(name)
}

/** Une émission du catalogue, avec la jaquette de son flux quand il est déjà en cache. */
class PodcastEntry(val source: PodcastSource, val imageUrl: String?, val downloadedBytes: Long)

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
    val configured: Boolean? = null,  // compte Koofr et dossier (null : pas encore su) ; sinon l'onglet Livres invite à les régler
    val podcasts: List<PodcastEntry> = emptyList(),
    val borrowedPodcasts: Set<String> = emptySet(),  // adresses des émissions à l'accueil
    val podcastMessage: String? = null,  // Koofr n'a pas pu donner le catalogue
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
    private val podcastLock = Mutex()  // deux touches rapprochées ne se lisent pas l'une avant l'autre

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
            _state.update { it.copy(loading = true, message = null, podcastMessage = null) }
            val folder = settings.folderUri.first()
            val account = settings.libraryCredentials()
            // Avant la lecture du catalogue : l'onglet d'ouverture se choisit sans attendre le réseau.
            _state.update { it.copy(configured = folder != null && account != null) }
            readPodcasts(folder, account?.let { fetchCatalogue(it) })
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

    /**
     * Le catalogue : podcasts.txt de Koofr ; sans ce fichier, celui du dossier, sinon les trois
     * émissions d'origine. Les empruntées s'y ajoutent toujours.
     */
    private suspend fun readPodcasts(folder: String?, online: CatalogueResponse?) {
        withContext(Dispatchers.IO) {
            val context = getApplication<Application>()
            val directory = context.podcastDirectory
            val borrowed = context.homePodcasts(settings.readInitialSettings())
            val catalogue = knownPodcasts(online, podcastSources(context, folder, STARTER_PODCASTS))
            val known = catalogue.sources
            // Un podcast ajouté prend le titre de son flux : le tri se fait sur le nom final.
            fun named(list: List<PodcastSource>) = list.map { it.copy(name = podcastName(directory, it)) }
            val entries = catalogue(named(known), named(borrowed)).map { PodcastEntry(it, readFeed(directory, it)?.imageUrl, episodesSize(directory, it.id)) }
            _state.update { it.copy(podcasts = entries, borrowedPodcasts = borrowed.map { s -> s.url }.toSet(), podcastMessage = catalogue.message) }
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
        // Une aventure demande une requête de plus : ses chapitres sont dans un sous-dossier.
        suspend fun chaptersOf(name: String, listing: LibraryListing): LibraryListing? {
            if (listing !is LibraryListing.Success || !isAdventureListing(listing.entries)) return null
            if (listing.entries.none { it.isDirectory && it.name == ADVENTURE_CHAPTERS }) return null
            return listLibrary(account, bookUrl(name, folder = ADVENTURE_CHAPTERS))
        }
        val books = root.entries.filter { it.isDirectory }.map { it.name }.sortedWith(naturalOrder)
            // Quatre livres à la fois, sans assommer Koofr.
            .chunked(4)
            .flatMap { names ->
                coroutineScope {
                    names.map { name ->
                        async {
                            val listing = listLibrary(account, bookUrl(name))
                            Triple(name, listing, chaptersOf(name, listing))
                        }
                    }.awaitAll()
                }
            }
            .mapNotNull { (name, listing, chapters) ->
                if (listing !is LibraryListing.Success) {
                    failure = shelfMessage(listing)
                    return@mapNotNull null
                }
                val adventure = isAdventureListing(listing.entries)
                val files = if (adventure) {
                    if (chapters != null && chapters !is LibraryListing.Success) failure = shelfMessage(chapters)
                    adventureFiles(listing.entries, (chapters as? LibraryListing.Success)?.entries.orEmpty())
                } else {
                    bookFiles(listing.entries)
                }
                if (files.isEmpty()) {
                    // Une aventure écartée ne disparaît pas sans raison : le parent sait où regarder.
                    if (adventure && (chapters == null || chapters is LibraryListing.Success)) {
                        failure = "« $name » : histoire à choix incomplète (choices.json ou chapters/)"
                    }
                    return@mapNotNull null
                }
                val cover = coverName(files.filter { it.folder == null }.map { it.name })
                LibraryBook(name, files, cover?.let { bookUrl(name, it) })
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

    /** Emprunter une émission l'ajoute à l'accueil et allume l'interrupteur « Podcasts pour enfants ». */
    fun borrowPodcast(source: PodcastSource) = changePodcasts { borrow(it, source.url) }

    /** Retirer ne fait que masquer : le flux, les épisodes téléchargés et les positions restent. */
    fun returnPodcast(source: PodcastSource) = changePodcasts { unborrow(it, source.url) }

    /** Efface les épisodes téléchargés d'une émission, empruntée ou non. */
    fun freePodcast(source: PodcastSource) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { freeEpisodes(getApplication<Application>().podcastDirectory, source.id) }
            _state.update { state ->
                state.copy(
                    podcasts = state.podcasts.map { if (it.source.url == source.url) PodcastEntry(it.source, it.imageUrl, 0) else it },
                    boxChanges = state.boxChanges + 1,  // l'accueil relit ses épisodes
                )
            }
            storage?.let { readBox(it, purge = false) }  // le bandeau d'espace libre
        }
    }

    private fun changePodcasts(change: (Set<String>) -> Set<String>) {
        viewModelScope.launch {
            podcastLock.withLock {
                // Le premier choix enregistre l'ensemble réellement affiché, migration comprise.
                val current = withContext(Dispatchers.IO) {
                    getApplication<Application>().homePodcasts(settings.readInitialSettings())
                }.map { it.url }.toSet()
                val next = change(current)
                settings.setBorrowedPodcasts(next)
                if (next.isNotEmpty()) settings.setPodcastsEnabled(true)
                _state.update { it.copy(borrowedPodcasts = next) }
            }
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
                    borrowBook(box, book.name, book.files, box.freeBytes(), { openLibraryFile(bookUrl(book.name, it.name, it.folder), account) }) { percent ->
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
