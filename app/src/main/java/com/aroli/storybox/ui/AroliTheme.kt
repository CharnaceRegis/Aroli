package com.aroli.storybox.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

// Night-time eye comfort: black background, gray arrows/text.
private val NightColorScheme = darkColorScheme(
    background = Color.Black,
    onBackground = Color.Gray,
    surface = Color.Black,
    onSurface = Color.Gray,
    primary = Color.Gray,
    onPrimary = Color.Black,
)

@Composable
fun AroliTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = NightColorScheme) {
        Surface(modifier = Modifier.fillMaxSize(), content = content)
    }
}
