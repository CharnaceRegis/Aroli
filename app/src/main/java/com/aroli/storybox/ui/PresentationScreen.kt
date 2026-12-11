package com.aroli.storybox.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aroli.storybox.R
import com.aroli.storybox.data.PRESENTATION_WELCOME
import com.aroli.storybox.data.PresentationItem
import kotlinx.coroutines.launch

private const val CHAR_MILLIS = 45
private const val HOLD_MILLIS = 4500
private const val TEXT_FADE_MILLIS = 600
private const val ICON_POP_MILLIS = 450
private val Pop = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)
private const val DESCRIPTION_CHAR_MILLIS = 30
private const val ITEM_PAUSE_MILLIS = 350

/**
 * Bienvenue : le texte s'écrit au centre de l'écran, s'estompe, puis les éléments de l'accueil
 * apparaissent un à un, du haut vers le bas, chacun avec sa description, sur le ciel étoilé de
 * l'ouverture. Un toucher saute à la fin ; la flèche « suivant » ne vient qu'ensuite.
 * `replay` (bouton « i » de l'accueil) : la liste se rejoue comme la première fois, sans le texte
 * d'accueil ; la flèche, dans son sens d'origine et active tout de suite, ramène à l'accueil.
 * C'est une branche d'écran, pas une fenêtre : un Dialog ferait revenir la barre de navigation.
 */
@Composable
fun PresentationScreen(items: List<PresentationItem>, replay: Boolean = false, onDone: () -> Unit) {
    val textEnd = PRESENTATION_WELCOME.length * CHAR_MILLIS
    val fadeStart = textEnd + HOLD_MILLIS
    val listStart = fadeStart + TEXT_FADE_MILLIS
    // Un élément : l'icône apparaît, sa description s'écrit, une courte pause, le suivant commence.
    val starts = items.runningFold(listStart) { start, item -> start + itemMillis(item) }
    val end = starts.last()

    // En relecture, on saute le texte d'accueil : l'animation repart de la liste.
    val from = if (replay) listStart else 0
    val elapsed = remember { Animatable(from.toFloat()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        elapsed.animateTo(end.toFloat(), tween(end - from, easing = LinearEasing))
    }
    val finished by remember { derivedStateOf { elapsed.value >= end } }

    // La fenêtre ne commence pas au bord gauche de l'écran (encoche en paysage) : on rend cette
    // largeur à droite pour que le contenu soit centré sur l'écran, pas sur la fenêtre.
    val view = LocalView.current
    var leftInsetPx by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onGloballyPositioned {
                val location = IntArray(2)
                view.getLocationOnScreen(location)
                leftInsetPx = location[0]
            }
            // Un toucher saute à la fin de l'animation : texte effacé, éléments tous là.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                if (!finished) scope.launch { elapsed.snapTo(end.toFloat()) }
            },
    ) {
        Box(Modifier.fillMaxSize().padding(end = with(LocalDensity.current) { leftInsetPx.toDp() })) {
            Starfield(Modifier.fillMaxSize())
            PresentationContent(items, starts, fadeStart, finished, replay, onDone) { elapsed.value }
        }
    }
}

@Composable
private fun PresentationContent(
    items: List<PresentationItem>,
    starts: List<Int>,
    fadeStart: Int,
    finished: Boolean,
    replay: Boolean,
    onDone: () -> Unit,
    now: () -> Float,
) {
    // Recomposé à chaque lettre, pas à chaque image.
    val written by remember { derivedStateOf { (now() / CHAR_MILLIS).toInt().coerceAtMost(PRESENTATION_WELCOME.length) } }
    Box(Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, top = 40.dp, bottom = 16.dp)) {
        // Le texte entier est posé, la partie à venir est transparente : rien ne bouge en s'écrivant.
        Text(
            text = buildAnnotatedString {
                append(PRESENTATION_WELCOME.take(written))
                withStyle(SpanStyle(color = Color.Transparent)) { append(PRESENTATION_WELCOME.drop(written)) }
            },
            fontFamily = FontFamily.Serif,
            fontSize = 26.sp,
            textAlign = TextAlign.Center,
            color = Ivory,
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer { alpha = 1f - ((now() - fadeStart) / TEXT_FADE_MILLIS).coerceIn(0f, 1f) }
                .clearAndSetSemantics { contentDescription = PRESENTATION_WELCOME },
        )
        // Toutes les lignes prennent la largeur de la plus longue : le bloc est centré, les icônes alignées.
        Column(
            modifier = Modifier.align(Alignment.TopCenter).width(IntrinsicSize.Max),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items.forEachIndexed { index, item ->
                ItemRow(item, start = starts[index], now = now)
            }
        }
        // Première fois : la flèche de retour, retournée, dit « suivant » ; invisible et sans effet
        // tant que tout n'est pas là. En relecture : la flèche d'origine, en bas à gauche, toujours là.
        Image(
            painter = painterResource(R.drawable.aroli_retour_arrow),
            contentDescription = if (replay) "Retour" else "Suivant",
            modifier = Modifier
                .align(if (replay) Alignment.BottomStart else Alignment.BottomEnd)
                .size(width = 108.dp, height = 72.dp)
                .graphicsLayer {
                    scaleX = if (replay) 1f else -1f
                    alpha = if (finished || replay) 1f else 0f
                }
                .clickable(enabled = finished || replay, onClick = onDone),
        )
    }
}

private fun itemMillis(item: PresentationItem) =
    ICON_POP_MILLIS + item.description.length * DESCRIPTION_CHAR_MILLIS + ITEM_PAUSE_MILLIS

@Composable
private fun ItemRow(item: PresentationItem, start: Int, now: () -> Float) {
    val text = item.description
    val written by remember { derivedStateOf { ((now() - start - ICON_POP_MILLIS) / DESCRIPTION_CHAR_MILLIS).toInt().coerceIn(0, text.length) } }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Deux icônes de large pour les filtres : les autres sont centrées dans la même largeur.
        // Lu au dessin seulement : l'apparition de l'icône ne recompose pas.
        Row(
            modifier = Modifier.width(96.dp).graphicsLayer {
                val shown = ((now() - start) / ICON_POP_MILLIS).coerceIn(0f, 1f)
                // Jaillit de rien et dépasse un peu sa taille avant de s'y poser.
                alpha = (shown * 4f).coerceAtMost(1f)
                scaleX = Pop.transform(shown)
                scaleY = scaleX
            },
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            when (item) {
                PresentationItem.FILTERS -> {
                    Icon(R.drawable.aroli_livres)
                    Icon(R.drawable.aroli_podcasts)
                }
                PresentationItem.LIBRARY -> Icon(R.drawable.aroli_bibliotheque)
                PresentationItem.SEED -> Icon(R.drawable.aroli_graine_100)
                PresentationItem.INFO -> Icon(R.drawable.aroli_info)
                PresentationItem.SETTINGS -> Icon(R.drawable.aroli_reglages)
            }
        }
        // Description entière posée, partie à venir transparente : la ligne ne bouge pas en s'écrivant.
        Text(
            text = buildAnnotatedString {
                append(text.take(written))
                withStyle(SpanStyle(color = Color.Transparent)) { append(text.drop(written)) }
            },
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            color = Ivory,
            modifier = Modifier.clearAndSetSemantics { contentDescription = text },
        )
    }
}

// Les images ont des coins noirs : découpées en rond comme sur l'accueil.
@Composable
private fun Icon(resource: Int) {
    Image(
        painter = painterResource(id = resource),
        contentDescription = null,
        modifier = Modifier.size(44.dp).clip(CircleShape),
    )
}
