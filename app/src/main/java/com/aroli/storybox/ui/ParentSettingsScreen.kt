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
import com.aroli.storybox.data.PodcastSource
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aroli.storybox.data.ContentMode
import com.aroli.storybox.data.LibraryCheck
import com.aroli.storybox.data.ListeningHours
import com.aroli.storybox.data.normalizeContentUrl
import kotlinx.coroutines.launch

/** Écran « Réglages parents », protégé par le code. */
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
    listeningHours: ListeningHours?,
    onListeningHoursChange: (ListeningHours) -> Unit,
    showTimeDisplay: Boolean,
    onShowTimeDisplayChange: (Boolean) -> Unit,
    showPresentation: Boolean,
    onShowPresentationChange: (Boolean) -> Unit,
    maxVolumePercent: Int,
    onMaxVolumePercentChange: (Int) -> Unit,
    onManageStories: () -> Unit,
    onChangeCode: (String) -> Unit,
    onQuitApp: () -> Unit,
    onRemoveKiosk: (() -> Unit)?,
    onClose: () -> Unit,
    folderUri: String?,
    contentUrl: String,
    onContentUrlChange: (String) -> Unit,
    podcastsEnabled: Boolean,
    onPodcastsEnabledChange: (Boolean) -> Unit,
    hiddenPodcasts: Set<String>,
    podcasts: List<PodcastSource>,
    onPodcastShownChange: (String, Boolean) -> Unit,
    libraryEmail: String,
    libraryConfigured: Boolean,
    onTestLibrary: suspend (email: String, password: String) -> LibraryCheck,
) {
    var showChangeCodeDialog by remember { mutableStateOf(false) }
    var contentUrlText by remember(contentUrl) { mutableStateOf(contentUrl) }
    val normalizedUrl = normalizeContentUrl(contentUrlText)
    var sleepTimeoutText by remember(sleepTimeoutMinutes) { mutableStateOf(sleepTimeoutMinutes.toString()) }

    var showWifi by remember { mutableStateOf(false) }
    var showPodcasts by remember { mutableStateOf(false) }
    var confirmRemoveKiosk by remember { mutableStateOf(false) }

    // Le menu parent s'affiche en portrait ; le reste de l'appli reprend son orientation à la fermeture
    val activity = LocalContext.current as? Activity
    DisposableEffect(activity) {
        val previous = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        onDispose { previous?.let { activity.requestedOrientation = it } }
    }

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
            Text("Réglages parents", style = MaterialTheme.typography.headlineSmall)
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Fermer")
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
                        if (mode == ContentMode.WEB) "Mode web" else "Mode local",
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
                        Text("Choisir le dossier")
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
                        label = { Text("Adresse des histoires (HTTPS)") },
                        isError = normalizedUrl == null,
                        supportingText = { Text("Dossier contenant manifest.json, audio/ et images/. Vide = par défaut.") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = { normalizedUrl?.let { contentUrlText = it; onContentUrlChange(it) } },
                        enabled = normalizedUrl != null && normalizedUrl != contentUrl,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Enregistrer l'adresse")
                    }
                    Button(
                        onClick = onManageStories,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Gérer les histoires")
                    }
                    Text(
                        "Choisir les histoires à afficher, avec des filtres par âge, langue et IA",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        LibraryCard(libraryEmail, libraryConfigured, onTestLibrary)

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
                Text("Podcasts pour enfants", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = podcastsEnabled, onCheckedChange = onPodcastsEnabledChange)
            }
            if (podcastsEnabled) {
                TextButton(onClick = { showPodcasts = !showPodcasts }, modifier = Modifier.padding(horizontal = 4.dp)) {
                    val shownCount = podcasts.count { it.id !in hiddenPodcasts }
                    Text("Émissions : $shownCount/${podcasts.size} ${if (showPodcasts) "▲" else "▼"}")
                }
            }
            if (podcastsEnabled && showPodcasts) {
                podcasts.forEach { source ->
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
                // Champ vide : on n'enregistre rien, sinon la valeur par défaut revient pendant la saisie.
                sleepTimeoutText.toIntOrNull()?.let(onSleepTimeoutChange)
            },
            label = { Text("Mise en veille après (minutes)") },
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
                    "Volume maximum : $maxVolumePercent %",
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
                Triple("Afficher le niveau de batterie", showBatteryPercentage, onShowBatteryPercentageChange),
                Triple("Afficher l'heure", showTimeDisplay, onShowTimeDisplayChange),
                Triple("Montrer la présentation au prochain lancement", showPresentation, onShowPresentationChange),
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
                    "Durée d'écoute par jour (aujourd'hui : $listenedMinutes min)",
                    style = MaterialTheme.typography.bodyMedium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((minutes, label) in listOf(0 to "Sans limite", 30 to "30 min", 45 to "45 min", 60 to "1 h", 120 to "2 h")) {
                        FilterChip(
                            selected = dailyLimitMinutes == minutes,
                            onClick = { onDailyLimitChange(minutes) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }

        if (listeningHours != null) {
            ListeningHoursCard(listeningHours, onListeningHoursChange)
        }

        // Action buttons below the mode card
        Button(
            onClick = { showChangeCodeDialog = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Changer le code parental")
        }

        Button(
            onClick = { showWifi = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Wi-Fi")
        }

        Button(
            onClick = onClearCache,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Vider le cache")
        }

        Button(
            onClick = onQuitApp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text("Quitter l'application")
        }

        // Visible seulement quand Aroli est Device Owner
        if (onRemoveKiosk != null) {
            TextButton(onClick = { confirmRemoveKiosk = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Retirer le mode kiosque", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showWifi) {
        WifiDialog(onDismiss = { showWifi = false })
    }

    if (confirmRemoveKiosk && onRemoveKiosk != null) {
        AlertDialog(
            onDismissRequest = { confirmRemoveKiosk = false },
            title = { Text("Retirer le mode kiosque ?") },
            text = { Text("Le téléphone redevient un téléphone normal. Il faudra un ordinateur pour le verrouiller de nouveau.") },
            confirmButton = { TextButton(onClick = onRemoveKiosk) { Text("Retirer") } },
            dismissButton = { TextButton(onClick = { confirmRemoveKiosk = false }) { Text("Annuler") } },
        )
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
        title = { Text("Changer le code parental") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newCode,
                    onValueChange = { newCode = it.filter(Char::isDigit).take(6) },
                    label = { Text("Nouveau code (6 chiffres)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                OutlinedTextField(
                    value = confirmCode,
                    onValueChange = { confirmCode = it.filter(Char::isDigit).take(6) },
                    label = { Text("Confirmer le code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                if (error != null) Text(error ?: "", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    newCode.length != 6 -> error = "Le code doit contenir 6 chiffres"
                    newCode != confirmCode -> error = "Les codes ne correspondent pas"
                    else -> onConfirm(newCode)
                }
            }) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

/** Compte Koofr de la bibliothèque en ligne. Le mot de passe enregistré n'est jamais réaffiché. */
@Composable
private fun LibraryCard(
    email: String,
    configured: Boolean,
    onTest: suspend (email: String, password: String) -> LibraryCheck,
) {
    var emailText by remember(email) { mutableStateOf(email) }
    // remember et pas rememberSaveable : le mot de passe ne part pas dans l'état sauvegardé.
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var testing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Bibliothèque en ligne", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = emailText,
                onValueChange = { emailText = it },
                label = { Text("E-mail du compte Koofr") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Mot de passe d'application") },
                supportingText = if (configured) {
                    { Text("Enregistré. Laisser vide pour le garder.") }
                } else {
                    null
                },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    scope.launch {
                        testing = true
                        message = null
                        val check = onTest(emailText, password)
                        message = check.message
                        // Après un échec, la saisie reste : pas à retaper si c'était le Wi-Fi.
                        if (check.ok) password = ""
                        testing = false
                    }
                },
                enabled = !testing && emailText.isNotBlank() && (configured || password.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (testing) "Test en cours…" else "Tester la connexion")
            }
            message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}
