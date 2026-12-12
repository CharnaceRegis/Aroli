package com.aroli.storybox.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import com.aroli.storybox.data.ContentFilter
import com.aroli.storybox.data.EmptyHome
import com.aroli.storybox.data.canFilter
import com.aroli.storybox.data.visibleStories
import com.aroli.storybox.data.StoryItem
import com.aroli.storybox.R

/**
 * Écran de l'enfant : une bande à faire glisser, à tous les niveaux. Les dossiers sont en orange.
 * Le menu parent, protégé par code, est la petite icône en haut à droite.
 */
@Composable
fun StoryBoxScreen(
    stories: List<StoryItem>,
    currentIndex: Int,
    readIds: Set<String>,
    unavailableMessage: String? = null,
    emptyHome: EmptyHome? = null,
    onPickFolder: () -> Unit = {},
    isPlaying: Boolean = false,
    isBuffering: Boolean = false,
    downloadingId: String? = null,
    downloadPercent: Int = 0,
    onDownload: (Int) -> Unit = {},
    onSelectEpisode: (Int) -> Unit = {},
    positionMs: (String) -> Long? = { null },
    savedPositions: Map<String, Long> = emptyMap(),
    onSeek: (String, Long) -> Unit = { _, _ -> },
    onResetProgress: (StoryItem) -> Unit = {},
    onBrowse: () -> Unit = {},
    revealed: Boolean = true,
    onOpenParentMenu: () -> Unit,
    onOpenFolder: (StoryItem) -> Unit = {},
    onGoBack: () -> Unit = {},
    canNavigateBack: Boolean = false,
    onSearch: (String) -> Unit = {},
    rootKinds: Set<ContentFilter> = emptySet(),
    showBatteryPercentage: Boolean = true,
    showTimeDisplay: Boolean = true,
    currentTime: String = "",
    filter: ContentFilter? = null,
    onFilterChange: (ContentFilter?) -> Unit = {},
    onOpenLibrary: (() -> Unit)? = null,
    onOpenInfo: () -> Unit = {},
) {
    // À la racine seulement : dans un livre ou une émission, il n'y a rien à départager.
    val activeFilter = filter.takeIf { !canNavigateBack && canFilter(stories) }
    val visible = visibleStories(stories, activeFilter)
    val shown = visible.map { it.value }
    Box(modifier = Modifier.fillMaxSize()) {
        // Chaque niveau a sa propre position de défilement.
        // Clé sur la liste non filtrée : un filtre ne doit pas recréer la bande, sinon rien ne s'anime.
        key(stories.firstOrNull()?.id) {
            StoryStrip(
                stories = shown,
                filter = activeFilter,
                currentIndex = visible.indexOfFirst { it.index == currentIndex },
                readIds = readIds,
                revealed = revealed,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                downloadingId = downloadingId,
                downloadPercent = downloadPercent,
                message = unavailableMessage,
                emptyHome = emptyHome,
                onPickFolder = onPickFolder,
                onSelect = { onSelectEpisode(visible[it].index) },
                positionMs = positionMs,
                savedPositions = savedPositions,
                onSeek = onSeek,
                onResetProgress = onResetProgress,
                onDownload = { onDownload(visible[it].index) },
                onOpenFolder = onOpenFolder,
                onBrowse = onBrowse,
                canNavigateBack = canNavigateBack,
                onGoBack = onGoBack,
                onSearch = onSearch,
                onOpenLibrary = onOpenLibrary,
            )
        }

        // Battery indicator in top-left
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp)
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BatteryIndicator(showPercentage = showBatteryPercentage)
            // Une icône par sorte détectée. Dans un livre ou une émission : grisée, le choix reste cerclé.
            // Un choix mémorisé dont la sorte a disparu reste enregistré, sans éteindre l'autre icône.
            val choice = filter?.takeIf { it in rootKinds }
            for ((value, icon, label) in listOf(
                Triple(ContentFilter.BOOKS, R.drawable.aroli_livres, "Livres"),
                Triple(ContentFilter.PODCASTS, R.drawable.aroli_podcasts, "Podcasts"),
            )) {
                if (value !in rootKinds) continue
                // Retoucher le bouton choisi ramène tout.
                FilterButton(
                    icon, label,
                    selected = choice == value,
                    dimmed = choice != null && choice != value,
                    enabled = !canNavigateBack,
                ) {
                    onFilterChange(value.takeIf { choice != value })
                }
            }
        }

        // Heure et menu parent en haut à droite
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .height(48.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showTimeDisplay && currentTime.isNotEmpty()) {
                Text(
                    text = currentTime,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.Gray,
                )
            }
            Image(
                painter = painterResource(id = R.drawable.aroli_info),
                contentDescription = "Revoir la présentation",
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenInfo)
                    // Le dessin remplit plus son image que l'engrenage : retrait après le clic, la cible reste à 48 dp
                    .padding(6.dp),
            )
            Image(
                painter = painterResource(id = R.drawable.aroli_reglages),
                contentDescription = "Menu parent",
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onOpenParentMenu),
            )
        }
    }
}

/** Médaillon rond : le choisi est cerclé de crème, l'autre s'efface. Inactif, il est nettement éteint. */
@Composable
internal fun FilterButton(icon: Int, label: String, selected: Boolean, dimmed: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Image(
        painter = painterResource(icon),
        contentDescription = label,
        modifier = Modifier
            .size(48.dp)
            // Sur l'ensemble, pour éteindre aussi le cercle.
            .alpha(if (!enabled) 0.35f else if (dimmed) 0.7f else 1f)
            .clip(CircleShape)
            .border(2.dp, if (selected) Color(0xFFEBDDBF) else Color.Transparent, CircleShape)
            .selectable(selected = selected, enabled = enabled, role = Role.Button, onClick = onClick),
    )
}

/** Télécharger, progression en cours, ou coche « sur le téléphone ». */
@Composable
internal fun DownloadButton(done: Boolean, percent: Int?, busy: Boolean, onDownload: () -> Unit) {
    val modifier = Modifier.size(48.dp)
    when {
        done -> Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "Téléchargé",
            tint = Color(0xFF4CAF50),
            modifier = modifier,
        )
        percent != null -> Box(modifier, contentAlignment = Alignment.Center) {
            // La marge de la coche (4 dp) : sans elle le cercle mord sur le bord de la carte.
            CircularProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxSize().padding(4.dp))
            Text(text = "$percent", style = MaterialTheme.typography.labelSmall)
        }
        // Reste cliquable pendant un autre téléchargement, pour que le toucher ne lance pas la lecture.
        else -> Icon(
            painter = painterResource(R.drawable.ic_download),
            contentDescription = "Télécharger",
            // Ivoire, comme la flèche retour.
            tint = Ivory.copy(alpha = if (busy) 0.35f else 1f),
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
                contentDescription = "Lire",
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
