package com.jesus.audioclean.ui.theme

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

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

private val LightColorScheme = lightColorScheme(
    primary = Purple40,
    secondary = PurpleGrey40,
    tertiary = Pink40
)

@Composable
fun AudioCleanTheme(
    darkTheme: Boolean = true,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && darkTheme -> {
            val context = LocalContext.current
            dynamicDarkColorScheme(context).copy(
                background = DarkBackground,
                surface = DarkSurface,
                surfaceVariant = DarkSurfaceVariant
            )
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
