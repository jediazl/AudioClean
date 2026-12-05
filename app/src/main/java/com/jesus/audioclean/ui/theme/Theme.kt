package com.jesus.audioclean.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryViolet,
    onPrimary = Color(0xFF1E0942),
    primaryContainer = PrimaryContainerViolet,
    onPrimaryContainer = OnPrimaryContainerViolet,
    secondary = SecondaryTeal,
    onSecondary = Color(0xFF003730),
    tertiary = TertiaryPink,
    background = DarkBackground,
    onBackground = Color(0xFFF2F0F7),
    surface = DarkSurface,
    onSurface = Color(0xFFF2F0F7),
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFAEB4C4),
    outline = Color(0xFF4C5366)
)

/**
 * Tema único de AudioClean: la app es siempre oscura, así que no hay
 * variante clara ni color dinámico que mantener en paralelo.
 */
@Composable
fun AudioCleanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
