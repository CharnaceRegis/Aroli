package com.aroli.storybox

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.GitHubContentRepository
import com.aroli.storybox.data.PodcastSource
import com.aroli.storybox.data.LibraryCredentials
import com.aroli.storybox.data.LibraryListing
import com.aroli.storybox.data.StoryItem
import com.aroli.storybox.data.libraryMessage
import com.aroli.storybox.data.listLibrary
import com.aroli.storybox.ui.ManageStoriesScreen
import com.aroli.storybox.ui.ParentSettingsScreen
import kotlinx.coroutines.launch

/** Branche l'écran du menu parent sur les réglages et le kiosque. */
@Composable
fun ParentMenu(
    activity: ComponentActivity,
    appSettings: AppSettings,
    settings: CurrentSettings,
    listenedMs: Long,
    podcasts: List<PodcastSource>,
    onPickFolder: () -> Unit,
    onReload: () -> Unit,
    onManageStories: () -> Unit,
    onClose: () -> Unit,
) {
    // lifecycleScope : l'enregistrement va au bout même si l'écran se ferme.
    fun save(write: suspend AppSettings.() -> Unit) {
        activity.lifecycleScope.launch { appSettings.write() }
    }
    ParentSettingsScreen(
        mode = settings.mode,
        onModeChange = { save { setMode(it) } },
        onPickFolder = onPickFolder,
        onClearCache = {
            appSettings.clearCache()
            onReload()  // Trigger repository reload with fresh data
        },
        sleepTimeoutMinutes = settings.sleepTimeoutMinutes,
        onSleepTimeoutChange = { save { setSleepTimeoutMinutes(it) } },
        showBatteryPercentage = settings.showBatteryPercentage,
        onShowBatteryPercentageChange = { save { setShowBatteryPercentage(it) } },
        dailyLimitMinutes = settings.dailyLimitMinutes,
        onDailyLimitChange = { save { setDailyLimitMinutes(it) } },
        listenedMinutes = (listenedMs / 60_000).toInt(),
        listeningHours = settings.listeningHours,
        onListeningHoursChange = { save { setListeningHours(it) } },
        showTimeDisplay = settings.showTimeDisplay,
        onShowTimeDisplayChange = { save { setShowTimeDisplay(it) } },
        maxVolumePercent = settings.maxVolumePercent,
        onMaxVolumePercentChange = { save { setMaxVolumePercent(it) } },
        onManageStories = onManageStories,
        onChangeCode = { save { setParentCode(it) } },
        onQuitApp = { activity.lifecycleScope.launch { activity.quitKiosk() } },
        onRemoveKiosk = if (activity.isDeviceOwner()) {
            {
                activity.removeDeviceOwner()
                activity.finishAndRemoveTask()
            }
        } else {
            null
        },
        onClose = onClose,
        folderUri = settings.folderUri,
        contentUrl = settings.contentUrl,
        onContentUrlChange = { save { setContentUrl(it) } },
        podcastsEnabled = settings.podcastsEnabled,
        hiddenPodcasts = settings.hiddenPodcasts,
        podcasts = podcasts,
        onPodcastShownChange = { id, shown -> save { setPodcastShown(id, shown) } },
        onPodcastsEnabledChange = { save { setPodcastsEnabled(it) } },
        libraryEmail = settings.libraryEmail,
        libraryConfigured = settings.libraryConfigured,
        onTestLibrary = { email, password ->
            val secret = password.trim().ifEmpty { appSettings.libraryCredentials()?.password.orEmpty() }
            if (secret.isEmpty()) {
                "Saisir le mot de passe d'application"
            } else {
                val listing = listLibrary(LibraryCredentials(email.trim(), secret))
                // Enregistré seulement si Koofr l'accepte : une faute de frappe n'écrase pas le bon.
                if (listing is LibraryListing.Success) appSettings.setLibraryAccount(email, password)
                libraryMessage(listing)
            }
        },
    )
}

/** « Gérer les histoires » (mode web) : charge le catalogue complet, sans filtres, à l'ouverture. */
@Composable
fun StoryPicker(
    activity: ComponentActivity,
    appSettings: AppSettings,
    settings: CurrentSettings,
    onClose: () -> Unit,
) {
    var catalog by remember { mutableStateOf<List<StoryItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        val repository = GitHubContentRepository(activity.applicationContext, settings.contentUrl)
        repository.forceRefreshManifest()  // Refresh from GitHub when opening Manage Stories
        catalog = repository.listCatalog()
        isLoading = false
    }

    ManageStoriesScreen(
        catalog = catalog,
        initiallySelectedIds = settings.selectedStoryIds,
        isLoading = isLoading,
        userAge = settings.userAge,
        onUserAgeChange = { age -> activity.lifecycleScope.launch { appSettings.setUserAge(age) } },
        storyLanguage = settings.storyLanguage,
        onStoryLanguageChange = { lang -> activity.lifecycleScope.launch { appSettings.setStoryLanguage(lang) } },
        onSave = { ids ->
            activity.lifecycleScope.launch { appSettings.setSelectedStoryIds(ids) }
            onClose()
        },
        onClose = onClose,
    )
}
