package dev.blackout.player.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

/**
 * The Material scheme for a palette. Every role is set explicitly so no container renders as a tinted default, and
 * elevation tint is off (CLAUDE.md §7.2); the dark or light base only supplies the roles the palette does not name.
 */
fun Palette.toColorScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent, onPrimary = onAccent,
        primaryContainer = surface1, onPrimaryContainer = onBackground,
        secondary = accent, onSecondary = onAccent,
        secondaryContainer = surface1, onSecondaryContainer = onBackground,
        tertiary = accent, onTertiary = onAccent,
        tertiaryContainer = surface1, onTertiaryContainer = onBackground,
        background = background, onBackground = onBackground,
        surface = background, onSurface = onBackground,
        surfaceVariant = surface1, onSurfaceVariant = onMuted,
        surfaceTint = Color.Transparent,
        surfaceBright = surface1, surfaceDim = background,
        surfaceContainerLowest = background,
        surfaceContainerLow = background,
        surfaceContainer = surface1,
        surfaceContainerHigh = surface1,
        surfaceContainerHighest = surface1,
        outline = divider, outlineVariant = divider,
        scrim = Color.Black, error = error, onError = onAccent,
        errorContainer = surface1, onErrorContainer = error,
        inverseSurface = onBackground, inverseOnSurface = background,
        inversePrimary = accent,
    )
}

/** Applies [palette] (AMOLED by default) to the whole app: its tokens, and the Material scheme built from it. */
@Composable
fun BlackoutTheme(palette: Palette = AmoledPalette, content: @Composable () -> Unit) {
    val scheme = remember(palette) { palette.toColorScheme() }
    WindowAppearance(palette)
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = BlackTypography,
            shapes = BlackShapes,
            content = content,
        )
    }
}
