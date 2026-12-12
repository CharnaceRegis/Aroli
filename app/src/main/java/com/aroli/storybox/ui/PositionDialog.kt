package com.aroli.storybox.ui

import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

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
    KioskDialog(
        title = title,
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = { onChoose(0) }) { Text("Recommencer à zéro") }
            TextButton(onClick = onDismiss) { Text("Annuler") }
            // Rien déplacé : valider ne doit pas retirer la coche « lu ».
            Button(onClick = { if (seconds == start) onDismiss() else onChoose(seconds) }) { Text("Valider") }
        },
    ) {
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
    }
}

/** Appui long sur un livre ou un podcast : une confirmation, un enfant peut appuyer longtemps sans le vouloir. */
@Composable
internal fun ResetDialog(title: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    KioskDialog(
        title = title,
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
            Button(onClick = onConfirm) { Text("Tout remettre à zéro") }
        },
    ) {
        Text("Remettre à zéro le temps de toutes les pistes ?")
    }
}

/** Confirme « Retirer » ; [staysOnline] : le livre pourra être repris. */
@Composable
internal fun RemoveDialog(title: String, staysOnline: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    KioskDialog(
        title = title,
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
            Button(onClick = onConfirm) { Text("Retirer") }
        },
    ) {
        Text("Retirer ce livre de la boîte ?" + if (staysOnline) " Il reste dans la bibliothèque." else "")
    }
}

/** Libérer les épisodes téléchargés d'une émission : elle reste à sa place, ils se retéléchargent. */
@Composable
internal fun FreeSpaceDialog(title: String, size: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    KioskDialog(
        title = title,
        onDismiss = onDismiss,
        actions = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
            Button(onClick = onConfirm) { Text("Libérer") }
        },
    ) {
        Text("Effacer les épisodes téléchargés ($size) ? Ils se retéléchargent depuis l'accueil.")
    }
}

/**
 * Boîte qui ne prend pas le focus : la barre de navigation reste commandée par l'activité, qui la masque.
 * Un AlertDialog ouvre une fenêtre focalisée, où le ◁ réapparaît.
 */
@Composable
private fun KioskDialog(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Sans focus, la touche retour arrive à l'activité.
    BackHandler(onBack = onDismiss)
    Popup(popupPositionProvider = ScreenOrigin, properties = PopupProperties(focusable = false)) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // Voile à côté de la boîte, pas autour : un toucher dans la boîte ne la ferme pas.
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable(interactionSource = null, indication = null, onClick = onDismiss),
            )
            Surface(
                modifier = Modifier.width(440.dp),
                shape = AlertDialogDefaults.shape,
                color = AlertDialogDefaults.containerColor,
                tonalElevation = AlertDialogDefaults.TonalElevation,
            ) {
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 1)
                    content()
                    Row(modifier = Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
        }
    }
}

private val ScreenOrigin = object : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset.Zero
}
