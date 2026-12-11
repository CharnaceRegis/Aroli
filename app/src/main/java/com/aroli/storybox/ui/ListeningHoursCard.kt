package com.aroli.storybox.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aroli.storybox.data.ListeningHours
import com.aroli.storybox.data.Slot
import com.aroli.storybox.data.isValidDay

private val DAY_NAMES = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche")

private fun clockText(minutes: Int) = "%02d:%02d".format(minutes / 60 % 24, minutes % 60)

/** Plages autorisées, jour par jour : toucher un jour pour le modifier. */
@Composable
fun ListeningHoursCard(hours: ListeningHours, onChange: (ListeningHours) -> Unit) {
    var editedDay by remember { mutableStateOf<Int?>(null) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = hours.enabled, role = Role.Switch) { onChange(hours.copy(enabled = it)) }
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Plages d'écoute", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = hours.enabled, onCheckedChange = null)
        }
        if (hours.enabled) {
            hours.days.forEachIndexed { day, slots ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { editedDay = day }
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(DAY_NAMES[day], style = MaterialTheme.typography.bodyMedium)
                    Text(
                        if (slots.isEmpty()) "Pas d'écoute ✎"
                        else slots.joinToString("  ") { "${clockText(it.start)}–${clockText(it.end)}" } + " ✎",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }

    editedDay?.let { day ->
        DayDialog(
            day = day,
            initial = hours.days[day],
            onSave = { onChange(hours.withDay(day, it)); editedDay = null },
            onCopyToAll = { onChange(hours.copiedToAllDays(it)); editedDay = null },
            onDismiss = { editedDay = null },
        )
    }
}

@Composable
private fun DayDialog(
    day: Int,
    initial: List<Slot>,
    onSave: (List<Slot>) -> Unit,
    onCopyToAll: (List<Slot>) -> Unit,
    onDismiss: () -> Unit,
) {
    var slots by remember { mutableStateOf(initial) }
    val valid = isValidDay(slots)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(DAY_NAMES[day]) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.forEachIndexed { index, slot ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TimeButton(slot.start) { time ->
                            slots = slots.mapIndexed { i, s -> if (i == index) s.copy(start = time) else s }
                        }
                        Text("à")
                        TimeButton(slot.end) { time ->
                            // 00:00 en fin de plage veut dire minuit
                            val end = if (time == 0) 24 * 60 else time
                            slots = slots.mapIndexed { i, s -> if (i == index) s.copy(end = end) else s }
                        }
                    }
                }
                if (slots.isEmpty()) {
                    Text("Pas d'écoute : Aroli reste fermé ce jour-là.", style = MaterialTheme.typography.bodyMedium)
                }
                // Côte à côte : en paysage, la boîte de dialogue manque de hauteur.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (slots.isNotEmpty()) {
                        TextButton(onClick = { slots = slots.dropLast(1) }) {
                            Text(if (slots.size == 2) "Retirer la deuxième plage" else "Retirer la plage")
                        }
                    }
                    if (slots.size < 2) {
                        TextButton(onClick = {
                            slots = slots + (if (slots.isEmpty()) Slot(7 * 60, 20 * 60) else Slot(17 * 60, 20 * 60))
                        }) { Text(if (slots.isEmpty()) "+ Plage" else "+ Deuxième plage") }
                    }
                }
                if (!valid) {
                    Text(
                        "Chaque plage doit finir après son début, et la deuxième commencer après la fin de la première.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                TextButton(onClick = { onCopyToAll(slots) }, enabled = valid) { Text("Copier sur tous les jours") }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(slots) }, enabled = valid) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

/** Heure affichée, modifiable avec l'horloge Android. */
@Composable
private fun TimeButton(minutes: Int, onPick: (Int) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        TimePickerDialog(context, { _, h, m -> onPick(h * 60 + m) }, minutes / 60 % 24, minutes % 60, true).show()
    }) { Text(clockText(minutes)) }
}
