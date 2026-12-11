package com.aroli.storybox.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aroli.storybox.data.warningStep
import kotlinx.coroutines.delay

/** Annonce du temps restant, comme sur la Switch : 10 s à chaque palier, puis les 5 min pour finir. */
@Composable
fun TimeWarningBanner(remainingMinutes: Long?, blocked: Boolean, isPlaying: Boolean, modifier: Modifier = Modifier) {
    val finishing = blocked && isPlaying
    val step = if (blocked) null else remainingMinutes?.let(::warningStep)
    var message by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(step, finishing) {
        message = when {
            finishing -> "C'est l'heure : encore 5 min au plus pour finir"
            step != null -> "Il te reste $remainingMinutes min"
            else -> null
        }
        delay(10_000)
        message = null
    }

    message?.let {
        Surface(
            modifier = modifier.padding(top = 16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.inverseSurface,
        ) {
            Text(it, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
        }
    }
}
