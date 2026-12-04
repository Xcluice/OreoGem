package com.xcluice.oreogem.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object OreoColors {
    val InkBlack = Color(0xFF0B0B0D)
    val Charcoal = Color(0xFF131317)
    val Graphite = Color(0xFF1C1C22)
    val Border = Color(0xFF282830)
    val OffWhite = Color(0xFFF4F4F6)
    val Silver = Color(0xFFD4D4DC)
    val Muted = Color(0xFF8E8E9A)
    val SubtleText = Color(0xFF63636E)
    val CodeBg = Color(0xFF0E0E12)
    val StatusOk = Color(0xFF9EB59B)    // Restrained muted sage (never neon)
    val StatusWarn = Color(0xFFC4A87C)  // Restrained warm sand
    val StatusErr = Color(0xFFC48B8B)   // Restrained muted rose
}

private val MonochromeScheme = darkColorScheme(
    primary = OreoColors.OffWhite,
    onPrimary = OreoColors.InkBlack,
    secondary = OreoColors.Silver,
    onSecondary = OreoColors.InkBlack,
    background = OreoColors.InkBlack,
    onBackground = OreoColors.OffWhite,
    surface = OreoColors.Charcoal,
    onSurface = OreoColors.OffWhite,
    surfaceVariant = OreoColors.Graphite,
    onSurfaceVariant = OreoColors.Muted,
    outline = OreoColors.Border
)

@Composable
fun OreoGemTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MonochromeScheme,
        content = content
    )
}
