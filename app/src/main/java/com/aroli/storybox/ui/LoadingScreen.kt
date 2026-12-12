package com.aroli.storybox.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aroli.storybox.R
import kotlin.math.PI
import kotlin.math.sin

internal val Ivory = Color(0xFFE8DCC8)
private const val WRITING_MILLIS = 2000

/** Position (en fraction de la zone), rayon en dp et décalage de scintillement d'une étoile. */
internal class Star(val x: Float, val y: Float, val radius: Float, val shift: Float)

private val STARS = listOf(
    Star(0.12f, 0.20f, 9f, 0f),
    Star(0.18f, 0.74f, 6f, 2.8f),
    Star(0.04f, 0.50f, 4f, 4.4f),
    Star(0.85f, 0.12f, 7f, 1.6f),
    Star(0.94f, 0.52f, 10f, 3.8f),
    Star(0.80f, 0.84f, 5f, 5.6f),
)

// icon_appli est un carré à coins noirs : découpé au ras de son cercle, il laisse voir le halo.
private val Medallion = GenericShape { size, _ ->
    val inset = size.width * 0.028f
    addOval(Rect(inset, inset, size.width - inset, size.height - inset))
}

/** Ouverture de la boîte à histoires : le fennec respire, les étoiles scintillent, « Aroli » s'écrit. */
@Composable
fun LoadingScreen() {
    val elapsed = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        elapsed.animateTo(WRITING_MILLIS.toFloat(), tween(WRITING_MILLIS, easing = LinearEasing))
    }
    val phase by rememberInfiniteTransition(label = "intro").animateFloat(
        initialValue = 0f,
        targetValue = 2 * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "phase",
    )
    // Lues au dessin seulement (graphicsLayer, Canvas) : pas de recomposition à chaque image.
    fun appear(start: Int, duration: Int) = ((elapsed.value - start) / duration).coerceIn(0f, 1f)

    Column(
        // L'écran suivant est déjà dessous : fond opaque, et les touchers s'arrêtent ici.
        modifier = Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.size(width = 360.dp, height = 200.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Halo qui respire derrière le médaillon ; il déborde de la zone, c'est voulu.
                val halo = 145.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        0.6f to Ivory.copy(alpha = 0.12f),
                        1f to Color.Transparent,
                        center = center,
                        radius = halo,
                    ),
                    radius = halo,
                    alpha = (0.75f + 0.25f * sin(phase)) * appear(0, 800),
                )
                drawStars(phase, appear(0, 800))
            }
            Image(
                painter = painterResource(id = R.drawable.icon_appli),
                contentDescription = null,
                modifier = Modifier
                    .size(200.dp)
                    .graphicsLayer {
                        alpha = appear(0, 500)
                        val breath = 1f + 0.025f * sin(phase)
                        scaleX = breath
                        scaleY = breath
                    }
                    .clip(Medallion),
            )
        }
        // Une lettre après l'autre, toutes déjà en place pour que le mot ne bouge pas.
        Row(modifier = Modifier.clearAndSetSemantics { contentDescription = "Aroli" }) {
            "Aroli".forEachIndexed { index, letter ->
                Text(
                    text = letter.toString(),
                    fontFamily = FontFamily.Serif,
                    fontSize = 56.sp,
                    color = Ivory,
                    modifier = Modifier.graphicsLayer { alpha = appear(400 + index * 200, 300) },
                )
            }
        }
        Text(
            text = "la boîte à histoires",
            fontFamily = FontFamily.Serif,
            fontSize = 20.sp,
            color = Ivory,
            modifier = Modifier.graphicsLayer {
                val shown = appear(1500, 500)
                alpha = 0.8f * shown
                translationY = (1f - shown) * 12.dp.toPx()
            },
        )
    }
}

/** Les étoiles qui scintillent, réparties dans toute la zone de dessin ; `alpha` sert à les faire apparaître. */
private fun DrawScope.drawStars(phase: Float, alpha: Float, stars: List<Star> = STARS) {
    stars.forEach { star ->
        val twinkle = 0.55f + 0.45f * sin(phase + star.shift)
        drawStar(Offset(size.width * star.x, size.height * star.y), star.radius.dp.toPx(), twinkle * alpha)
    }
}

/** Le ciel étoilé de l'ouverture, réutilisé derrière les écrans de présentation. */
@Composable
internal fun Starfield(modifier: Modifier = Modifier, stars: List<Star> = STARS) {
    val phase by rememberInfiniteTransition(label = "stars").animateFloat(
        initialValue = 0f,
        targetValue = 2 * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing)),
        label = "phase",
    )
    Canvas(modifier = modifier) { drawStars(phase, 1f, stars) }
}

/** Étoile à quatre branches, comme celles des illustrations. */
private fun DrawScope.drawStar(center: Offset, radius: Float, alpha: Float) {
    val (x, y) = center
    val path = Path().apply {
        moveTo(x, y - radius)
        quadraticBezierTo(x, y, x + radius, y)
        quadraticBezierTo(x, y, x, y + radius)
        quadraticBezierTo(x, y, x - radius, y)
        quadraticBezierTo(x, y, x, y - radius)
    }
    drawPath(path, Ivory, alpha = alpha)
}
