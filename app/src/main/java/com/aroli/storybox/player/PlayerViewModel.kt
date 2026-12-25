package com.aroli.storybox.player

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.aroli.storybox.data.isPodcastId
import com.aroli.storybox.data.AdventureOption
import com.aroli.storybox.data.AdventureProgress
import com.aroli.storybox.data.LoadedAdventure
import com.aroli.storybox.data.NextStep
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.StoryItem
import com.aroli.storybox.data.ContentFilter
import com.aroli.storybox.data.kindsOf
import com.aroli.storybox.data.nearEnd
import com.aroli.storybox.data.positionToKeep
import com.aroli.storybox.data.remainingMinutes
import com.aroli.storybox.data.isQuotaReached
import com.aroli.storybox.data.limitToday
import com.aroli.storybox.data.listenedToday
import com.aroli.storybox.data.StoryRepository
import com.aroli.storybox.data.FolderNavigableRepository
import com.aroli.storybox.data.NotEnoughSpaceException
import com.aroli.storybox.data.PodcastRepository
import com.aroli.storybox.data.matchesQuery
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.pow

data class PlayerUiState(
    val stories: List<StoryItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,  // Playback asked for, sound not there yet
    val loadedId: String? = null,  // Item the player holds, which may differ from the one on screen
    val unavailableMessage: String? = null,
    val isLoading: Boolean = true,  // Vrai seulement jusqu'à la première liste
    val canNavigateBack: Boolean = false,  // True if inside a subfolder (only when using LocalFolderRepository)
    val rootKinds: Set<ContentFilter> = emptySet(),  // Livres et/ou podcasts détectés à l'accueil
    val downloadingId: String? = null,  // Épisode en cours de téléchargement, un seul à la fois
    val downloadPercent: Int = 0,
    val adventure: AdventureState? = null,  // Aventure ouverte : elle a son propre écran
)

/** L'aventure à l'écran : ce qu'elle contient et où l'enfant en est. */
data class AdventureState(
    val bookId: String,
    val title: String,
    val book: LoadedAdventure,
    val progress: AdventureProgress?,  // null : fichiers illisibles
    val error: String? = null,
) {
    /** Ce que l'écran propose une fois le chapitre fini ; null tant qu'il reste à écouter. */
    val step: NextStep? get() = progress?.takeIf { it.done }?.let { book.adventure?.next(it.chapter) }
    val audioUri: String? get() = progress?.let { book.chapters[it.chapter] }
}

/** Wraps a single ExoPlayer instance: play/pause and folder navigation over the active repository's list. */
@OptIn(UnstableApi::class)
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val GRACE_MS = 5 * 60_000L
        const val FADE_STEPS = 10
        const val FOLDER_ERROR = "Dossier inaccessible"
    }

    private var repository: StoryRepository? = null
    private var folderNavigableRepository: FolderNavigableRepository? = null  // For folder navigation (local SAF or web virtual folders)

    private var downloadJob: Job? = null
    private var openingJob: Job? = null
    private var durationJob: Job? = null

    /** Dossiers ouverts : position quittée dans le parent (pour la retrouver au retour) et identifiant. */
    private val parents = ArrayDeque<Parent>()
    private class Parent(val index: Int, val folderId: String, val stories: List<StoryItem>)

    /** Liste entière du dossier ouvert, mise de côté pendant une recherche. Null hors recherche. */
    private var searchedFolder: List<StoryItem>? = null

    /** Livre auquel appartient la piste dans le lecteur, pour son marque-page. Null hors d'un livre. */
    private var playingBook: String? = null

    /** Index currently loaded into the player via setMediaItem+prepare, or null if nothing prepared yet. */
    private var preparedIndex: Int? = null

    /** Parental volume cap (0-100), applied as the ExoPlayer's max output level regardless of device volume. */
    private var maxVolumePercent: Int = 100

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val settings = AppSettings(application)

    private var listeningJob: Job? = null

    // Tenus en mémoire : à l'enchaînement, la place du chapitre suivant doit être connue sans attendre le disque.
    private val positions = settings.positions.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    private val readChapters = settings.readChapters.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet<String>())

    /** Date et heure d'un même instant, relues toutes les 10 s : plages et remise à zéro à minuit. */
    private val clock = flow {
        while (true) {
            emit(LocalDateTime.now())
            delay(10_000)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LocalDateTime.now())

    val listenedMs: StateFlow<Long> = combine(settings.listening, clock) { (date, ms), now -> listenedToday(date, ms, now.toLocalDate().toString()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0L)

    // Flow froid, sans valeur initiale : blocked reste null tant que les réglages ne sont pas lus.
    private val limitTodayFlow = combine(settings.dailyLimitMinutes, settings.bonus, clock) { limit, (date, bonus), now ->
        limitToday(limit, date, bonus, now.toLocalDate().toString())
    }

    /** Limite du jour, bonus compris, pour l'écran parent. */
    val limitTodayMinutes: StateFlow<Int> = limitTodayFlow.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    private val quotaReached = combine(limitTodayFlow, settings.listening, clock) { limit, (date, ms), now ->
        isQuotaReached(limit, listenedToday(date, ms, now.toLocalDate().toString()))
    }

    private val outsideHours = combine(settings.listeningHours, clock) { hours, now -> hours.isBlocked(now) }

    /** Plage horaire ou temps du jour épuisé. Null tant que les réglages ne sont pas lus : rien ne démarre avant. */
    val blocked: StateFlow<Boolean?> = combine(quotaReached, outsideHours) { quota, outside -> quota || outside }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // The default 2.5s buffer-before-play threshold was the main cause of a perceived delay with local files.
    // ponytail: podcasts stream with the same short threshold; raise it for them if Wi-Fi playback stutters.
    private val loadControl = DefaultLoadControl.Builder()
        .setBufferDurationsMs(
            DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
            DefaultLoadControl.DEFAULT_MAX_BUFFER_MS,
            300,
            500,
        )
        .build()

    // handleAudioFocus = true lets ExoPlayer duck/pause automatically on focus loss.
    private val player: ExoPlayer = ExoPlayer.Builder(application)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                .build(),
            true,
        )
        .setLoadControl(loadControl)
        .build()

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                player.pause()
            }
        }
    }

    /** Minutes avant le blocage, pour prévenir l'enfant. Null si rien ne limite. */
    val remaining: StateFlow<Long?> = combine(
        limitTodayFlow, listenedMs, settings.listeningHours, clock,
    ) { limit, listened, hours, now -> remainingMinutes(limit, listened, hours.msUntilEnd(now)) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            blocked.map { it == true }.distinctUntilChanged().collectLatest {
                player.pauseAtEndOfMediaItems = it  // temps écoulé : pas de chapitre suivant
                if (it) stopAfterGrace()
            }
        }
        application.registerReceiver(noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(isPlaying = isPlaying) }
                countListening(isPlaying)
            }

            override fun onEvents(p: Player, events: Player.Events) {
                // Fin d'un chapitre d'aventure, y compris arrêtée net par pauseAtEndOfMediaItems.
                if (player.playbackState == Player.STATE_ENDED ||
                    (player.pauseAtEndOfMediaItems && !player.playWhenReady && player.duration != C.TIME_UNSET && player.currentPosition >= player.duration)
                ) {
                    endChapter()
                }
                val waiting = player.playbackState == Player.STATE_BUFFERING && player.playWhenReady
                _uiState.update { it.copy(isBuffering = waiting) }
            }

            // Chapitre suivant enchaîné par le lecteur : l'écran et le marque-page suivent.
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) return
                val id = mediaItem?.mediaId ?: return
                // Chapitre déjà commencé : il reprend à sa place, sinon la sauvegarde suivante l'effacerait.
                val saved = positions.value[id] ?: 0L
                if (saved > 0 && id !in readChapters.value) player.seekTo(saved)
                val index = _uiState.value.stories.indexOfFirst { it.id == id }
                preparedIndex = index.takeIf { it >= 0 }
                _uiState.update { it.copy(loadedId = id, currentIndex = if (index >= 0) index else it.currentIndex) }
                bookmark(id)
            }

            // Chapitre quitté parce qu'il s'est terminé : il est lu.
            override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
                if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) markRead(oldPosition.mediaItem?.mediaId)
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                // Arrêt en fin de chapitre : le marque-page passe déjà au suivant.
                if (reason != Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) return
                markRead(player.currentMediaItem?.mediaId)
                val next = player.nextMediaItemIndex
                if (next != C.INDEX_UNSET) bookmark(player.getMediaItemAt(next).mediaId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != Player.STATE_ENDED) return
                markRead(player.currentMediaItem?.mediaId)
                bookmark(null)  // livre fini
            }

            // Network errors surface here, not in preparePlayback's try/catch.
            override fun onPlayerError(error: PlaybackException) {
                val adventure = _uiState.value.adventure
                if (adventure != null && player.currentMediaItem?.mediaId == adventure.audioUri) {
                    player.clearMediaItems()  // le prochain toucher réessaie
                    _uiState.update { it.copy(adventure = adventure.copy(error = "Impossible de lire cette histoire")) }
                    return
                }
                if (preparedIndex == null) return
                preparedIndex = null  // so that the next tap retries
                val offline = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
                val message = if (offline) "Indisponible hors ligne" else "Impossible de lire cette histoire"
                _uiState.update { it.copy(unavailableMessage = message) }
            }
        })
    }

    private fun markRead(chapterId: String?) {
        // Un épisode se lit seul, sans livre ouvert : il compte quand même.
        if (chapterId == null || (playingBook == null && !chapterId.isPodcastId)) return
        viewModelScope.launch { settings.markRead(chapterId) }
    }

    private fun bookmark(chapterId: String?) {
        val book = playingBook ?: return
        viewModelScope.launch { settings.setBookmark(book, chapterId) }
    }

    /** Laisse 5 min à l'histoire en cours, puis baisse le son sur 10 s et met en pause. */
    private suspend fun stopAfterGrace() {
        val fadeAt = SystemClock.elapsedRealtime() + GRACE_MS - FADE_STEPS * 1_000
        while (SystemClock.elapsedRealtime() < fadeAt) delay(1_000)
        try {
            for (step in FADE_STEPS downTo 1) {
                player.volume = volumeFor(maxVolumePercent) * step / FADE_STEPS
                delay(1_000)
            }
            player.pause()
        } finally {
            player.volume = volumeFor(maxVolumePercent)
        }
    }

    private suspend fun rememberPosition() {
        val id = player.currentMediaItem?.mediaId ?: return
        // En chargement, la position n'est pas fiable : la dernière enregistrée reste.
        if (player.playbackState != Player.STATE_READY && player.playbackState != Player.STATE_ENDED) return
        val ended = player.playbackState == Player.STATE_ENDED
        val position = player.currentPosition
        val duration = player.duration
        // Quittée juste avant la fin : elle compte comme lue, sinon son temps disparaîtrait.
        if (nearEnd(position, duration)) markRead(id)
        val progress = _uiState.value.adventure?.progress
        val kept = when {
            ended || progress?.done == true -> 0L
            // Le choix vient après la fin : repartir de zéro ferait réécouter tout le chapitre.
            progress != null -> position
            else -> positionToKeep(position, duration)
        }
        settings.setPosition(id, kept)
    }

    /** Compte le temps où le son joue, écran allumé ou non, et l'enregistre toutes les 5 s et à l'arrêt. */
    private fun countListening(isPlaying: Boolean) {
        listeningJob?.cancel()
        if (!isPlaying) return
        listeningJob = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            suspend fun save() {
                val now = SystemClock.elapsedRealtime()
                val elapsed = now - last
                last = now
                settings.addListening(LocalDate.now().toString(), elapsed)
                rememberPosition()
            }
            try {
                while (true) {
                    delay(5_000)
                    save()
                }
            } finally {
                withContext(NonCancellable) { save() }
            }
        }
    }

    /** Toucher un épisode : le lance, ou met en pause s'il joue déjà. */
    fun selectEpisode(index: Int) {
        if (index != _uiState.value.currentIndex) {
            _uiState.update { it.copy(currentIndex = index, unavailableMessage = null) }
        }
        togglePlayPause()
    }

    /** Télécharge l'épisode [index] ; ignoré si un autre téléchargement est en cours. */
    fun download(index: Int) {
        val podcasts = repository as? PodcastRepository ?: return
        val item = _uiState.value.stories.getOrNull(index) ?: return
        if (item.isDownloaded != false || downloadJob?.isActive == true) return
        _uiState.update { it.copy(downloadingId = item.id, downloadPercent = 0, unavailableMessage = null) }
        downloadJob = viewModelScope.launch {
            try {
                podcasts.download(item) { percent -> _uiState.update { it.copy(downloadPercent = percent) } }
                _uiState.update { state ->
                    state.copy(stories = state.stories.map { if (it.id == item.id) it.copy(isDownloaded = true) else it })
                }
                // Préparé en flux et à l'arrêt : le prochain toucher prendra le fichier.
                if (_uiState.value.loadedId == item.id && !player.isPlaying) {
                    preparedIndex = null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = if (e is NotEnoughSpaceException) "Pas assez de place" else "Échec du téléchargement"
                _uiState.update { it.copy(unavailableMessage = message) }
            } finally {
                _uiState.update { it.copy(downloadingId = null) }
            }
        }
    }

    /** Loads [repository]'s story list and starts playback at [startIndex] (e.g. a restored per-profile bookmark). */
    fun load(repository: StoryRepository, startIndex: Int = 0) {
        searchedFolder = null
        if (!player.isPlaying) closeAdventure()  // le parent a pu changer de dossier
        // Podcasts coupés par le parent : plus aucune requête.
        if (repository !is PodcastRepository) downloadJob?.cancel()
        this.repository = repository
        this.folderNavigableRepository = repository as? FolderNavigableRepository
        parents.clear()  // le nouveau dépôt repart de l'accueil
        // Un rechargement garde la liste affichée : l'écran de chargement ne revient pas.
        viewModelScope.launch {
            val listed = listOrNull(repository)
            val stories = listed.orEmpty()
            val index = startIndex.coerceIn(0, (stories.size - 1).coerceAtLeast(0))
            val canNavigateBack = folderNavigableRepository?.canNavigateBack() ?: false
            _uiState.update { it.copy(stories = stories, currentIndex = index, isLoading = false, canNavigateBack = canNavigateBack, rootKinds = kindsOf(stories), unavailableMessage = FOLDER_ERROR.takeIf { listed == null }) }  // Mark loading complete
            loadDurations()
            // Fermer le menu parent recharge la liste : l'histoire en cours ne doit pas s'arrêter pour autant.
            // ponytail: elle joue jusqu'au bout même si le parent vient de la retirer.
            if (_uiState.value.adventure != null) {
                preparedIndex = null  // le lecteur tient un chapitre de l'aventure
            } else if (player.isPlaying) {
                preparedIndex = index.takeIf { stories.getOrNull(it)?.id == player.currentMediaItem?.mediaId }
            } else if (stories.isNotEmpty()) {
                preparePlayback(index)
            }
        }
    }

    /** Prepares the current item on-demand if it wasn't already (e.g. right after entering a folder), then toggles play/pause. */
    fun togglePlayPause() {
        val index = _uiState.value.currentIndex
        // Hors des horaires ou temps épuisé : on peut mettre en pause, plus rien démarrer.
        if (blocked.value != false && !player.isPlaying) return
        // Revenu dans le livre pendant l'écoute, rien n'est « préparé » : toucher la piste en cours la met en pause.
        if (player.isPlaying && player.currentMediaItem?.mediaId == _uiState.value.stories.getOrNull(index)?.id) {
            player.pause()
        } else if (preparedIndex != index) {
            viewModelScope.launch {
                // En cas d'échec, le lecteur porte encore l'histoire précédente : ne pas la relancer.
                if (preparePlayback(index)) player.playWhenReady = true
            }
        } else if (player.isPlaying) {
            player.pause()
        } else {
            // A finished story starts over.
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            player.play()
        }
    }

    /** Caps playback output so kids can't exceed a parent-set loudness regardless of the device's hardware volume.
     * Uses exponential (quadratic) scaling so small slider changes produce more perceptible volume differences. */
    fun setMaxVolumePercent(percent: Int) {
        maxVolumePercent = percent.coerceIn(0, 100)
        // Apply quadratic progression: (percent/100)^2 for more perceptible changes at lower volumes.
        // 100% -> 1.0, 50% -> 0.25 (4x quieter), 30% -> 0.09 (11x quieter), 10% -> 0.01 (100x quieter)
        player.volume = volumeFor(maxVolumePercent)
    }

    /** Position de la piste [id] ; null si ce n'est pas elle que le lecteur tient. */
    fun positionMs(id: String): Long? = player.currentPosition.takeIf { player.currentMediaItem?.mediaId == id }

    /** Place choisie par appui long : le lecteur s'y rend s'il tient cette piste, sinon elle y attend. */
    fun seek(id: String, ms: Long) {
        val duration = _uiState.value.stories.firstOrNull { it.id == id }?.durationSeconds
        // Même règle qu'à l'écoute : placée juste avant la fin, la piste est lue.
        val finished = ms > 0 && duration != null && nearEnd(ms, duration * 1_000)
        val target = if (finished) 0L else ms
        if (player.currentMediaItem?.mediaId == id) {
            // Après la fin, le lecteur est resté « en lecture » : un saut relancerait le son tout seul.
            if (finished || player.playbackState == Player.STATE_ENDED) player.pause()
            player.seekTo(target)
        }
        viewModelScope.launch {
            // Sinon, une place choisie à la main remplace « lu ».
            if (finished) settings.markRead(id) else settings.unmarkRead(setOf(id))
            settings.setPosition(id, target)
        }
    }

    /** Tout le livre ou le podcast reprend du début. */
    fun resetProgress(folder: StoryItem) {
        val navigation = folderNavigableRepository ?: return
        viewModelScope.launch {
            val ids = navigation.trackIds(folder)
            // Une piste tenue par le lecteur réenregistrerait sa position : la ramener au début d'abord.
            if (player.currentMediaItem?.mediaId in ids) {
                player.pause()
                player.seekTo(0)
            }
            settings.resetProgress(folder.id, ids)
        }
    }

    private fun volumeFor(percent: Int): Float = (percent / 100f).pow(2)

    /** Enter a folder. Called when tapping a folder item. */
    fun openFolder(folder: StoryItem) {
        // Un double appui empilerait deux fois le même parent : il faudrait deux retours.
        if (!folder.isFolder || folderNavigableRepository == null || openingJob?.isActive == true) return
        openingJob = viewModelScope.launch {
            // Une aventure s'ouvre par-dessus la liste, qui reste telle quelle, recherche comprise.
            val book = folderNavigableRepository?.adventure(folder)
            if (book != null) return@launch openAdventure(folder, book)
            // La carte touchée reste sélectionnée au retour.
            // Depuis un résultat de recherche, le retour mène au dossier entier.
            val list = searchedFolder ?: _uiState.value.stories
            searchedFolder = null
            val opened = list.indexOfFirst { it.id == folder.id }.coerceAtLeast(0)
            _uiState.update { it.copy(currentIndex = opened) }
            parents.addLast(Parent(opened, folder.id, list))
            folderNavigableRepository!!.navigateInto(folder)
            reloadStories(startId = settings.bookmark(folder.id))
        }
    }

    private suspend fun openAdventure(folder: StoryItem, book: LoadedAdventure) {
        val saved = settings.adventurePath(folder.id)
        rememberPosition()  // de l'histoire qu'on quitte
        player.stop()
        player.clearMediaItems()
        playingBook = null
        preparedIndex = null
        val state = AdventureState(folder.id, book.adventure?.title ?: folder.title, book, book.adventure?.restore(saved))
        _uiState.update { it.copy(adventure = state, loadedId = null, unavailableMessage = null) }
        startChapter(play = false)
    }

    /** Met le chapitre courant dans le lecteur ; [play] ne vaut que si les horaires et le temps le permettent. */
    private fun startChapter(play: Boolean) {
        val state = _uiState.value.adventure ?: return
        val progress = state.progress ?: return
        if (progress.done) return
        val uri = state.audioUri
        if (uri == null) {
            _uiState.update { it.copy(adventure = state.copy(error = "Il manque un chapitre à cette histoire")) }
            return
        }
        _uiState.update { it.copy(adventure = state.copy(error = null)) }  // « Réessayer » rend l'écran d'écoute
        player.setMediaItem(MediaItem.Builder().setUri(uri).setMediaId(uri).build(), positions.value[uri] ?: 0L)
        player.playWhenReady = play && blocked.value == false
        player.prepare()
    }

    private fun endChapter() {
        val state = _uiState.value.adventure ?: return
        val adventure = state.book.adventure ?: return
        val progress = state.progress ?: return
        val uri = state.audioUri ?: return
        if (progress.done || player.currentMediaItem?.mediaId != uri) return
        viewModelScope.launch { settings.setPosition(uri, 0L) }
        val done = progress.copy(done = true)
        when (val step = adventure.next(progress.chapter)) {
            is NextStep.Chapter -> follow(step.id)
            is NextStep.Ask -> moveTo(state, done, done.encode())
            is NextStep.End -> {
                moveTo(state, done, null)  // rouvrir l'aventure la reprend au début
                viewModelScope.launch { settings.markRead(state.bookId) }
            }
        }
    }

    private fun moveTo(state: AdventureState, progress: AdventureProgress, saved: String?) {
        _uiState.update { it.copy(adventure = state.copy(progress = progress, error = null)) }
        viewModelScope.launch { settings.setAdventurePath(state.bookId, saved) }
    }

    private fun follow(chapter: String) {
        val state = _uiState.value.adventure ?: return
        val next = state.progress?.goTo(chapter) ?: return
        moveTo(state, next, next.encode())
        startChapter(play = true)
    }

    /** Ignoré si l'écran n'attend plus ce choix : un double appui ne saute pas de chapitre. */
    fun choose(option: AdventureOption) {
        val step = _uiState.value.adventure?.step as? NextStep.Ask ?: return
        if (option in step.choice.options) follow(option.destination)
    }

    fun restartAdventure() {
        val state = _uiState.value.adventure ?: return
        val start = state.book.adventure?.start ?: return
        if (state.step !is NextStep.End) return
        moveTo(state, AdventureProgress(listOf(start)), null)
        startChapter(play = true)
    }

    fun toggleAdventure() {
        val state = _uiState.value.adventure ?: return
        if (state.progress?.done != false) return
        when {
            player.isPlaying -> player.pause()
            blocked.value != false -> return
            player.currentMediaItem?.mediaId == state.audioUri && player.playbackState != Player.STATE_IDLE -> player.play()
            else -> startChapter(play = true)
        }
    }

    fun closeAdventure() {
        if (_uiState.value.adventure == null) return
        // La position se lit avant le premier point de suspension.
        viewModelScope.launch { rememberPosition() }
        player.stop()
        player.clearMediaItems()
        _uiState.update { it.copy(adventure = null) }
    }

    /** Exit current folder and go back to parent. */
    fun goBack() {
        if (folderNavigableRepository == null) return
        viewModelScope.launch {
            // Pendant une recherche, la flèche la ferme d'abord.
            if (searchedFolder != null) {
                searchedFolder = null
                return@launch reloadStories(startId = _uiState.value.loadedId)
            }
            folderNavigableRepository!!.navigateBack()
            val parent = parents.removeLastOrNull() ?: return@launch reloadStories()
            // La liste d'où l'on vient est réaffichée telle quelle : la reconstruire relit le dossier
            // et chaque flux. Le menu parent, lui, recharge tout par load().
            preparedIndex = null
            val canNavigateBack = folderNavigableRepository?.canNavigateBack() ?: false
            _uiState.update { it.copy(stories = parent.stories, currentIndex = parent.index, canNavigateBack = canNavigateBack, unavailableMessage = null) }
            loadDurations()
        }
    }

    /** Remplace la liste du dossier ouvert par les titres qui répondent à [query]. */
    fun search(query: String) {
        val repo = repository ?: return
        if (query.isBlank()) return
        viewModelScope.launch {
            val all = try {
                (repo as? PodcastRepository)?.searchable() ?: repo.list()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return@launch
            }
            val results = all.filter { matchesQuery(it.title, query.trim()) }
            searchedFolder = searchedFolder ?: _uiState.value.stories
            val index = results.indexOfFirst { it.id == _uiState.value.loadedId }.coerceAtLeast(0)
            preparedIndex = null
            _uiState.update { it.copy(stories = results, currentIndex = index, unavailableMessage = "Rien trouvé".takeIf { results.isEmpty() }) }
            loadDurations()
        }
    }

    /** Reload stories from current folder. */
    private suspend fun reloadStories(startIndex: Int = 0, startId: String? = null) {
        val repo = repository ?: return
        val listed = listOrNull(repo)
        val stories = listed.orEmpty()
        val canNavigateBack = folderNavigableRepository?.canNavigateBack() ?: false
        val marked = stories.indexOfFirst { it.id == startId }
        val index = if (marked >= 0) marked else startIndex.coerceIn(0, (stories.size - 1).coerceAtLeast(0))
        preparedIndex = null  // Stale - belongs to the previous folder's list
        _uiState.update { it.copy(stories = stories, currentIndex = index, canNavigateBack = canNavigateBack, unavailableMessage = FOLDER_ERROR.takeIf { listed == null }) }
        loadDurations()
        // Don't prepare playback automatically - wait for user to tap the item (onTogglePlayPause)
        // This avoids slow player.prepare() blocking the UI when entering a folder with many files
    }

    /** Durées des pistes et des livres, une à une après l'affichage : la liste ne s'ouvre pas plus lentement. */
    private fun loadDurations() {
        durationJob?.cancel()
        val repo = folderNavigableRepository ?: return
        durationJob = viewModelScope.launch {
            _uiState.value.stories.filter { it.durationSeconds == null }.forEach { story ->
                val tracks = if (story.isFolder) repo.trackDurations(story) else null
                val seconds = (if (tracks != null) tracks.values.sum().takeIf { it > 0 } else repo.duration(story)) ?: return@forEach
                _uiState.update { state ->
                    state.copy(stories = state.stories.map { if (it.id == story.id) it.copy(durationSeconds = seconds, trackDurations = tracks) else it })
                }
            }
        }
    }

    /** Null si la liste est illisible, typiquement quand l'autorisation sur le dossier est perdue. */
    private suspend fun listOrNull(repo: StoryRepository): List<StoryItem>? = try {
        repo.list()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    /** Vrai seulement si le lecteur est prêt sur l'élément demandé. */
    private suspend fun preparePlayback(index: Int): Boolean {
        val repo = repository ?: return false
        val stories = _uiState.value.stories
        val item = stories.getOrNull(index) ?: return false
        // Un fichier local dans un dossier est un chapitre : le livre entier forme la liste de lecture.
        val book = parents.lastOrNull()?.folderId?.takeIf { item.audioUri.startsWith("content:") }
        // Skip playback if this is a folder
        if (item.isFolder) return false
        return try {
            val uri = repo.resolvePlayableUri(item)
            rememberPosition()  // de l'histoire qu'on quitte
            val startAt = settings.position(item.id)
            if (_uiState.value.currentIndex != index) return false  // on est déjà passé à une autre
            _uiState.update { it.copy(unavailableMessage = null, loadedId = item.id) }
            // Une recherche ne raccourcit pas le livre : tous ses chapitres s'enchaînent.
            val tracks = if (book == null) listOf(item to uri) else (searchedFolder ?: stories).filter { !it.isFolder }.map { it to it.audioUri }
            playingBook = book
            player.setMediaItems(
                tracks.map { (track, trackUri) -> MediaItem.Builder().setUri(trackUri).setMediaId(track.id).build() },
                tracks.indexOfFirst { it.first.id == item.id },
                startAt,
            )
            bookmark(item.id)
            player.prepare()
            // Wait for a tap on the cover image (onTogglePlayPause) instead of auto-playing.
            player.playWhenReady = false
            preparedIndex = index
            true
        } catch (e: Exception) {
            // Hors ligne et pas encore en cache : repli sur un état lisible.
            preparedIndex = null
            _uiState.update { it.copy(unavailableMessage = "Indisponible hors ligne") }
            false
        }
    }

    /** Livre retiré de la boîte : le son s'arrête et le lecteur oublie ses fichiers. */
    fun forgetBook(folderId: String) {
        val open = _uiState.value.adventure?.bookId
        if (open != null && DocumentsContract.getDocumentId(Uri.parse(open)) == folderId) closeAdventure()
        val book = playingBook ?: return
        if (DocumentsContract.getDocumentId(Uri.parse(book)) != folderId) return
        // La position se lit avant le premier point de suspension : le temps du chapitre reste.
        viewModelScope.launch { rememberPosition() }
        player.stop()  // avant de vider : une liste vidée en lecture passerait pour un livre fini
        player.clearMediaItems()
        playingBook = null
        preparedIndex = null
        _uiState.update { it.copy(loadedId = null) }
    }

    override fun onCleared() {
        getApplication<Application>().unregisterReceiver(noisyReceiver)
        player.release()
        super.onCleared()
    }
}
