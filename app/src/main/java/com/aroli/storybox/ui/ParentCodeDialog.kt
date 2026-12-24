package com.aroli.storybox.ui

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aroli.storybox.data.CodeAttempts
import com.aroli.storybox.data.CodeResult
import kotlinx.coroutines.delay

/** Numeric-code gate shown before entering Parent Settings (replaces the old hidden-tap-gesture entry). */
@Composable
fun ParentCodeDialog(
    expectedCode: String,
    appVersion: String,
    attempts: CodeAttempts,
    onAttempts: (CodeAttempts) -> Unit,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit,
) {
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    // Affichage seul : la décision relit l'horloge au clic, dans `check`.
    var remaining by remember(attempts) { mutableStateOf(attempts.remainingMs(SystemClock.elapsedRealtime())) }
    LaunchedEffect(attempts) {
        while (remaining > 0) {
            delay(remaining % 1000 + 1)
            remaining = attempts.remainingMs(SystemClock.elapsedRealtime())
        }
    }
    val locked = remaining > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Code parental")
                Text(
                    text = "v$appVersion",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it.filter(Char::isDigit).take(expectedCode.length)
                        error = false
                    },
                    label = { Text(if (error) "Code incorrect" else "Saisir le code") },
                    isError = error,
                    enabled = !locked,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                )
                if (locked) {
                    val seconds = (remaining + 999) / 1000
                    Text(
                        text = "Trop d'essais, réessayer dans %d:%02d".format(seconds / 60, seconds % 60),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !locked, onClick = {
                val now = SystemClock.elapsedRealtime()
                when (attempts.check(input, expectedCode, now)) {
                    CodeResult.Accepted -> {
                        onAttempts(CodeAttempts())
                        onSuccess()
                    }
                    CodeResult.Rejected -> {
                        onAttempts(attempts.afterFailure(now))
                        input = ""
                        error = true
                    }
                    // Bouton désactivé, mais un clic arrivé entre deux ticks ne touche pas à l'état.
                    CodeResult.Locked -> Unit
                }
            }) {
                Text("Valider")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
