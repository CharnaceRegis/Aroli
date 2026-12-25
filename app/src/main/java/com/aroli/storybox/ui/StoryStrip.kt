package com.aroli.storybox.ui

import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aroli.storybox.R
import com.aroli.storybox.data.EmptyHome
import com.aroli.storybox.data.ContentFilter
import com.aroli.storybox.data.StoryItem
import com.aroli.storybox.data.listenedSeconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

private val CardWidth = 140.dp
private val SidePadding = 24.dp

// Traînée de poussière d'étoiles de la carte choisie : ce que l'image dépasse de la carte.
// LazyRow coupe au-delà de SidePadding sur les côtés et de 30 dp en haut et en bas.
private val TrailSide = 23.dp
private val TrailTop = 29.dp
private val TrailBottom = 27.dp

// Entrée des vignettes après l'ouverture : l'une après l'autre, avec un léger rebond.
private const val POP_START_MILLIS = 500  // le temps que l'ouverture s'efface
private const val POP_STAGGER_MILLIS = 130
private const val POP_MILLIS = 450
private const val POP_LAST_RANK = 7  // au-delà, hors de l'écran : elles arrivent ensemble
private const val POP_TOTAL_MILLIS = POP_LAST_RANK * POP_STAGGER_MILLIS + POP_MILLIS
private val PopEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

/** Tous les niveaux : on fait glisser avec le doigt, on touche une carte pour ouvrir ou écouter. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StoryStrip(
    stories: List<StoryItem>,
    filter: ContentFilter?,
    currentIndex: Int,
    readIds: Set<String>,
    revealed: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    downloadingId: String?,
    downloadPercent: Int,
    message: String?,
    emptyHome: EmptyHome? = null,
    onPickFolder: () -> Unit = {},
    onSelect: (Int) -> Unit,
    positionMs: (String) -> Long?,
    savedPositions: Map<String, Long>,
    onSeek: (String, Long) -> Unit,
    onResetProgress: (StoryItem) -> Unit,
    onDownload: (Int) -> Unit,
    onOpenFolder: (StoryItem) -> Unit,
    onBrowse: () -> Unit,
    canNavigateBack: Boolean,
    onGoBack: () -> Unit,
    onSearch: (String) -> Unit,
    onOpenLibrary: (() -> Unit)? = null,  // null : pas de bibliothèque en ligne
) {
    // Décalage qui amène la carte choisie au milieu ; en début et fin de liste, la bande bute d'elle-même.
    val centering = with(LocalDensity.current) {
        -((LocalConfiguration.current.screenWidthDp.dp - CardWidth) / 2 - SidePadding).roundToPx()
    }
    val listState = rememberLazyListState(currentIndex.coerceAtLeast(0), centering)
    val liseret = painterResource(id = R.drawable.aroli_liseret)
    LaunchedEffect(listState.isScrollInProgress) { onBrowse() }
    // Au changement de filtre, retour au début : sinon la liste reste accrochée à la vignette
    // qu'on regardait et celles qui reviennent se rangent hors de l'écran, à gauche.
    var shownFilter by remember { mutableStateOf(filter) }
    if (shownFilter != filter) {
        shownFilter = filter
        listState.requestScrollToItem(0)
    }
    // Le chapitre suivant démarre seul : la bande le suit s'il sort de l'écran.
    LaunchedEffect(currentIndex) {
        if (isCurrentOffScreen(currentIndex, listState.layoutInfo.visibleItemsInfo.map { it.index })) {
            listState.animateScrollToItem(currentIndex, centering)
        }
    }
    // Dans une longue bande, l'enfant perd de vue ce qu'il écoute : sa pochette le ramène dessus.
    val currentStory = stories.getOrNull(currentIndex)
    val showJump by remember(currentIndex) {
        derivedStateOf { isCurrentOffScreen(currentIndex, listState.layoutInfo.visibleItemsInfo.map { it.index }) }
    }
    val scope = rememberCoroutineScope()
    val jumpButton: @Composable () -> Unit = {
        if (currentStory != null) JumpToCurrent(
            story = currentStory,
            visible = showJump,
            onClick = { scope.launch { listState.animateScrollToItem(currentIndex, centering) } },
            modifier = Modifier.offset(x = (-110).dp),
        )
    }

    val pop = remember { Animatable(if (revealed) POP_TOTAL_MILLIS.toFloat() else 0f) }
    LaunchedEffect(revealed) {
        if (revealed) pop.animateTo(POP_TOTAL_MILLIS.toFloat(), tween(POP_TOTAL_MILLIS, POP_START_MILLIS, LinearEasing))
    }

    var seeking by remember { mutableStateOf<StoryItem?>(null) }
    seeking?.let { story ->
        val duration = story.durationSeconds ?: return@let
        PositionDialog(
            title = story.title,
            durationSeconds = duration,
            startSeconds = (positionMs(story.id) ?: savedPositions[story.id] ?: 0L) / 1000,
            onChoose = { seconds ->
                onSeek(story.id, seconds * 1000)
                seeking = null
            },
            onDismiss = { seeking = null },
        )
    }

    var resetting by remember { mutableStateOf<StoryItem?>(null) }
    resetting?.let { folder ->
        ResetDialog(
            title = folder.title,
            onConfirm = {
                onResetProgress(folder)
                resetting = null
            },
            onDismiss = { resetting = null },
        )
    }

    var searching by remember { mutableStateOf(false) }
    if (searching) {
        SearchDialog(
            onSearch = { query ->
                searching = false
                onSearch(query)
            },
            onDismiss = { searching = false },
        )
    }

    Column(modifier = Modifier.fillMaxSize().padding(top = 64.dp)) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Exclusifs : un LazyRow vide plein écran, posé par-dessus, avalerait les taps du bouton.
            if (emptyHome != null) {
                Starfield(Modifier.fillMaxSize().alpha(0.55f), EmptyHomeStars)
                EmptyHomeHint(emptyHome, onPickFolder)
            } else LazyRow(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = SidePadding),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                itemsIndexed(stories, key = { _, story -> story.id }) { index, story ->
                    val current = index == currentIndex
                    Card(
                        modifier = Modifier.animateItem().width(CardWidth).heightIn(max = 200.dp).fillMaxHeight()
                            .graphicsLayer {
                                val rank = (index - listState.firstVisibleItemIndex).coerceIn(0, POP_LAST_RANK)
                                val t = ((pop.value - rank * POP_STAGGER_MILLIS) / POP_MILLIS).coerceIn(0f, 1f)
                                alpha = (2f * t).coerceAtMost(1f)
                                scaleX = 0.5f + 0.5f * PopEasing.transform(t)
                                scaleY = scaleX
                            }
                            .drawWithContent {
                                drawContent()
                                if (current) translate(-TrailSide.toPx(), -TrailTop.toPx()) {
                                    with(liseret) { draw(Size(size.width + 2 * TrailSide.toPx(), size.height + (TrailTop + TrailBottom).toPx())) }
                                }
                            }
                            .combinedClickable(
                                onClick = { if (story.isFolder) onOpenFolder(story) else onSelect(index) },
                                onLongClick = { if (story.isFolder) resetting = story else seeking = story }
                                    .takeIf { story.isFolder || story.durationSeconds != null },
                            ),
                    ) {
                        // La pochette prend la hauteur que laissent le titre et la durée.
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            if (story.imageUri != null) {
                                AsyncImage(
                                    model = story.imageUri,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                // Sans image : la première lettre du titre.
                                Text(
                                    text = story.title.take(1).uppercase(),
                                    style = MaterialTheme.typography.displayLarge,
                                    modifier = Modifier.align(Alignment.Center),
                                )
                            }
                            // Un livre : temps écouté de tous ses chapitres, et coche quand il atteint le total.
                            val listened = story.trackDurations?.let { listenedSeconds(it, savedPositions, readIds) }
                            // Un podcast : épisodes écoutés sur le total.
                            val heard = story.episodeIds?.count { it in readIds }
                            val done = when {
                                heard != null -> heard > 0 && heard == story.episodeIds.size
                                // Sans durées (aventure), la coche vient d'une fin atteinte.
                                story.isFolder -> if (listened != null) listened == story.durationSeconds else story.id in readIds
                                else -> story.id in readIds
                            }
                            if (done) {
                                Text(
                                    text = "✓",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                        .background(Color(0xFF2E7D32), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp)
                                        .semantics { contentDescription = "Lu" },
                                )
                            }
                            // Posé sur l'image, qui garde sa taille : « écoulé/durée » dès que la piste ou le livre est commencé.
                            if (heard != null) {
                                CornerBadge("$heard/${story.episodeIds.size}", Modifier.align(Alignment.BottomEnd))
                            } else if (story.durationSeconds != null) {
                                val live by produceState<Long?>(null, story.id) {
                                    while (true) {
                                        value = positionMs(story.id)
                                        delay(500)
                                    }
                                }
                                val elapsed = listened ?: ((live ?: savedPositions[story.id] ?: 0L) / 1000)
                                val total = DateUtils.formatElapsedTime(story.durationSeconds)
                                CornerBadge(
                                    if (elapsed > 0) "${DateUtils.formatElapsedTime(elapsed)}/$total" else total,
                                    Modifier.align(Alignment.BottomEnd),
                                )
                            }
                            if (current && !story.isFolder) {
                                PlaybackBadge(isPlaying, isBuffering, Modifier.align(Alignment.Center))
                            }
                        }
                        // Hauteur fixée à deux lignes : les cartes restent alignées.
                        Text(
                            text = story.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (story.isFolder) Color(0xFFFFA500) else Color.Unspecified,  // dossiers en orange
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                        // Seuls les épisodes de podcast se téléchargent.
                        if (story.isDownloaded != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.End,
                            ) {
                                DownloadButton(
                                    done = story.isDownloaded,
                                    percent = downloadPercent.takeIf { downloadingId == story.id },
                                    busy = downloadingId != null,
                                    onDownload = { onDownload(index) },
                                )
                            }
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
        if (canNavigateBack) {
            Box(modifier = Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(id = R.drawable.aroli_retour_arrow),
                    contentDescription = "Retour",
                    modifier = Modifier.fillMaxSize().clickable(onClick = onGoBack),
                )
                // La loupe à droite de la flèche, qui reste au milieu.
                Image(
                    painter = painterResource(id = R.drawable.aroli_loupe),
                    contentDescription = "Chercher",
                    modifier = Modifier.offset(x = 110.dp).size(72.dp).clip(CircleShape).clickable { searching = true },
                )
                jumpButton()
            }
        } else if (onOpenLibrary != null) {
            // À la racine, la place de la flèche sert à la bibliothèque.
            Box(modifier = Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) {
                Image(
                    painter = painterResource(id = R.drawable.aroli_bibliotheque),
                    contentDescription = "Bibliothèque",
                    modifier = Modifier.size(72.dp).clip(CircleShape).clickable(onClick = onOpenLibrary),
                )
                jumpButton()
            }
        } else {
            // Place de la flèche réservée : les vignettes restent à la même hauteur d'un niveau à l'autre.
            Box(modifier = Modifier.fillMaxWidth().height(72.dp), contentAlignment = Alignment.Center) { jumpButton() }
        }
    }
}

/** Pochette ronde de l'histoire en cours, à gauche du bouton du milieu, tant qu'elle est hors de l'écran. */
@Composable
private fun JumpToCurrent(story: StoryItem, visible: Boolean, onClick: () -> Unit, modifier: Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable(onClick = onClick)
                .semantics { contentDescription = "Revenir à l'histoire en cours" },
            contentAlignment = Alignment.Center,
        ) {
            if (story.imageUri != null) {
                AsyncImage(model = story.imageUri, contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                // Sans image : la première lettre du titre, comme sur la carte.
                Text(text = story.title.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
            }
        }
    }
}

@Composable
private fun CornerBadge(text: String, modifier: Modifier) {
    Text(
        text = text,
        color = Color.White,
        style = MaterialTheme.typography.bodyMedium,
        modifier = modifier.padding(6.dp)
            .background(Color(0xB3000000), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

// Ciel de l'accueil vide : positions tirées une fois (graine fixe), comme les réglages parents.
private val EmptyHomeStars = Random(5).let { random ->
    List(26) { Star(random.nextFloat(), random.nextFloat(), 2.5f + random.nextFloat() * 4f, random.nextFloat() * 6.28f) }
}

/** Accueil vide : une invitation aux parents, centrée, douce (pas une erreur donc pas de rouge). */
@Composable
private fun EmptyHomeHint(kind: EmptyHome, onPickFolder: () -> Unit) {
    val text = when (kind) {
        EmptyHome.CHOOSE_FOLDER ->
            "Parents : choisissez le dossier de la boîte (Documents convient, ou créez-en un), où déposer les livres et les podcasts. En attendant, la bibliothèque (en bas) propose des podcasts."
        EmptyHome.FILL_FOLDER ->
            "Parents : déposez des livres et des podcasts dans le dossier choisi, ou connectez la bibliothèque Koofr dans les réglages ⚙. En attendant, la bibliothèque (en bas) propose des podcasts."
    }
    Column(
        modifier = Modifier.widthIn(max = 640.dp).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Pas encore d'histoires",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFFFE0A3),
            textAlign = TextAlign.Center,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = Ivory,
            textAlign = TextAlign.Center,
        )
        if (kind == EmptyHome.CHOOSE_FOLDER) {
            Button(onClick = onPickFolder) { Text("Choisir le dossier") }
        }
    }
}
