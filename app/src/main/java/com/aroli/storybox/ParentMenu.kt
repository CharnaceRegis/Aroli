package com.aroli.storybox

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.lifecycle.lifecycleScope
import com.aroli.storybox.data.AppSettings
import com.aroli.storybox.data.checkLibraryAccount
import com.aroli.storybox.data.listLibrary
import com.aroli.storybox.ui.ParentSettingsScreen
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Branche l'écran du menu parent sur les réglages et le kiosque. */
@Composable
fun ParentMenu(
    activity: ComponentActivity,
    appSettings: AppSettings,
    settings: CurrentSettings,
    listenedMs: Long,
    limitTodayMinutes: Int,
    onPickFolder: () -> Unit,
    onClose: () -> Unit,
) {
    // lifecycleScope : l'enregistrement va au bout même si l'écran se ferme.
    fun save(write: suspend AppSettings.() -> Unit) {
        activity.lifecycleScope.launch { appSettings.write() }
    }
    ParentSettingsScreen(
        onPickFolder = onPickFolder,
        sleepTimeoutMinutes = settings.sleepTimeoutMinutes,
        onSleepTimeoutChange = { save { setSleepTimeoutMinutes(it) } },
        showBatteryPercentage = settings.showBatteryPercentage,
        onShowBatteryPercentageChange = { save { setShowBatteryPercentage(it) } },
        dailyLimitMinutes = settings.dailyLimitMinutes,
        onDailyLimitChange = { save { setDailyLimitMinutes(it) } },
        listenedSeconds = (listenedMs / 1000).toInt(),
        limitTodayMinutes = limitTodayMinutes,
        onAddBonus = { save { addBonus(LocalDate.now().toString(), it) } },
        onResetListening = { save { resetListening(LocalDate.now().toString()) } },
        listeningHours = settings.listeningHours,
        onListeningHoursChange = { save { setListeningHours(it) } },
        showTimeDisplay = settings.showTimeDisplay,
        showPresentation = settings.showPresentation,
        onShowPresentationChange = { save { setShowPresentation(it) } },
        onShowTimeDisplayChange = { save { setShowTimeDisplay(it) } },
        maxVolumePercent = settings.maxVolumePercent,
        onMaxVolumePercentChange = { save { setMaxVolumePercent(it) } },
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
        podcastsEnabled = settings.podcastsEnabled,
        onPodcastsEnabledChange = { save { setPodcastsEnabled(it) } },
        libraryEmail = settings.libraryEmail,
        libraryConfigured = settings.libraryConfigured,
        onTestLibrary = { email, password ->
            checkLibraryAccount(
                email = email,
                typedPassword = password,
                savedPassword = appSettings.libraryCredentials()?.password,
                list = { listLibrary(it) },
                save = appSettings::setLibraryAccount,
            )
        },
    )
}
