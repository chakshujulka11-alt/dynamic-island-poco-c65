package com.dynamicnotch.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF09090D)
val SurfaceCard = Color(0xFF13141C)
val SurfaceCardElevated = Color(0xFF1A1C27)
val BorderSubtle = Color(0xFF252838)

val AccentBlue = Color(0xFF4F8CFF)
val AccentPurple = Color(0xFFA78BFA)
val AccentGreen = Color(0xFF34D399)
val AccentAmber = Color(0xFFF59E0B)
val AccentPink = Color(0xFFF472B6)
val AccentRed = Color(0xFFF87171)

val TextPrimary = Color(0xFFF4F5FA)
val TextSecondary = Color(0xFF9EA2B5)

private val DynamicNotchColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = Color.White,
    secondary = AccentPurple,
    onSecondary = Color.White,
    tertiary = AccentGreen,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle
)

@Composable
fun DynamicNotchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DynamicNotchColorScheme,
        content = content
    )
}
