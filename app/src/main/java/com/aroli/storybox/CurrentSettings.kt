package com.aroli.storybox

import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.ContentFilter
import com.aroli.storybox.data.ContentMode
import com.aroli.storybox.data.DEFAULT_CONTENT_URL
import com.aroli.storybox.data.DEFAULT_PARENT_CODE
import com.aroli.storybox.data.ListeningHours
import kotlinx.coroutines.flow.first

/** La valeur de tous les réglages à un instant donné. */
data class CurrentSettings(
    val mode: ContentMode = ContentMode.LOCAL,
    val folderUri: String? = null,
    val contentUrl: String = DEFAULT_CONTENT_URL,
    val userAge: Int? = null,
    val storyLanguage: String = "fr",
    val selectedStoryIds: Set<String>? = null,
    val podcastsEnabled: Boolean = false,
    // hiddenPodcasts ne sert plus qu'à la migration : tant que borrowedPodcasts est null.
    val hiddenPodcasts: Set<String> = emptySet(),
    val borrowedPodcasts: Set<String>? = null,
    val maxVolumePercent: Int = 100,
    val sleepTimeoutMinutes: Int = 10,
    val showBatteryPercentage: Boolean = true,
    val showTimeDisplay: Boolean = true,
    val showPresentation: Boolean = true,
    val listeningHours: ListeningHours? = null,
    val dailyLimitMinutes: Int = 0,
    val contentFilter: ContentFilter? = null,
    val parentCode: String = DEFAULT_PARENT_CODE,
    val libraryEmail: String = "",
    // Jamais le mot de passe ici : le toString() de la data class le montrerait.
    val libraryConfigured: Boolean = false,
)

/** Les réglages qui doivent être connus avant le premier affichage ; les autres gardent leur défaut. */
suspend fun AppSettings.readInitialSettings() = CurrentSettings(
    mode = mode.first(),
    folderUri = folderUri.first(),
    contentUrl = contentUrl.first(),
    userAge = userAge.first(),
    storyLanguage = storyLanguage.first(),
    selectedStoryIds = selectedStoryIds.first(),
    podcastsEnabled = podcastsEnabled.first(),
    hiddenPodcasts = hiddenPodcasts.first(),
    borrowedPodcasts = borrowedPodcasts.first(),
    maxVolumePercent = maxVolumePercent.first(),
    // Lu une fois ici : la présentation décidée au lancement ne bouge pas quand le parent coche la case.
    showPresentation = showPresentation.first(),
)

/** Les réglages en direct : l'écran se redessine quand l'un d'eux change. */
@Composable
fun rememberCurrentSettings(appSettings: AppSettings, initial: CurrentSettings) = CurrentSettings(
    mode = appSettings.mode.collectAsStateWithLifecycle(initial.mode).value,
    folderUri = appSettings.folderUri.collectAsStateWithLifecycle(initial.folderUri).value,
    contentUrl = appSettings.contentUrl.collectAsStateWithLifecycle(initial.contentUrl).value,
    userAge = appSettings.userAge.collectAsStateWithLifecycle(initial.userAge).value,
    storyLanguage = appSettings.storyLanguage.collectAsStateWithLifecycle(initial.storyLanguage).value,
    selectedStoryIds = appSettings.selectedStoryIds.collectAsStateWithLifecycle(initial.selectedStoryIds).value,
    podcastsEnabled = appSettings.podcastsEnabled.collectAsStateWithLifecycle(initial.podcastsEnabled).value,
    hiddenPodcasts = appSettings.hiddenPodcasts.collectAsStateWithLifecycle(initial.hiddenPodcasts).value,
    borrowedPodcasts = appSettings.borrowedPodcasts.collectAsStateWithLifecycle(initial.borrowedPodcasts).value,
    maxVolumePercent = appSettings.maxVolumePercent.collectAsStateWithLifecycle(initial.maxVolumePercent).value,
    sleepTimeoutMinutes = appSettings.sleepTimeoutMinutes.collectAsStateWithLifecycle(initial.sleepTimeoutMinutes).value,
    showBatteryPercentage = appSettings.showBatteryPercentage.collectAsStateWithLifecycle(initial.showBatteryPercentage).value,
    showTimeDisplay = appSettings.showTimeDisplay.collectAsStateWithLifecycle(initial.showTimeDisplay).value,
    showPresentation = appSettings.showPresentation.collectAsStateWithLifecycle(initial.showPresentation).value,
    listeningHours = appSettings.listeningHours.collectAsStateWithLifecycle(initial.listeningHours).value,
    dailyLimitMinutes = appSettings.dailyLimitMinutes.collectAsStateWithLifecycle(initial.dailyLimitMinutes).value,
    contentFilter = appSettings.contentFilter.collectAsStateWithLifecycle(initial.contentFilter).value,
    parentCode = appSettings.parentCode.collectAsStateWithLifecycle(initial.parentCode).value,
    libraryEmail = appSettings.libraryEmail.collectAsStateWithLifecycle(initial.libraryEmail).value,
    libraryConfigured = appSettings.libraryConfigured.collectAsStateWithLifecycle(initial.libraryConfigured).value,
)
