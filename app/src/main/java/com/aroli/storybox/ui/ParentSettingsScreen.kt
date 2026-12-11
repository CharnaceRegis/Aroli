package com.aroli.storybox.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.net.Uri
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import com.aroli.storybox.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.HorizontalDivider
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
    listenedSeconds: Int,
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

    LaunchedEffect(mode) { if (mode == ContentMode.WEB) onModeChange(ContentMode.LOCAL) }

    ParentSettingsTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // En-tête : bouclier, titre et bouton fermer rond
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        painter = painterResource(R.drawable.ic_set_shield),
                        contentDescription = null,
                        tint = ParentMuted,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Réglages parents", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(44.dp)
                        .background(ParentCard, CircleShape)
                        .border(1.dp, ParentBorder, CircleShape),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Fermer")
                }
            }

            // Dossier des histoires : seul mode proposé (le mode web n'est plus accessible d'ici)
            SettingsCard {
                SettingTitle(R.drawable.ic_set_storage, "Dossier des histoires")
                TileButton("Choisir le dossier", onPickFolder)
                if (folderUri != null) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_set_folder),
                            contentDescription = null,
                            tint = ParentMuted,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            // "content://…/tree/primary%3ADocuments%2Faroli" -> "Documents/aroli"
                            text = Uri.decode(folderUri).substringAfterLast(':'),
                            style = MaterialTheme.typography.bodyMedium,
                            color = ParentMuted,
                        )
                    }
                }
            }

            LibraryCard(libraryEmail, libraryConfigured, onTestLibrary)

            // Podcasts : flux fixes, désactivés par défaut
            SettingsCard {
                SettingRow(R.drawable.ic_set_headphones, "Podcasts pour enfants") {
                    Switch(checked = podcastsEnabled, onCheckedChange = onPodcastsEnabledChange, colors = parentSwitchColors())
                }
                if (podcastsEnabled) {
                    val shownCount = podcasts.count { it.id !in hiddenPodcasts }
                    DropdownChip("Émissions : $shownCount/${podcasts.size}", showPodcasts) { showPodcasts = !showPodcasts }
                }
                if (podcastsEnabled && showPodcasts) {
                    podcasts.forEach { source ->
                        val shown = source.id !in hiddenPodcasts
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(value = shown, role = Role.Checkbox) { onPodcastShownChange(source.id, it) }
                                .heightIn(min = 48.dp)
                                .padding(start = 38.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(source.name, style = MaterialTheme.typography.bodyLarge)
                            Checkbox(checked = shown, onCheckedChange = null, colors = parentCheckboxColors())
                        }
                    }
                }
            }

            // Mise en veille
            SettingsCard {
                SettingTitle(R.drawable.ic_set_timer, "Mise en veille après (minutes)")
                OutlinedTextField(
                    value = sleepTimeoutText,
                    onValueChange = { text ->
                        sleepTimeoutText = text.filter(Char::isDigit).take(3)
                        // Champ vide : on n'enregistre rien, sinon la valeur par défaut revient pendant la saisie.
                        sleepTimeoutText.toIntOrNull()?.let(onSleepTimeoutChange)
                    },
                    suffix = { Text("min", color = ParentMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Volume maximum : plafonne le son quel que soit le volume matériel du téléphone
            SettingsCard {
                SettingTitle(R.drawable.ic_set_volume, "Volume maximum :", pill = "$maxVolumePercent %")
                ParentSlider(
                    value = maxVolumePercent.toFloat(),
                    onValueChange = { onMaxVolumePercentChange(it.toInt()) },
                    valueRange = 10f..100f,
                    steps = 17,
                )
            }

            // Options d'affichage
            SettingsCard(spacing = 4.dp) {
                listOf(
                    Triple(R.drawable.ic_set_battery to "Afficher le niveau de batterie", showBatteryPercentage, onShowBatteryPercentageChange),
                    Triple(R.drawable.ic_set_clock to "Afficher l'heure", showTimeDisplay, onShowTimeDisplayChange),
                    Triple(R.drawable.ic_set_info to "Montrer la présentation au prochain lancement", showPresentation, onShowPresentationChange),
                ).forEach { (iconAndLabel, checked, onChange) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
                            .heightIn(min = 48.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SettingTitle(iconAndLabel.first, iconAndLabel.second, Modifier.weight(1f))
                        Checkbox(checked = checked, onCheckedChange = null, colors = parentCheckboxColors())
                    }
                }
            }

            // Durée d'écoute par jour
            SettingsCard {
                SettingTitle(R.drawable.ic_set_hourglass, "Durée d'écoute par jour", detail = "aujourd'hui : ${mmss(listenedSeconds)}" + if (dailyLimitMinutes > 0) "/${mmss(dailyLimitMinutes * 60)}" else "")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    for ((minutes, label) in listOf(0 to "Sans limite", 30 to "30 min", 45 to "45 min", 60 to "1 h", 120 to "2 h")) {
                        GradientChip(label, selected = dailyLimitMinutes == minutes) { onDailyLimitChange(minutes) }
                    }
                }
            }

            if (listeningHours != null) {
                ListeningHoursCard(listeningHours, onListeningHoursChange)
            }

            // Actions : code, Wi-Fi, cache, sortie
            SettingsCard(contentPadding = PaddingValues(vertical = 4.dp), spacing = 0.dp) {
                ActionRow(R.drawable.ic_set_key, "Changer le code parental", { showChangeCodeDialog = true })
                HorizontalDivider(color = ParentBorder)
                ActionRow(R.drawable.ic_set_wifi, "Wi-Fi", { showWifi = true })
                HorizontalDivider(color = ParentBorder)
                ActionRow(R.drawable.ic_set_delete, "Vider le cache", onClearCache)
                HorizontalDivider(color = ParentBorder)
                ActionRow(R.drawable.ic_set_exit, "Quitter l'application", onQuitApp)
                // Visible seulement quand Aroli est Device Owner
                if (onRemoveKiosk != null) {
                    HorizontalDivider(color = ParentBorder)
                    ActionRow(R.drawable.ic_set_exit, "Retirer le mode kiosque", { confirmRemoveKiosk = true }, ParentDanger)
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

    SettingsCard {
        SettingTitle(R.drawable.ic_set_library, "Bibliothèque en ligne")
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .background(if (configured) Color(0xFF4CAF50) else ParentMuted.copy(alpha = 0.5f), CircleShape),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (configured) "Connexion enregistrée" else "Aucune connexion",
                style = MaterialTheme.typography.bodyMedium,
                color = ParentMuted,
            )
        }
        OutlinedTextField(
            value = emailText,
            onValueChange = { emailText = it },
            label = { Text("E-mail du compte Koofr") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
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
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        TileButton(
            text = if (testing) "Test en cours…" else "Tester la connexion",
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
        )
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}

/** « 02:05 », ou « 60:00 » : les minutes ne passent pas à l'heure, comme la limite choisie. */
private fun mmss(seconds: Int) = "%02d:%02d".format(seconds / 60, seconds % 60)
