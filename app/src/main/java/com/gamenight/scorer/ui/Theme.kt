package com.gamenight.scorer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF00305F),
    primaryContainer = Color(0xFF1F3A5F),
    onPrimaryContainer = Color(0xFFD6E3FF),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE6E8EC),
    surface = Color(0xFF171A1F),
    onSurface = Color(0xFFE6E8EC),
    surfaceVariant = Color(0xFF262A31),
    onSurfaceVariant = Color(0xFFB8BEC8),
)

private val LightColors = lightColorScheme(primary = Color(0xFF1A5FC4))

/** Dark by default (easy on the eyes at a live event); can be switched to light on the home screen. */
@Composable
fun GameNightTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
