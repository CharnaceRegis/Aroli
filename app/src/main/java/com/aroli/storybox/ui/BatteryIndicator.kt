package com.aroli.storybox.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aroli.storybox.R
import kotlinx.coroutines.delay

private val seedImages = listOf(
    R.drawable.aroli_graine_10,
    R.drawable.aroli_graine_25,
    R.drawable.aroli_graine_50,
    R.drawable.aroli_graine_75,
    R.drawable.aroli_graine_100,
)

/** Images à enchaîner, en rangs de [seedImages] : une seule sur batterie, la pousse sur secteur. */
internal fun seedFrames(percentage: Int, plugged: Boolean, full: Boolean): List<Int> {
    val level = when {
        percentage < 10 -> 0
        percentage < 25 -> 1
        percentage < 50 -> 2
        percentage < 75 -> 3
        else -> 4
    }
    return when {
        !plugged -> listOf(level)
        full -> listOf(4)
        // Dès 75 % le niveau est déjà l'arbre : on repart d'un cran plus bas pour qu'il pousse encore.
        else -> (minOf(level, 3)..4).toList()
    }
}

/**
 * Kid-friendly battery indicator using image assets.
 * Displays different seed/graine images based on battery level.
 * Optionally shows battery percentage text.
 * Blinks when battery is below 10%.
 * 
 * Battery levels:
 * - < 10%: aroli_graine_10 (blinking)
 * - < 25%: aroli_graine_25
 * - < 50%: aroli_graine_50
 * - < 75%: aroli_graine_75
 * - >= 75%: aroli_graine_100
 *
 * Sur secteur, la graine pousse en boucle jusqu'à l'arbre. Pleine : arbre fixe et éclair.
 */
@Composable
fun BatteryIndicator(showPercentage: Boolean = true) {
    val context = LocalContext.current
    val batteryLevel = remember { mutableIntStateOf(0) }
    val isPlugged = remember { mutableStateOf(false) }
    val isFull = remember { mutableStateOf(false) }

    // Listen for battery changes using BroadcastReceiver
    DisposableEffect(context) {
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    
                    batteryLevel.intValue = if (scale > 0) (level * 100 / scale) else 0
                    // Branché, et pas « en charge » : un chargeur faible laisse l'état à NOT_CHARGING.
                    isPlugged.value = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                    isFull.value = status == BatteryManager.BATTERY_STATUS_FULL || batteryLevel.intValue >= 100
                }
            }
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(batteryReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(batteryReceiver, filter)
        }

        onDispose { 
            context.unregisterReceiver(batteryReceiver)
        }
    }

    val percentage = batteryLevel.intValue

    val frames = seedFrames(percentage, isPlugged.value, isFull.value)
    var frame by remember(frames) { mutableIntStateOf(0) }
    LaunchedEffect(frames) {
        while (frames.size > 1) {
            delay(700)
            frame = (frame + 1) % frames.size
        }
    }
    val drawableResId = seedImages[frames.getOrElse(frame) { frames.first() }]
    val lowBattery = percentage < 10 && !isPlugged.value

    Box(
        modifier = Modifier
            .background(
                color = Color(0x1A000000),  // Transparent black (10% opacity)
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 2.dp),
        ) {
            // Battery image icon (with blinking effect if < 10%)
            Image(
                painter = painterResource(id = drawableResId),
                contentDescription = if (isPlugged.value) "Batterie en charge" else "Niveau de batterie",
                modifier = Modifier.size(48.dp).clip(CircleShape),  // les coins de l'image sont noirs
                alpha = if (lowBattery) blinkingAlpha() else 1f,
            )

            if (isPlugged.value && isFull.value) {
                Icon(
                    painter = painterResource(R.drawable.ic_bolt),
                    contentDescription = "Branché",
                    tint = Color(0xFFEBDDBF),
                    modifier = Modifier.size(20.dp),
                )
            }

            // Battery percentage text (optional)
            if (showPercentage) {
                Text(
                    text = "$percentage%",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.Gray,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
        }
    }
}

// Appelée seulement batterie faible : l'animation redessine en continu tant qu'elle existe.
@Composable
private fun blinkingAlpha(): Float {
    val infiniteTransition = rememberInfiniteTransition(label = "BatteryBlink")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing)
        ),
        label = "BatteryAlpha"
    )
    return alpha
}
