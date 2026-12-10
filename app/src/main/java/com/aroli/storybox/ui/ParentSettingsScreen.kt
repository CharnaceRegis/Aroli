package com.aroli.storybox.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import com.aroli.storybox.data.PODCAST_SOURCES
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aroli.storybox.data.ContentMode
import com.aroli.storybox.data.normalizeContentUrl
import com.aroli.storybox.util.VersionInfo

/** "Parent Settings" screen (PIN-gated): mode, folder, AI/age/language filters, code, quit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentSettingsScreen(
    mode: ContentMode,
    onModeChange: (ContentMode) -> Unit,
    onPickFolder: () -> Unit,
    onClearCache: () -> Unit,
    sleepTimeoutMinutes: Int,
    onSleepTimeoutChange: (Int) -> Unit,
    showBatteryPercentage: Boolean,
    onShowBatteryPercentageChange: (Boolean) -> Unit,
    dailyLimitMinutes: Int,
    onDailyLimitChange: (Int) -> Unit,
    listenedMinutes: Int,
    nightModeEnabled: Boolean,
    onNightModeEnabledChange: (Boolean) -> Unit,
    nightModeStart: String,
    onNightModeStartChange: (String) -> Unit,
    nightModeEnd: String,
    onNightModeEndChange: (String) -> Unit,
    showTimeDisplay: Boolean,
    onShowTimeDisplayChange: (Boolean) -> Unit,
    maxVolumePercent: Int,
    onMaxVolumePercentChange: (Int) -> Unit,
    onManageStories: () -> Unit,
    onChangeCode: (String) -> Unit,
    onQuitApp: () -> Unit,
    onClose: () -> Unit,
    folderUri: String?,
    contentUrl: String,
    onContentUrlChange: (String) -> Unit,
    onCheckUpdates: () -> Unit,
    podcastsEnabled: Boolean,
    onPodcastsEnabledChange: (Boolean) -> Unit,
    hiddenPodcasts: Set<String>,
    onPodcastShownChange: (String, Boolean) -> Unit,
) {
    var showChangeCodeDialog by remember { mutableStateOf(false) }
    var contentUrlText by remember(contentUrl) { mutableStateOf(contentUrl) }
    val normalizedUrl = normalizeContentUrl(contentUrlText)
    var sleepTimeoutText by remember(sleepTimeoutMinutes) { mutableStateOf(sleepTimeoutMinutes.toString()) }
    var nightModeStartText by remember(nightModeStart) { mutableStateOf(nightModeStart) }
    var nightModeEndText by remember(nightModeEnd) { mutableStateOf(nightModeEnd) }

    var showPodcasts by remember { mutableStateOf(false) }

    // Le menu parent s'affiche en portrait ; le reste de l'appli reprend son orientation à la fermeture
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose { previous?.let { activity.requestedOrientation = it } }
    }

    // Note: AI story filtering is now managed in the Story Manager web tool

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Header with title and close button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Parent Settings", style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close")
            }
        }

        // Content Mode Card - groups mode toggle, folder picker, and mode-specific options
        Card(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Mode toggle at the top
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (mode == ContentMode.WEB) "Web Mode" else "Local Mode",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Switch(
                        checked = mode == ContentMode.WEB,
                        onCheckedChange = { checked -> onModeChange(if (checked) ContentMode.WEB else ContentMode.LOCAL) },
                    )
                }

                // Local folder selection - only in LOCAL mode
                if (mode == ContentMode.LOCAL) {
                    Button(
                        onClick = onPickFolder,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Choose Local Folder")
                    }
                    if (folderUri != null) {
                        Text(
                            // "content://…/tree/primary%3ADocuments%2Faroli" -> "Documents/aroli"
                            text = "📁 ${Uri.decode(folderUri).substringAfterLast(':')}",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }

                // Selective story download/visibility - only in WEB mode
                if (mode == ContentMode.WEB) {
                    OutlinedTextField(
                        value = contentUrlText,
                        onValueChange = { contentUrlText = it },
                        label = { Text("Stories address (HTTPS)") },
                        isError = normalizedUrl == null,
                        supportingText = { Text("Folder holding manifest.json, audio/ and images/. Empty = default.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { normalizedUrl?.let { contentUrlText = it; onContentUrlChange(it) } },
                        enabled = normalizedUrl != null && normalizedUrl != contentUrl,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Save Address")
                    }
                    Button(
                        onClick = onManageStories,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Manage Stories")
                    }
                    Text(
                        "Use Story Manager to mark stories as AI-generated or filter by age/language",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        // Podcasts - streamed from fixed feeds, off by default
        Card(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Children's podcasts", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = podcastsEnabled, onCheckedChange = onPodcastsEnabledChange)
            }
            if (podcastsEnabled) {
                TextButton(onClick = { showPodcasts = !showPodcasts }, modifier = Modifier.padding(horizontal = 4.dp)) {
                    val shownCount = PODCAST_SOURCES.count { it.id !in hiddenPodcasts }
                    Text("Shows: $shownCount/${PODCAST_SOURCES.size} ${if (showPodcasts) "▲" else "▼"}")
                }
            }
            if (podcastsEnabled && showPodcasts) {
                PODCAST_SOURCES.forEach { source ->
                    val shown = source.id !in hiddenPodcasts
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = shown, role = Role.Checkbox) { onPodcastShownChange(source.id, it) }
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(source.name, style = MaterialTheme.typography.bodyMedium)
                        Checkbox(checked = shown, onCheckedChange = null)
                    }
                }
            }
        }

        // Sleep Timeout Configuration
        OutlinedTextField(
            value = sleepTimeoutText,
            onValueChange = { text ->
                sleepTimeoutText = text.filter(Char::isDigit).take(3)
                onSleepTimeoutChange(sleepTimeoutText.toIntOrNull() ?: 10)
            },
            label = { Text("Auto-sleep after (minutes)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        // Maximum Volume Limit - caps playback loudness regardless of the device's hardware volume buttons
        Card(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "Maximum Volume: $maxVolumePercent%",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Slider(
                    value = maxVolumePercent.toFloat(),
                    onValueChange = { onMaxVolumePercentChange(it.toInt()) },
                    valueRange = 10f..100f,
                    steps = 17,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // Display options
        Card(modifier = Modifier.fillMaxWidth()) {
            listOf(
                Triple("Show battery percentage", showBatteryPercentage, onShowBatteryPercentageChange),
                Triple("Show current time", showTimeDisplay, onShowTimeDisplayChange),
            ).forEach { (label, checked, onChange) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, style = MaterialTheme.typography.bodyMedium)
                    Checkbox(checked = checked, onCheckedChange = null)
                }
            }
        }

        // Durée d'écoute par jour
        Card(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    "Daily listening time (today: $listenedMinutes min)",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((minutes, label) in listOf(0 to "Unlimited", 30 to "30 min", 45 to "45 min", 60 to "1 h", 120 to "2 h")) {
                        FilterChip(
                            selected = dailyLimitMinutes == minutes,
                            onClick = { onDailyLimitChange(minutes) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        // Night Mode Configuration
        Card(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(value = nightModeEnabled, role = Role.Checkbox, onValueChange = onNightModeEnabledChange)
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Night mode (no stories)", style = MaterialTheme.typography.bodyMedium)
                    Checkbox(checked = nightModeEnabled, onCheckedChange = null)
                }

                if (nightModeEnabled) {
                    // Night mode start time
                    OutlinedTextField(
                        value = nightModeStartText,
                        onValueChange = { newValue ->
                            // Only allow HH:MM format
                            if (newValue.length <= 5 && (newValue.isEmpty() || newValue.matches(Regex("\\d{0,2}:?\\d{0,2}")))) {
                                nightModeStartText = newValue
                                if (newValue.length == 5 && newValue.matches(Regex("\\d{2}:\\d{2}"))) {
                                    onNightModeStartChange(newValue)
                                }
                            }
                        },
                        label = { Text("Start Time (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // Night mode end time
                    OutlinedTextField(
                        value = nightModeEndText,
                        onValueChange = { newValue ->
                            // Only allow HH:MM format
                            if (newValue.length <= 5 && (newValue.isEmpty() || newValue.matches(Regex("\\d{0,2}:?\\d{0,2}")))) {
                                nightModeEndText = newValue
                                if (newValue.length == 5 && newValue.matches(Regex("\\d{2}:\\d{2}"))) {
                                    onNightModeEndChange(newValue)
                                }
                            }
                        },
                        label = { Text("End Time (HH:MM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Action buttons below the mode card
        Button(
            onClick = { showChangeCodeDialog = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Change Parent Code")
        }

        Button(
            onClick = onCheckUpdates,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Check Updates")
        }

        Button(
            onClick = onClearCache,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Clear Cache")
        }

        Button(
            onClick = onQuitApp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Quit Application")
        }

        // Release notes section
        Card(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "Release Notes",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    VersionInfo.RELEASE_NOTES,
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (showChangeCodeDialog) {
        ChangeCodeDialog(
            onConfirm = { newCode ->
                onChangeCode(newCode)
                showChangeCodeDialog = false
            },
            onDismiss = { showChangeCodeDialog = false },
        )
    }
}

@Composable
private fun ChangeCodeDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var newCode by remember { mutableStateOf("") }
    var confirmCode by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Change Parent Code") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newCode,
                    onValueChange = { newCode = it.filter(Char::isDigit).take(6) },
                    label = { Text("New Code (6 digits)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = confirmCode,
                    onValueChange = { confirmCode = it.filter(Char::isDigit).take(6) },
                    label = { Text("Confirm Code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    newCode.length != 6 -> error = "Code must contain 6 digits"
                    newCode != confirmCode -> error = "Codes do not match"
                    else -> onConfirm(newCode)
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
