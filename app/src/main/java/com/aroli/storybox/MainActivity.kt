package com.aroli.storybox

import androidx.compose.ui.Alignment
import com.aroli.storybox.ui.TimeWarningBanner
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.ContentMode
import com.aroli.storybox.data.DEFAULT_CONTENT_URL
import com.aroli.storybox.data.DEFAULT_PARENT_CODE
import com.aroli.storybox.data.FilteredStoryRepository
import com.aroli.storybox.data.GitHubContentRepository
import com.aroli.storybox.data.FolderNavigableRepository
import com.aroli.storybox.data.LocalFolderRepository
import com.aroli.storybox.data.PodcastRepository
import com.aroli.storybox.data.StoryItem
import com.aroli.storybox.data.StoryRepository
import com.aroli.storybox.data.PODCAST_SOURCES
import com.aroli.storybox.data.podcastName
import com.aroli.storybox.data.podcastSources
import com.aroli.storybox.data.refreshPodcastFeeds
import com.aroli.storybox.data.releaseWifiLocationPermission
import com.aroli.storybox.player.PlayerViewModel
import com.aroli.storybox.ui.NoUpdateDialog
import com.aroli.storybox.ui.NightModeScreen
import com.aroli.storybox.ui.ManageStoriesScreen
import com.aroli.storybox.ui.ParentCodeDialog
import com.aroli.storybox.ui.ParentSettingsScreen
import com.aroli.storybox.ui.LoadingScreen
import com.aroli.storybox.ui.SleepModeScreen
import com.aroli.storybox.ui.StoryBoxScreen
import com.aroli.storybox.ui.UpdateAvailableDialog
import com.aroli.storybox.ui.UpdateCheckingDialog
import com.aroli.storybox.ui.UpdateErrorDialog
import com.aroli.storybox.util.UpdateChecker
import com.aroli.storybox.util.VersionInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File

// Night-time eye comfort: black background, gray arrows/text.
private val NightColorScheme = darkColorScheme(
    background = Color.Black,
    onBackground = Color.Gray,
    surface = Color.Black,
    onSurface = Color.Gray,
    primary = Color.Gray,
    onPrimary = Color.Black,
)

class MainActivity : ComponentActivity() {

    private val playerViewModel: PlayerViewModel by viewModels()
    private lateinit var appSettings: AppSettings
    private lateinit var initialRepository: StoryRepository
    private var initialLastIndex: Int = 0
    private var initialMaxVolumePercent: Int = 100
    private var initialSelectedStoryIds: Set<String>? = null

    private val pickFolderLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            lifecycleScope.launch {
                appSettings.setFolderUri(uri.toString())
                appSettings.setMode(ContentMode.LOCAL)
            }
        }
    }

    // Hors cache et hors sauvegarde Android : le flux survit au manque de place.
    private val podcastDirectory by lazy { File(noBackupFilesDir, "podcasts") }

    private fun buildRepository(
        mode: ContentMode,
        folderUri: String?,
        contentUrl: String,
        selectedStoryIds: Set<String>?,
        userAge: Int?,
        storyLanguage: String,
        podcastsEnabled: Boolean,
        hiddenPodcasts: Set<String>,
    ): StoryRepository {
        val base = if (mode == ContentMode.LOCAL && folderUri != null) {
            LocalFolderRepository(applicationContext, Uri.parse(folderUri))
        } else {
            GitHubContentRepository(applicationContext, contentUrl).apply { setSelectedStoryIds(selectedStoryIds) }
        }
        val stories = FilteredStoryRepository(base, userAge, storyLanguage)
        if (!podcastsEnabled) return stories
        return PodcastRepository(stories, base as? FolderNavigableRepository, podcastDirectory, hiddenPodcasts) {
            podcastSources(applicationContext, folderUri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appSettings = AppSettings(applicationContext)

        // Preload all initial settings synchronously to avoid "No stories" flicker on startup
        var initialMode = ContentMode.WEB
        var initialFolderUri: String? = null
        var initialContentUrl = DEFAULT_CONTENT_URL
        var initialUserAge: Int? = null
        var initialStoryLanguage = "fr"
        var lastIndexOnStartup = 0
        var initialMaxVolumePercent = 100
        var initialSelectedStoryIds: Set<String>? = null
        var initialPodcastsEnabled = false
        var initialHiddenPodcasts = emptySet<String>()
        runBlocking {
            initialMode = appSettings.mode.first()
            initialFolderUri = appSettings.folderUri.first()
            initialContentUrl = appSettings.contentUrl.first()
            initialUserAge = appSettings.userAge.first()
            initialStoryLanguage = appSettings.storyLanguage.first()
            lastIndexOnStartup = appSettings.lastIndex.first()
            initialMaxVolumePercent = appSettings.maxVolumePercent.first()
            initialSelectedStoryIds = appSettings.selectedStoryIds.first()
            initialPodcastsEnabled = appSettings.podcastsEnabled.first()
            initialHiddenPodcasts = appSettings.hiddenPodcasts.first()
        }
        
        // Pre-load the repository with initial settings before setContent
        initialRepository = buildRepository(
            initialMode, initialFolderUri, initialContentUrl, initialSelectedStoryIds,
            initialUserAge, initialStoryLanguage, initialPodcastsEnabled, initialHiddenPodcasts,
        )
        this.initialLastIndex = lastIndexOnStartup
        this.initialMaxVolumePercent = initialMaxVolumePercent
        this.initialSelectedStoryIds = initialSelectedStoryIds

        // Kid-facing kiosk screen: ignore system back gesture (Phase 5 adds screen pinning on top of this).
        onBackPressedDispatcher.addCallback(this) { /* no-op */ }
        setContent {
            MaterialTheme(colorScheme = NightColorScheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val mode by appSettings.mode.collectAsStateWithLifecycle(initialValue = initialMode)
                    val folderUri by appSettings.folderUri.collectAsStateWithLifecycle(initialValue = initialFolderUri)
                    val contentUrl by appSettings.contentUrl.collectAsStateWithLifecycle(initialValue = initialContentUrl)
                    val userAge by appSettings.userAge.collectAsStateWithLifecycle(initialValue = initialUserAge)
                    val storyLanguage by appSettings.storyLanguage.collectAsStateWithLifecycle(initialValue = initialStoryLanguage)
                    val sleepTimeoutMinutes by appSettings.sleepTimeoutMinutes.collectAsStateWithLifecycle(initialValue = 10)
                    val showBatteryPercentage by appSettings.showBatteryPercentage.collectAsStateWithLifecycle(initialValue = true)
                    val listeningHours by appSettings.listeningHours.collectAsStateWithLifecycle(initialValue = null)
                    val showTimeDisplay by appSettings.showTimeDisplay.collectAsStateWithLifecycle(initialValue = true)
                    val maxVolumePercent by appSettings.maxVolumePercent.collectAsStateWithLifecycle(initialValue = initialMaxVolumePercent)
                    val selectedStoryIds by appSettings.selectedStoryIds.collectAsStateWithLifecycle(initialValue = initialSelectedStoryIds)
                    val podcastsEnabled by appSettings.podcastsEnabled.collectAsStateWithLifecycle(initialValue = initialPodcastsEnabled)
                    val hiddenPodcasts by appSettings.hiddenPodcasts.collectAsStateWithLifecycle(initialValue = initialHiddenPodcasts)
                    val parentCode by appSettings.parentCode.collectAsStateWithLifecycle(initialValue = DEFAULT_PARENT_CODE)
                    val uiState by playerViewModel.uiState.collectAsStateWithLifecycle()

                    val blocked by playerViewModel.blocked.collectAsStateWithLifecycle()
                    val readChapters by appSettings.readChapters.collectAsStateWithLifecycle(emptySet())
                    val listenedMs by playerViewModel.listenedMs.collectAsStateWithLifecycle()
                    val remaining by playerViewModel.remaining.collectAsStateWithLifecycle()
                    val dailyLimitMinutes by appSettings.dailyLimitMinutes.collectAsStateWithLifecycle(initialValue = 0)

                    var showSettings by remember { mutableStateOf(false) }
                    var showCodeDialog by remember { mutableStateOf(false) }
                    var showManageStories by remember { mutableStateOf(false) }
                    var manageStoriesCatalog by remember { mutableStateOf<List<StoryItem>>(emptyList()) }
                    var manageStoriesLoading by remember { mutableStateOf(false) }
                    var forceReloadKey by remember { mutableStateOf(0) }
                    var showSleepMode by remember { mutableStateOf(false) }
                    var lastInteractionTime by remember { mutableStateOf(System.currentTimeMillis()) }
                    var sleepCheckTimer by remember { mutableStateOf(0L) }  // Track sleep check cycles
                    var currentTime by remember { mutableStateOf("") }  // Current time display string

                    // Load initial repository on first composition to display stories (shows LoadingScreen while loading)
                    LaunchedEffect(Unit) {
                        playerViewModel.load(initialRepository, initialLastIndex)
                    }

                    // Apply the parental volume cap whenever it changes.
                    LaunchedEffect(maxVolumePercent) {
                        playerViewModel.setMaxVolumePercent(maxVolumePercent)
                    }

                    // Fetches the full unfiltered GitHub catalog for the "Manage Stories" picker when opened.
                    LaunchedEffect(showManageStories) {
                        if (showManageStories) {
                            manageStoriesLoading = true
                            val ghRepo = GitHubContentRepository(applicationContext, contentUrl)
                            ghRepo.forceRefreshManifest()  // Refresh from GitHub when opening Manage Stories
                            manageStoriesCatalog = ghRepo.listCatalog()
                            manageStoriesLoading = false
                        }
                    }

                    // Update time display every minute (or every second if preferred)
                    LaunchedEffect(showTimeDisplay) {
                        while (showTimeDisplay) {
                            val now = java.time.LocalTime.now()
                            currentTime = String.format("%02d:%02d", now.hour, now.minute)
                            delay(60000)  // Update every minute
                        }
                    }

                    // Update check timer on state changes (triggers recomposition of sleep effect)
                    LaunchedEffect(showSettings, showCodeDialog) {
                        sleepCheckTimer = System.currentTimeMillis()
                    }

                    // Update checker states
                    var showUpdateChecking by remember { mutableStateOf(false) }
                    var showUpdateAvailable by remember { mutableStateOf(false) }
                    var showNoUpdate by remember { mutableStateOf(false) }
                    var showUpdateError by remember { mutableStateOf<String?>(null) }
                    var latestVersion by remember { mutableStateOf<String?>(null) }
                    var releaseNotes by remember { mutableStateOf<String?>(null) }
                    var downloadUrl by remember { mutableStateOf<String?>(null) }

                    // (Re)loads the active repository whenever mode/folder/filters change, restoring the last bookmark.
                    LaunchedEffect(mode, folderUri, contentUrl, storyLanguage, selectedStoryIds, podcastsEnabled, hiddenPodcasts, forceReloadKey) {
                        val repository = buildRepository(
                            mode, folderUri, contentUrl, selectedStoryIds, userAge, storyLanguage, podcastsEnabled, hiddenPodcasts,
                        )
                        val startIndex = appSettings.lastIndex.first()
                        playerViewModel.load(repository, startIndex)
                    }

                    // Rafraîchit les flux au démarrage ; aucune requête tant que le parent n'a pas activé les podcasts.
                    // Aussi à la fermeture du menu parent : podcasts.txt a pu changer.
                    LaunchedEffect(podcastsEnabled, hiddenPodcasts, folderUri, showSettings) {
                        if (podcastsEnabled && !showSettings) {
                            val sources = withContext(Dispatchers.IO) { podcastSources(applicationContext, folderUri) }
                            if (refreshPodcastFeeds(podcastDirectory, hiddenPodcasts, sources)) forceReloadKey += 1
                        }
                    }

                    var parentPodcasts by remember { mutableStateOf(PODCAST_SOURCES) }
                    LaunchedEffect(showSettings, folderUri, forceReloadKey) {
                        if (showSettings) {
                            parentPodcasts = withContext(Dispatchers.IO) {
                                podcastSources(applicationContext, folderUri)
                                    .map { it.copy(name = podcastName(podcastDirectory, it)) }
                            }
                        }
                    }

                    // When closing Parent Settings, force reload to apply any filter changes that occurred while it was open.
                    LaunchedEffect(showSettings) {
                        if (!showSettings) {
                            val repository = buildRepository(
                                mode, folderUri, contentUrl, selectedStoryIds, userAge, storyLanguage, podcastsEnabled, hiddenPodcasts,
                            )
                            playerViewModel.load(repository, appSettings.lastIndex.first())
                        }
                    }

                    // Persists the current position on every navigation (survives reboot, Phase 5 step 14).
                    // Accueil seulement : le rechargement repart de là, un numéro de chapitre n'y veut rien dire.
                    LaunchedEffect(uiState.currentIndex, uiState.canNavigateBack) {
                        if (uiState.stories.isNotEmpty() && !uiState.canNavigateBack) {
                            appSettings.setLastIndex(uiState.currentIndex)
                        }
                    }

                    // Auto-sleep timer: never while a story is playing; the countdown restarts when
                    // playback stops or on any interaction (each key change restarts this effect).
                    LaunchedEffect(sleepTimeoutMinutes, sleepCheckTimer, lastInteractionTime, uiState.isPlaying, showSettings, showCodeDialog, showSleepMode) {
                        if (sleepTimeoutMinutes > 0 && !uiState.isPlaying && !showSettings && !showCodeDialog && !showSleepMode) {
                            delay(sleepTimeoutMinutes * 60 * 1000L)
                            showSleepMode = true
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (showSleepMode) {
                            SleepModeScreen(onWake = {
                                showSleepMode = false
                                lastInteractionTime = System.currentTimeMillis()
                            })
                        } else if (showManageStories) {
                            ManageStoriesScreen(
                                catalog = manageStoriesCatalog,
                                initiallySelectedIds = selectedStoryIds,
                                isLoading = manageStoriesLoading,
                                userAge = userAge,
                                onUserAgeChange = { age -> lifecycleScope.launch { appSettings.setUserAge(age) } },
                                storyLanguage = storyLanguage,
                                onStoryLanguageChange = { lang -> lifecycleScope.launch { appSettings.setStoryLanguage(lang) } },
                                onSave = { ids ->
                                    lifecycleScope.launch { appSettings.setSelectedStoryIds(ids) }
                                    showManageStories = false
                                },
                                onClose = { showManageStories = false },
                            )
                        } else if (showSettings) {
                            ParentSettingsScreen(
                                mode = mode,
                                onModeChange = { newMode -> lifecycleScope.launch { appSettings.setMode(newMode) } },
                                onPickFolder = { pickFolderLauncher.launch(null) },
                                onClearCache = {
                                    appSettings.clearCache()
                                    forceReloadKey += 1  // Trigger repository reload with fresh data
                                },
                                sleepTimeoutMinutes = sleepTimeoutMinutes,
                                onSleepTimeoutChange = { minutes -> lifecycleScope.launch { appSettings.setSleepTimeoutMinutes(minutes) } },
                                showBatteryPercentage = showBatteryPercentage,
                                onShowBatteryPercentageChange = { show -> lifecycleScope.launch { appSettings.setShowBatteryPercentage(show) } },
                                dailyLimitMinutes = dailyLimitMinutes,
                                onDailyLimitChange = { minutes -> lifecycleScope.launch { appSettings.setDailyLimitMinutes(minutes) } },
                                listenedMinutes = (listenedMs / 60_000).toInt(),
                                listeningHours = listeningHours,
                                onListeningHoursChange = { hours -> lifecycleScope.launch { appSettings.setListeningHours(hours) } },
                                showTimeDisplay = showTimeDisplay,
                                onShowTimeDisplayChange = { show -> lifecycleScope.launch { appSettings.setShowTimeDisplay(show) } },
                                maxVolumePercent = maxVolumePercent,
                                onMaxVolumePercentChange = { percent -> lifecycleScope.launch { appSettings.setMaxVolumePercent(percent) } },
                                onManageStories = { showManageStories = true },
                                onChangeCode = { code -> lifecycleScope.launch { appSettings.setParentCode(code) } },
                                onQuitApp = {
                                    lifecycleScope.launch {
                                        // Sinon Android relance aussitôt Aroli, imposé comme écran d'accueil.
                                        releaseHomeIfDeviceOwner()
                                        try {
                                            stopLockTask()
                                        } catch (e: IllegalArgumentException) {
                                            // Was not pinned - nothing to undo.
                                        }
                                        delay(200)  // Brief delay to ensure stopLockTask completes before finishing.
                                        finishAndRemoveTask()
                                    }
                                },
                                onRemoveKiosk = if (isDeviceOwner()) {
                                    {
                                        removeDeviceOwner()
                                        finishAndRemoveTask()
                                    }
                                } else {
                                    null
                                },
                                onClose = { 
                                    showSettings = false
                                    lastInteractionTime = System.currentTimeMillis()
                                },
                                folderUri = folderUri,
                                contentUrl = contentUrl,
                                onContentUrlChange = { url -> lifecycleScope.launch { appSettings.setContentUrl(url) } },
                                podcastsEnabled = podcastsEnabled,
                                hiddenPodcasts = hiddenPodcasts,
                                podcasts = parentPodcasts,
                                onPodcastShownChange = { id, shown -> lifecycleScope.launch { appSettings.setPodcastShown(id, shown) } },
                                onPodcastsEnabledChange = { enabled -> lifecycleScope.launch { appSettings.setPodcastsEnabled(enabled) } },
                                onCheckUpdates = {
                                    showUpdateChecking = true
                                    lifecycleScope.launch {
                                        try {
                                            val updateInfo = UpdateChecker.checkForUpdates(this@MainActivity)
                                            showUpdateChecking = false

                                            when {
                                                updateInfo.error != null -> {
                                                    showUpdateError = updateInfo.error
                                                }
                                                updateInfo.isUpdateAvailable -> {
                                                    latestVersion = updateInfo.latestVersion
                                                    releaseNotes = updateInfo.releaseNotes
                                                    downloadUrl = updateInfo.downloadUrl
                                                    showUpdateAvailable = true
                                                }
                                                else -> {
                                                    showNoUpdate = true
                                                }
                                            }
                                        } catch (e: Exception) {
                                            showUpdateChecking = false
                                            showUpdateError = "Erreur : ${e.localizedMessage ?: e.message ?: "erreur inconnue"}"
                                            e.printStackTrace()
                                        }
                                    }
                                },
                            )
                        } else if (blocked == true) {
                            NightModeScreen(
                                showBatteryPercentage = showBatteryPercentage,
                                onOpenParentMenu = { 
                                    lastInteractionTime = System.currentTimeMillis()
                                    showCodeDialog = true 
                                },
                            )
                        } else if (uiState.isLoading || blocked == null) {
                            // Show loading screen while stories are being loaded
                            LoadingScreen()
                        } else {
                            StoryBoxScreen(
                                stories = uiState.stories,
                                currentIndex = uiState.currentIndex,
                                readIds = readChapters,
                                unavailableMessage = uiState.unavailableMessage,
                                // La pastille ne reflète que l'élément affiché, pas un son resté d'un autre dossier.
                                isPlaying = uiState.isPlaying && uiState.loadedId == uiState.stories.getOrNull(uiState.currentIndex)?.id,
                                isBuffering = uiState.isBuffering && uiState.loadedId == uiState.stories.getOrNull(uiState.currentIndex)?.id,
                                downloadingId = uiState.downloadingId,
                                downloadPercent = uiState.downloadPercent,
                                onDownload = { index ->
                                    lastInteractionTime = System.currentTimeMillis()
                                    playerViewModel.download(index)
                                },
                                onSelectEpisode = { index ->
                                    lastInteractionTime = System.currentTimeMillis()
                                    playerViewModel.selectEpisode(index)
                                },
                                // Faire défiler compte comme une activité pour la mise en veille.
                                onBrowse = { lastInteractionTime = System.currentTimeMillis() },
                                onOpenParentMenu = { 
                                    lastInteractionTime = System.currentTimeMillis()
                                    showCodeDialog = true 
                                },
                                onOpenFolder = { folder ->
                                    lastInteractionTime = System.currentTimeMillis()
                                    playerViewModel.openFolder(folder)
                                },
                                onGoBack = {
                                    lastInteractionTime = System.currentTimeMillis()
                                    playerViewModel.goBack()
                                },
                                canNavigateBack = uiState.canNavigateBack,
                                showBatteryPercentage = showBatteryPercentage,
                                showTimeDisplay = showTimeDisplay,
                                currentTime = currentTime,
                            )
                        }

                        if (!showSettings && !showManageStories) {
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
                                expectedCode = parentCode,
                                appVersion = VersionInfo.getAppVersion(this@MainActivity),
                                onSuccess = {
                                    lastInteractionTime = System.currentTimeMillis()
                                    showCodeDialog = false
                                    showSettings = true
                                },
                                onDismiss = { 
                                    lastInteractionTime = System.currentTimeMillis()
                                    showCodeDialog = false 
                                },
                            )
                        }

                        // Update dialogs
                        if (showUpdateChecking) {
                            UpdateCheckingDialog(onDismiss = { showUpdateChecking = false })
                        }
                        if (showUpdateAvailable && latestVersion != null) {
                            UpdateAvailableDialog(
                                latestVersion = latestVersion!!,
                                releaseNotes = releaseNotes,
                                downloadUrl = downloadUrl,
                                onDismiss = { showUpdateAvailable = false },
                            )
                        }
                        if (showNoUpdate) {
                            NoUpdateDialog(onDismiss = { showNoUpdate = false })
                        }
                        if (showUpdateError != null) {
                            UpdateErrorDialog(
                                error = showUpdateError!!,
                                onDismiss = { showUpdateError = null },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyDeviceOwnerLockTaskConfigIfEnrolled()
        try {
            // Self-service screen pinning (no Device Owner needed) - accepted trade-off if unavailable/declined.
            startLockTask()
        } catch (e: IllegalArgumentException) {
            // Not eligible for lock task mode on this device/build - ignored.
        }
    }

    /**
     * If Aroli has been enrolled as Device Owner (dpm set-device-owner or QR provisioning - see AdminReceiver),
     * whitelist itself for lock task mode and hide the system unpin gesture entirely. No-op otherwise.
     */
    private fun applyDeviceOwnerLockTaskConfigIfEnrolled() {
        val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
        if (!dpm.isDeviceOwnerApp(packageName)) return
        val admin = ComponentName(this, AdminReceiver::class.java)
        dpm.setLockTaskPackages(admin, arrayOf(packageName))
        // setLockTaskFeatures n'existe qu'à partir d'API 28 ; avant, le lock task masque déjà tout.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
        }
        // Impose Aroli comme écran d'accueil : c'est ce qui le lance au démarrage.
        val home = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        dpm.addPersistentPreferredActivity(admin, home, ComponentName(this, MainActivity::class.java))
    }

    private fun isDeviceOwner(): Boolean =
        getSystemService(DevicePolicyManager::class.java)?.isDeviceOwnerApp(packageName) == true

    /** Renonce au Device Owner : sans cela, seule une réinitialisation d'usine libère le téléphone. */
    @Suppress("DEPRECATION")
    private fun removeDeviceOwner() {
        val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
        if (!dpm.isDeviceOwnerApp(packageName)) return
        releaseWifiLocationPermission(this)
        releaseHomeIfDeviceOwner()
        try {
            stopLockTask()
        } catch (e: RuntimeException) {
            // Pas épinglé, ou refus du système : cela ne doit pas empêcher de renoncer.
        }
        dpm.clearDeviceOwnerApp(packageName)
    }

    private fun releaseHomeIfDeviceOwner() {
        val dpm = getSystemService(DevicePolicyManager::class.java) ?: return
        if (!dpm.isDeviceOwnerApp(packageName)) return
        dpm.clearPackagePersistentPreferredActivities(ComponentName(this, AdminReceiver::class.java), packageName)
    }
}
