package com.aroli.storybox

import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.CodeAttempts
import com.aroli.storybox.data.presentationItems
import com.aroli.storybox.data.presentationVisible
import com.aroli.storybox.data.refreshPodcastFeeds
import com.aroli.storybox.data.removableFolder
import com.aroli.storybox.player.PlayerViewModel
import com.aroli.storybox.ui.AdventureScreen
import com.aroli.storybox.ui.LibraryScreen
import com.aroli.storybox.ui.LoadingScreen
import com.aroli.storybox.ui.NightModeScreen
import com.aroli.storybox.ui.ParentCodeDialog
import com.aroli.storybox.ui.PresentationScreen
import com.aroli.storybox.ui.SleepModeScreen
import com.aroli.storybox.ui.TimeWarningBanner
import com.aroli.storybox.util.VersionInfo
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Durée minimale de l'ouverture, en millisecondes. */
private const val INTRO_MILLIS = 5000L
private const val INTRO_FADE_MILLIS = 700

/** La racine de l'interface : les tâches de fond, puis le choix de l'écran à afficher. */
@Composable
fun AroliApp(
    activity: ComponentActivity,
    appSettings: AppSettings,
    initialSettings: CurrentSettings,
    playerViewModel: PlayerViewModel,
    libraryViewModel: LibraryViewModel,
    onPickFolder: () -> Unit,
) {
    val settings = rememberCurrentSettings(appSettings, initialSettings)
    val uiState by playerViewModel.uiState.collectAsStateWithLifecycle()
    val blocked by playerViewModel.blocked.collectAsStateWithLifecycle()
    val readChapters by appSettings.readChapters.collectAsStateWithLifecycle(emptySet())
    val positions by appSettings.positions.collectAsStateWithLifecycle(emptyMap())
    val listenedMs by playerViewModel.listenedMs.collectAsStateWithLifecycle()
    val limitTodayMinutes by playerViewModel.limitTodayMinutes.collectAsStateWithLifecycle()
    val remaining by playerViewModel.remaining.collectAsStateWithLifecycle()
    val library by libraryViewModel.state.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }
    var showCodeDialog by remember { mutableStateOf(false) }
    // Hors du dialogue : le fermer puis le rouvrir ne remet pas l'attente à zéro.
    var codeFailures by rememberSaveable { mutableStateOf(0) }
    var codeLockedUntil by rememberSaveable { mutableStateOf(0L) }
    var showLibrary by remember { mutableStateOf(false) }
    var showInfo by remember { mutableStateOf(false) }
    var forceReloadKey by remember { mutableStateOf(0) }
    var newFeedPending by remember { mutableStateOf(false) }
    var showSleepMode by remember { mutableStateOf(false) }
    var lastInteractionTime by remember { mutableStateOf(System.currentTimeMillis()) }
    var sleepCheckTimer by remember { mutableStateOf(0L) }  // Track sleep check cycles
    var currentTime by remember { mutableStateOf("") }  // Current time display string

    fun onInteraction() {
        lastInteractionTime = System.currentTimeMillis()
    }

    // Apply the parental volume cap whenever it changes.
    LaunchedEffect(settings.maxVolumePercent) {
        playerViewModel.setMaxVolumePercent(settings.maxVolumePercent)
    }

    // Relue chaque seconde pour changer pile avec la minute, y compris après une veille.
    // Une valeur identique ne redessine rien.
    LaunchedEffect(settings.showTimeDisplay) {
        while (settings.showTimeDisplay) {
            val now = java.time.LocalTime.now()
            currentTime = String.format(Locale.getDefault(), "%02d:%02d", now.hour, now.minute)
            delay(1000)
        }
    }

    // Ouverture au lancement : le chargement seul est trop bref pour lire « Aroli ».
    // rememberSaveable : le passage portrait/paysage du menu parent ne la rejoue pas.
    var introDone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(INTRO_MILLIS)
        introDone = true
    }

    // Décidée au lancement : la valeur enregistrée au démarrage, pas celle que le parent coche en séance.
    // Elle ne tombe à faux qu'au « C'est parti » : une appli tuée en route remontre la présentation.
    var presentationPending by rememberSaveable { mutableStateOf(initialSettings.showPresentation) }

    // Update check timer on state changes (triggers recomposition of sleep effect)
    LaunchedEffect(showSettings, showCodeDialog) {
        sleepCheckTimer = System.currentTimeMillis()
    }

    // Seul chargement de la liste : au démarrage, quand un réglage change et à la fermeture
    // du menu parent (le dossier ou podcasts.txt ont pu changer). Rien tant que le menu est ouvert.
    LaunchedEffect(
        settings.folderUri, settings.podcastsEnabled, settings.borrowedPodcasts, forceReloadKey, showSettings,
    ) {
        if (showSettings) return@LaunchedEffect
        val repository = activity.buildRepository(settings)
        val startIndex = appSettings.lastIndex.first()
        playerViewModel.load(repository, startIndex)
    }

    // Rafraîchit les flux des émissions empruntées au démarrage et à chaque emprunt ; aucune requête
    // tant que les podcasts sont désactivés. Aussi à la fermeture du menu parent.
    LaunchedEffect(settings.podcastsEnabled, settings.borrowedPodcasts, settings.folderUri, showSettings) {
        if (settings.podcastsEnabled && !showSettings) {
            val sources = withContext(Dispatchers.IO) { activity.homePodcasts(settings) }
            if (refreshPodcastFeeds(activity.podcastDirectory, sources)) newFeedPending = true
        }
    }

    // Un nouveau flux ou un livre emprunté recharge la liste, mais pas depuis un livre : le
    // rechargement ramène à l'accueil. Dans la bibliothèque il passe inaperçu.
    LaunchedEffect(newFeedPending, uiState.canNavigateBack, uiState.adventure == null) {
        if (newFeedPending && !uiState.canNavigateBack && uiState.adventure == null) {
            newFeedPending = false
            forceReloadKey += 1
        }
    }

    // Un livre emprunté ou retiré : l'accueil suit, par le même chemin qu'un nouveau flux.
    LaunchedEffect(library.boxChanges) {
        if (library.boxChanges > 0) newFeedPending = true
    }

    // La nuit ou le quota ferment la bibliothèque et la relecture : on ne les retrouve pas au réveil.
    LaunchedEffect(blocked) {
        if (blocked == true) {
            showLibrary = false
            showInfo = false
        }
    }

    // Persists the current position on every navigation (survives reboot, Phase 5 step 14).
    // Accueil seulement : le rechargement repart de là, un numéro de chapitre n'y veut rien dire.
    LaunchedEffect(uiState.currentIndex, uiState.canNavigateBack) {
        if (uiState.stories.isNotEmpty() && !uiState.canNavigateBack) {
            appSettings.setLastIndex(uiState.currentIndex)
        }
    }

    // L'écran reste allumé pendant un téléchargement.
    val view = LocalView.current
    val downloading = library.downloading != null
    DisposableEffect(downloading) {
        view.keepScreenOn = downloading
        onDispose { view.keepScreenOn = false }
    }

    // Auto-sleep timer: never while a story is playing; the countdown restarts when
    // playback stops or on any interaction (each key change restarts this effect).
    LaunchedEffect(settings.sleepTimeoutMinutes, sleepCheckTimer, lastInteractionTime, uiState.isPlaying, showSettings, showCodeDialog, showSleepMode, downloading) {
        if (settings.sleepTimeoutMinutes > 0 && !uiState.isPlaying && !downloading && !showSettings && !showCodeDialog && !showSleepMode) {
            delay(settings.sleepTimeoutMinutes * 60 * 1000L)
            showSleepMode = true
        }
    }

    // Ouverture au lancement, puis attente de la liste des histoires.
    val opening = !introDone || uiState.isLoading || blocked == null

    // Faux au premier affichage de l'accueil, même si la liste arrive après les 5 s : les
    // vignettes entrent alors une à une. Ensuite elles sont simplement là.
    var revealed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(opening) {
        if (!opening) revealed = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // L'ordre compte : la première condition vraie l'emporte.
        if (showSleepMode) {
            SleepModeScreen(onWake = {
                showSleepMode = false
                onInteraction()
            })
        } else if (showSettings) {
            ParentMenu(
                activity = activity,
                appSettings = appSettings,
                settings = settings,
                listenedMs = listenedMs,
                limitTodayMinutes = limitTodayMinutes,
                onPickFolder = onPickFolder,
                onClose = {
                    showSettings = false
                    onInteraction()
                },
            )
        } else if (blocked == true) {
            NightModeScreen(
                showBatteryPercentage = settings.showBatteryPercentage,
                onOpenParentMenu = {
                    onInteraction()
                    showCodeDialog = true
                },
            )
        } else if (showLibrary && blocked == false) {
            LibraryScreen(
                state = library,
                coverRequest = libraryViewModel::coverRequest,
                onDownload = { book ->
                    onInteraction()
                    libraryViewModel.download(book)
                },
                onRemove = { book ->
                    onInteraction()
                    // Le son s'arrête avant que les fichiers disparaissent.
                    removableFolder(book.name, library.folders)?.let { playerViewModel.forgetBook(it.id) }
                    libraryViewModel.remove(book)
                },
                onFreePodcast = { source ->
                    onInteraction()
                    libraryViewModel.freePodcast(source)
                },
                onBorrowPodcast = { source ->
                    onInteraction()
                    libraryViewModel.borrowPodcast(source)
                },
                onReturnPodcast = { source ->
                    onInteraction()
                    libraryViewModel.returnPodcast(source)
                },
                onBrowse = ::onInteraction,
                onClose = {
                    showLibrary = false
                    onInteraction()
                },
            )
        } else if (showInfo && blocked == false) {
            // Relecture voulue par l'enfant : la liste se rejoue, rien n'est écrit dans les réglages.
            PresentationScreen(
                items = presentationItems(hasLibrary = true),
                replay = true,
                onDone = {
                    showInfo = false
                    onInteraction()
                },
            )
        } else if (presentationVisible(presentationPending, opening, blocked)) {
            PresentationScreen(
                items = presentationItems(hasLibrary = true),
                onDone = {
                    presentationPending = false
                    onInteraction()
                    activity.lifecycleScope.launch { appSettings.setShowPresentation(false) }
                },
            )
        } else if (uiState.adventure != null && blocked == false) {
            uiState.adventure?.let { adventure ->
                AdventureScreen(
                    state = adventure,
                    isPlaying = uiState.isPlaying,
                    isBuffering = uiState.isBuffering,
                    onToggle = {
                        onInteraction()
                        playerViewModel.toggleAdventure()
                    },
                    onChoose = { option ->
                        onInteraction()
                        playerViewModel.choose(option)
                    },
                    onRestart = {
                        onInteraction()
                        playerViewModel.restartAdventure()
                    },
                    onClose = {
                        onInteraction()
                        playerViewModel.closeAdventure()
                    },
                    onOpenParentMenu = { showCodeDialog = true },
                )
            }
        } else if (!uiState.isLoading && blocked == false) {
            // Composé sous l'ouverture dès que la liste est là : les couvertures se chargent
            // et le fondu ne démarre pas sur un écran encore à dessiner.
            KidScreen(
                uiState = uiState,
                settings = settings,
                readIds = readChapters,
                savedPositions = positions,
                revealed = revealed,
                currentTime = currentTime,
                player = playerViewModel,
                onInteraction = ::onInteraction,
                onOpenParentMenu = { showCodeDialog = true },
                onOpenInfo = { showInfo = true },
                onPickFolder = onPickFolder,
                onFilterChange = { filter -> activity.lifecycleScope.launch { appSettings.setContentFilter(filter) } },
                onOpenLibrary = {
                    libraryViewModel.open()
                    showLibrary = true
                },
            )
        }

        // L'ouverture recouvre tout et s'efface en fondu sur l'écran suivant.
        AnimatedVisibility(
            visible = opening && !showSleepMode && !showSettings && blocked != true,
            enter = EnterTransition.None,
            exit = fadeOut(tween(INTRO_FADE_MILLIS)),
        ) {
            LoadingScreen()
        }

        if (!showSettings) {
            TimeWarningBanner(
                remainingMinutes = remaining,
                blocked = blocked == true,
                isPlaying = uiState.isPlaying,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Parent code dialog - always visible (accessible from night mode and story screen)
        if (showCodeDialog) {
            ParentCodeDialog(
                expectedCode = settings.parentCode,
                appVersion = VersionInfo.getAppVersion(activity),
                attempts = CodeAttempts(codeFailures, codeLockedUntil),
                onAttempts = {
                    codeFailures = it.failures
                    codeLockedUntil = it.lockedUntil
                },
                onSuccess = {
                    onInteraction()
                    showCodeDialog = false
                    showSettings = true
                },
                onDismiss = {
                    onInteraction()
                    showCodeDialog = false
                },
            )
        }
    }
}
