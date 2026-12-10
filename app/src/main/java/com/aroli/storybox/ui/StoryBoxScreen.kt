package com.aroli.storybox.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import coil.compose.AsyncImage
import com.aroli.storybox.data.StoryItem
import com.aroli.storybox.R

/**
 * Kid-facing 3-zone layout: left/right thirds are big prev/next tap targets, middle third shows
 * cover art (or filename fallback) and toggles play/pause on tap. The PIN-gated parent menu is a
 * small always-visible icon in the top-right corner.
 * Folder support: folders display with different color (orange), tap to enter. A back button appears at the bottom when inside a folder.
 */
@Composable
fun StoryBoxScreen(
    stories: List<StoryItem>,
    currentIndex: Int,
    unavailableMessage: String? = null,
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    downloadingId: String? = null,
    downloadPercent: Int = 0,
    onDownload: (Int) -> Unit = {},
    onSelectEpisode: (Int) -> Unit = {},
    onBrowse: () -> Unit = {},
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenParentMenu: () -> Unit,
    onOpenFolder: (StoryItem) -> Unit = {},
    onGoBack: () -> Unit = {},
    canNavigateBack: Boolean = false,
    showBatteryPercentage: Boolean = true,
    showTimeDisplay: Boolean = true,
    currentTime: String = "",
) {
    val current = stories.getOrNull(currentIndex)
    // Dans un podcast, les épisodes ont un état de téléchargement : ils se parcourent en bande défilante.
    val showsEpisodes = stories.firstOrNull()?.isDownloaded != null
    val isCurrentAFolder = current?.isFolder ?: false

    Box(modifier = Modifier.fillMaxSize()) {
        if (showsEpisodes) {
            EpisodeStrip(
                episodes = stories,
                currentIndex = currentIndex,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                downloadingId = downloadingId,
                downloadPercent = downloadPercent,
                message = unavailableMessage,
                onSelect = onSelectEpisode,
                onDownload = onDownload,
                onBrowse = onBrowse,
                onGoBack = onGoBack,
            )
        } else Row(modifier = Modifier.fillMaxSize()) {
            NavZone(
                drawableResId = R.drawable.aroli_precedent_80x80,
                contentDescription = "Previous",
                onClick = onPrevious,
                modifier = Modifier.weight(1f),
            )

            // Middle zone: displays content + optional back button
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            ) {
                if (canNavigateBack) {
                    // When inside a folder: split layout with content on top and back button taking bottom space
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Content area (top)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clickable(
                                    enabled = stories.isNotEmpty(),
                                    onClick = {
                                        if (isCurrentAFolder) {
                                            current?.let { onOpenFolder(it) }
                                        } else {
                                            onTogglePlayPause()
                                        }
                                    }
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            StoryContent(current, unavailableMessage, isPlaying, isBuffering)
                        }

                        // Back button area (bottom, full width)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(0.25f)  // Take 25% of remaining height
                                .clickable(onClick = onGoBack),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.aroli_retour_arrow),
                                contentDescription = "Back",
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                } else {
                    // Normal layout: just content, centered
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                enabled = stories.isNotEmpty(),
                                onClick = {
                                    if (isCurrentAFolder) {
                                        current?.let { onOpenFolder(it) }
                                    } else {
                                        onTogglePlayPause()
                                    }
                                }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        StoryContent(current, unavailableMessage, isPlaying, isBuffering)
                    }
                }
            }

            NavZone(
                drawableResId = R.drawable.aroli_suivant_80x80,
                contentDescription = "Next",
                onClick = onNext,
                modifier = Modifier.weight(1f),
            )
        }

        // Battery indicator in top-left
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BatteryIndicator(showPercentage = showBatteryPercentage)
        }

        // Time display in top-center
        if (showTimeDisplay && currentTime.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = currentTime,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 12.sp,
                    color = Color.Gray,
                )
            }
        }

        // Settings icon in top-right
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(id = R.drawable.aroli_reglages_80x80),
                contentDescription = "Parent menu",
                modifier = Modifier
                    .size(40.dp)
                    .clickable(onClick = onOpenParentMenu),
            )
        }
    }
}

/** Pochette, nom et durée de l'élément courant. */
@Composable
private fun ColumnScope.StoryContent(
    current: StoryItem?,
    unavailableMessage: String?,
    isPlaying: Boolean,
    isBuffering: Boolean,
) {
    val titleColor = if (current?.isFolder == true) Color(0xFFFFA500) else Color.Unspecified  // Orange for folders
    if (current?.imageUri != null) {
        // Les textes sont mesurés d'abord, la pochette prend la place qui reste, sous l'heure.
        // Le carré est réservé avant le chargement de l'image, pour que les textes ne sautent pas.
        Box(modifier = Modifier.padding(top = 40.dp).weight(1f, fill = false).padding(horizontal = 24.dp).aspectRatio(1f)) {
            AsyncImage(
                model = current.imageUri,
                contentDescription = current.title,
                modifier = Modifier.fillMaxSize(),
            )
            if (!current.isFolder) {
                PlaybackBadge(isPlaying, isBuffering, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
            }
        }
        Text(
            text = current.title,
            style = MaterialTheme.typography.titleMedium,
            color = titleColor,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp),
        )
    } else {
        Text(
            text = current?.title ?: "No stories",
            style = MaterialTheme.typography.headlineMedium,
            color = titleColor,
            textAlign = TextAlign.Center,
        )
        if (current != null && !current.isFolder) {
            PlaybackBadge(isPlaying, isBuffering, Modifier.padding(top = 8.dp))
        }
    }
    current?.durationSeconds?.let {
        Text(
            text = DateUtils.formatElapsedTime(it),
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray,
        )
    }
    if (unavailableMessage != null) {
        Text(
            text = unavailableMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Red,
        )
    }
}

/** Télécharger, progression en cours, ou coche « sur le téléphone ». */
@Composable
internal fun DownloadButton(done: Boolean, percent: Int?, busy: Boolean, onDownload: () -> Unit) {
    val modifier = Modifier.size(48.dp)
    when {
        done -> Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Downloaded",
            tint = Color(0xFF4CAF50),
            modifier = modifier,
        )
        percent != null -> Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxSize())
            Text(text = "$percent", style = MaterialTheme.typography.labelSmall)
        }
        // Reste cliquable pendant un autre téléchargement, pour que le toucher ne lance pas la lecture.
        else -> Icon(
            painter = painterResource(R.drawable.ic_download),
            contentDescription = "Download",
            tint = MaterialTheme.colorScheme.primary.copy(alpha = if (busy) 0.35f else 1f),
            modifier = modifier.clickable(onClick = onDownload),
        )
    }
}

/** Pastille d'état : lecture possible, chargement ou son en cours. Elle ne se touche pas à part. */
@Composable
internal fun PlaybackBadge(isPlaying: Boolean, isBuffering: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(64.dp)
            .background(Color.Black.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isBuffering -> CircularProgressIndicator(color = Color.White, modifier = Modifier.size(36.dp))
            isPlaying -> PlayingBars()
            else -> Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(48.dp),
            )
        }
    }
}

/** Barres animées, à des rythmes différents pour évoquer le son. */
@Composable
private fun PlayingBars() {
    val transition = rememberInfiniteTransition(label = "playing")
    Row(
        modifier = Modifier.height(32.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        for (duration in listOf(420, 300, 520, 360)) {
            val level by transition.animateFloat(
                initialValue = 0.2f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(duration), RepeatMode.Reverse),
                label = "bar",
            )
            Box(Modifier.width(6.dp).fillMaxHeight(level).background(Color.White))
        }
    }
}

@Composable
private fun NavZone(
    drawableResId: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(id = drawableResId),
            contentDescription = contentDescription,
            modifier = Modifier.size(96.dp),
        )
    }
}
