package com.seba.autohz.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val OledBlack = Color(0xFF000000)
val SurfaceElevated = Color(0xFF0E0E11)
val SurfaceHighlight = Color(0xFF1A1A1F)
val BorderHairline = Color(0xFF232329)
val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFF8E8E93)
val TextMuted = Color(0xFF5A5A60)
val AccentGreen = Color(0xFF34C759)
val AccentAmber = Color(0xFFFFD60A)

private val AutoHzColors = darkColorScheme(
    primary = TextPrimary,
    onPrimary = OledBlack,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = SurfaceElevated,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceHighlight,
    onSurfaceVariant = TextSecondary,
    outline = BorderHairline
)

@Composable
fun AutoHzTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AutoHzColors, content = content)
}
