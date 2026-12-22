package com.aroli.storybox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aroli.storybox.R
import com.aroli.storybox.data.AdventureOption
import com.aroli.storybox.data.NextStep
import com.aroli.storybox.player.AdventureState

/** Une aventure ouverte : le chapitre à écouter, puis le choix ou la fin. */
@Composable
fun AdventureScreen(
    state: AdventureState,
    isPlaying: Boolean,
    isBuffering: Boolean,
    onToggle: () -> Unit,
    onChoose: (AdventureOption) -> Unit,
    onRestart: () -> Unit,
    onClose: () -> Unit,
    onOpenParentMenu: () -> Unit,
) {
    BackHandler(onBack = onClose)
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 80.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Heading(state.title)
            val message = state.error ?: "Cette histoire ne peut pas être lue".takeIf { state.progress == null }
            val step = state.step
            when {
                message != null -> {
                    Label(message)
                    if (state.progress != null && !state.progress.done) Choice("Réessayer", onToggle)
                }
                step is NextStep.Ask -> {
                    Label(step.choice.prompt)
                    step.choice.options.forEach { option -> Choice(option.label) { onChoose(option) } }
                }
                step is NextStep.End -> {
                    Label("Fin : ${step.title}")
                    Choice("Recommencer", onRestart)
                }
                else -> Box(
                    modifier = Modifier.size(240.dp).clickable(onClickLabel = if (isPlaying) "Pause" else "Lire", onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    state.book.coverUri?.let {
                        AsyncImage(model = it, contentDescription = null, modifier = Modifier.fillMaxSize())
                    }
                    PlaybackBadge(isPlaying = isPlaying, isBuffering = isBuffering)
                }
            }
        }
        TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopStart).padding(16.dp)) {
            Text("Retour", color = Ivory, style = MaterialTheme.typography.titleLarge)
        }
        Image(
            painter = painterResource(id = R.drawable.aroli_reglages),
            contentDescription = "Menu parent",
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(48.dp).clip(CircleShape).clickable(onClick = onOpenParentMenu),
        )
    }
}

@Composable
private fun Heading(text: String) {
    Text(text, color = Ivory, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
}

@Composable
private fun Label(text: String) {
    Text(text, color = Color.LightGray, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
}

@Composable
private fun Choice(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Ivory, contentColor = Color.Black),
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}
