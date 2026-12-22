package com.aroli.storybox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
        // Comme la bibliothèque : le contenu défile au-dessus, la flèche garde sa bande en bas.
        Column(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, top = 64.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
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
            Image(
                painter = painterResource(R.drawable.aroli_retour_arrow),
                contentDescription = "Retour",
                modifier = Modifier.fillMaxWidth().height(72.dp).clickable(onClick = onClose),
            )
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
    Text(text, color = Ivory, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
}

@Composable
private fun Label(text: String) {
    Text(text, color = Color.LightGray, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
}

@Composable
private fun Choice(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Ivory, contentColor = Color.Black),
        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = 48.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}
