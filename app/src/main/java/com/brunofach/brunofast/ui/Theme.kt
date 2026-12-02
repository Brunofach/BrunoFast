package com.brunofach.brunofast.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Teal = Color(0xFF0F5C4D)
val TealLight = Color(0xFF5FB8A3)
val Amber = Color(0xFFFFB020)
val WarnOrange = Color(0xFFE67E22)
val DangerRed = Color(0xFFC0392B)
val WaterBlue = Color(0xFF2E86DE)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEDE4),
    onPrimaryContainer = Color(0xFF00201A),
    secondary = Amber,
    background = Color(0xFFF6F8F7),
    surface = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = TealLight,
    onPrimary = Color(0xFF00382D),
    primaryContainer = Color(0xFF0F5C4D),
    onPrimaryContainer = Color(0xFFCDEDE4),
    secondary = Amber,
)

@Composable
fun BrunoFastTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
