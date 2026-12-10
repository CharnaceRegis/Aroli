package com.aroli.storybox.ui

import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aroli.storybox.R
import com.aroli.storybox.data.StoryItem

/** Épisodes d'un podcast : on fait glisser avec le doigt, on touche une carte pour écouter. */
@Composable
internal fun EpisodeStrip(
    episodes: List<StoryItem>,
    currentIndex: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    downloadingId: String?,
    downloadPercent: Int,
    message: String?,
    onSelect: (Int) -> Unit,
    onDownload: (Int) -> Unit,
    onBrowse: () -> Unit,
    onGoBack: () -> Unit,
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex.coerceAtLeast(0))
    LaunchedEffect(listState.isScrollInProgress) { onBrowse() }

    Column(modifier = Modifier.fillMaxSize().padding(top = 64.dp)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(episodes, key = { _, episode -> episode.id }) { index, episode ->
                    val current = index == currentIndex
                    Card(
                        border = if (current) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.width(220.dp).fillMaxHeight().clickable { onSelect(index) },
                    ) {
                        // La pochette prend la hauteur que laissent le titre et la durée.
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            AsyncImage(
                                model = episode.imageUri,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                            )
                            if (current) {
                                PlaybackBadge(isPlaying, isBuffering, Modifier.align(Alignment.Center))
                            }
                        }
                        // Hauteur fixée à deux lignes : les cartes restent alignées.
                        Text(
                            text = episode.title,
                            style = MaterialTheme.typography.titleSmall,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = episode.durationSeconds?.let { DateUtils.formatElapsedTime(it) }.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.Gray,
                            )
                            DownloadButton(
                                done = episode.isDownloaded == true,
                                percent = downloadPercent.takeIf { downloadingId == episode.id },
                                busy = downloadingId != null,
                                onDownload = { onDownload(index) },
                            )
                        }
                    }
                }
            }
        }
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.Red,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
        }
        Image(
            painter = painterResource(id = R.drawable.aroli_retour_arrow),
            contentDescription = "Back",
            modifier = Modifier.fillMaxWidth().height(72.dp).clickable(onClick = onGoBack),
        )
    }
}
