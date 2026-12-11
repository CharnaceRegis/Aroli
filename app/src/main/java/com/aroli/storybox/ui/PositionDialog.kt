package com.aroli.storybox.ui

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Menu d'un appui long : choisir d'où reprendre une piste, ou la recommencer. */
@Composable
internal fun PositionDialog(
    title: String,
    durationSeconds: Long,
    startSeconds: Long,
    onChoose: (seconds: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val start = remember { startSeconds.coerceIn(0, durationSeconds) }
    var seconds by remember { mutableStateOf(start) }
    fun move(delta: Long) {
        seconds = (seconds + delta).coerceIn(0, durationSeconds)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        // La largeur par défaut est trop étroite pour les trois actions sur une ligne.
        modifier = Modifier.width(440.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = { Text(title, maxLines = 1) },
        text = {
            HideDialogNavigationBar()
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "${DateUtils.formatElapsedTime(seconds)}/${DateUtils.formatElapsedTime(durationSeconds)}",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Slider(
                    value = seconds.toFloat(),
                    onValueChange = { seconds = it.toLong() },
                    valueRange = 0f..durationSeconds.toFloat(),
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { move(-10) }) { Text("− 10 s") }
                    TextButton(onClick = { move(10) }) { Text("+ 10 s") }
                }
            }
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onChoose(0) }) { Text("Recommencer à zéro") }
                TextButton(onClick = onDismiss) { Text("Annuler") }
                // Rien déplacé : valider ne doit pas retirer la coche « lu ».
                Button(onClick = { if (seconds == start) onDismiss() else onChoose(seconds) }) { Text("Valider") }
            }
        },
    )
}

/** Un dialogue a sa propre fenêtre, qui ne reprend pas la barre de navigation masquée par l'activité. */
@Composable
private fun HideDialogNavigationBar() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.navigationBars())
        }
    }
}

/** Appui long sur un livre ou un podcast : une confirmation, un enfant peut appuyer longtemps sans le vouloir. */
@Composable
internal fun ResetDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 1) },
        text = {
            HideDialogNavigationBar()
            Text("Remettre à zéro le temps de toutes les pistes ?")
        },
        confirmButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Annuler") }
                Button(onClick = onConfirm) { Text("Tout remettre à zéro") }
            }
        },
    )
}
