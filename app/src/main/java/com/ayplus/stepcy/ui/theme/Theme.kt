package com.ayplus.stepcy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// AY+ StepCy: track-clay progress, mint when the goal is met, deep navy ink.
private val Light = lightColorScheme(
    primary = Color(0xFFBF432A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0D8),
    onPrimaryContainer = Color(0xFF3D0E03),
    secondary = Color(0xFF0F6E55),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3F1E6),
    onSecondaryContainer = Color(0xFF00291C),
    background = Color(0xFFF3F5FA),
    onBackground = Color(0xFF141B34),
    surface = Color(0xFFF3F5FA),
    onSurface = Color(0xFF141B34),
    surfaceVariant = Color(0xFFE3E6F0),
    onSurfaceVariant = Color(0xFF525A76),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFEBEEF6),
    surfaceContainerHighest = Color.White,
    outline = Color(0xFF8A91AC),
    outlineVariant = Color(0xFFCDD1E0),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF8A6B),
    onPrimary = Color(0xFF35100A),
    primaryContainer = Color(0xFF5A2418),
    onPrimaryContainer = Color(0xFFFFDAD1),
    secondary = Color(0xFF63E2B4),
    onSecondary = Color(0xFF00291C),
    secondaryContainer = Color(0xFF14493A),
    onSecondaryContainer = Color(0xFFC9F7E6),
    background = Color(0xFF0C1122),
    onBackground = Color(0xFFEEF0F8),
    surface = Color(0xFF0C1122),
    onSurface = Color(0xFFEEF0F8),
    surfaceVariant = Color(0xFF222B4B),
    onSurfaceVariant = Color(0xFFA9B1CF),
    surfaceContainerLowest = Color(0xFF090D1A),
    surfaceContainerLow = Color(0xFF151C35),
    surfaceContainer = Color(0xFF151C35),
    surfaceContainerHigh = Color(0xFF1C2441),
    surfaceContainerHighest = Color(0xFF151C35),
    outline = Color(0xFF6B759C),
    outlineVariant = Color(0xFF333D62),
)

@Composable
fun StepCyTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
