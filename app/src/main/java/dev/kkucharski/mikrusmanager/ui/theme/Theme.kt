package dev.kkucharski.mikrusmanager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// Aplikacja jest dark-first, jak strona mikr.us.
private val MikrusColorScheme = darkColorScheme(
    primary = MikrusOrange,
    onPrimary = MikrusTextStrong,
    primaryContainer = MikrusOrange.copy(alpha = 0.16f),
    onPrimaryContainer = MikrusOrangeBright,
    secondary = MikrusOrangeBright,
    onSecondary = MikrusTextStrong,
    secondaryContainer = MikrusOrange.copy(alpha = 0.16f),
    onSecondaryContainer = MikrusOrangeBright,
    tertiary = MikrusPurple,
    onTertiary = MikrusTextStrong,
    tertiaryContainer = MikrusPurple.copy(alpha = 0.16f),
    onTertiaryContainer = MikrusPurple,
    background = MikrusBg,
    onBackground = MikrusText,
    surface = MikrusSurface,
    onSurface = MikrusText,
    surfaceVariant = MikrusSurface2,
    onSurfaceVariant = MikrusMuted,
    surfaceTint = MikrusOrange,
    inverseSurface = MikrusSurface2,
    inverseOnSurface = MikrusText,
    inversePrimary = MikrusOrangeBright,
    surfaceContainerLowest = MikrusBg,
    surfaceContainerLow = MikrusSurface,
    surfaceContainer = MikrusSurface,
    surfaceContainerHigh = MikrusSurface,
    surfaceContainerHighest = MikrusSurface2,
    outline = MikrusBorderStrong,
    outlineVariant = MikrusBorder,
    error = MikrusDanger,
    onError = MikrusTextStrong,
)

@Composable
fun MikrusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MikrusColorScheme,
        typography = MikrusTypography,
        shapes = MikrusShapes,
        content = content,
    )
}
