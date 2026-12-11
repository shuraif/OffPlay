package dev.blackout.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BlackColorScheme = darkColorScheme(
    primary = Accent, onPrimary = Color.Black,
    primaryContainer = Surface1, onPrimaryContainer = OnBlack,
    secondary = Accent, onSecondary = Color.Black,
    secondaryContainer = Surface1, onSecondaryContainer = OnBlack,
    tertiary = Accent, onTertiary = Color.Black,
    tertiaryContainer = Surface1, onTertiaryContainer = OnBlack,
    background = Color.Black, onBackground = OnBlack,
    surface = Color.Black, onSurface = OnBlack,
    surfaceVariant = Surface1, onSurfaceVariant = OnBlackMuted,
    surfaceTint = Color.Transparent, // kills elevation tint
    surfaceBright = Surface1, surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color.Black,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface1,
    surfaceContainerHighest = Surface1,
    outline = Divider, outlineVariant = Divider,
    scrim = Color.Black, error = ErrorRed, onError = Color.Black,
    errorContainer = Surface1, onErrorContainer = ErrorRed,
    inverseSurface = OnBlack, inverseOnSurface = Color.Black,
    inversePrimary = Accent,
)

/** The only theme. No light variant, no dynamic colour, no `isSystemInDarkTheme()` branching (CLAUDE.md §7.2). */
@Composable
fun BlackoutTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BlackColorScheme,
        typography = BlackTypography,
        shapes = BlackShapes,
        content = content,
    )
}
