package com.ei.ownplayer.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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

/**
 * Each colour of [target], eased from the previous one over [THEME_FADE_MS] when the target changes, so switching theme
 * or accent cross-fades the whole app rather than snapping. The first value is taken as is (no fade on start-up).
 * Dark or light is a switch: it cannot be blended, so it changes at once. Skipped when system animations are off.
 */
@Composable
private fun Palette.eased(): Palette {
    val spec = tween<Color>(THEME_FADE_MS)
    return Palette(
        isDark = isDark,
        background = animateColorAsState(background, spec, label = "themeBackground").value,
        surface1 = animateColorAsState(surface1, spec, label = "themeSurface").value,
        divider = animateColorAsState(divider, spec, label = "themeDivider").value,
        onBackground = animateColorAsState(onBackground, spec, label = "themeText").value,
        onMuted = animateColorAsState(onMuted, spec, label = "themeMuted").value,
        accent = animateColorAsState(accent, spec, label = "themeAccent").value,
        onAccent = animateColorAsState(onAccent, spec, label = "themeOnAccent").value,
        warn = animateColorAsState(warn, spec, label = "themeWarn").value,
        error = animateColorAsState(error, spec, label = "themeError").value,
    )
}

private const val THEME_FADE_MS = 320

/**
 * Applies [palette] (AMOLED by default) to the whole app: its tokens, and the Material scheme built from it. The colours
 * cross-fade when [palette] changes ([eased]). The window and the saved first-frame colour follow the target at once, so
 * they are written once per change, not on every animation frame.
 */
@Composable
fun OwnPlayTheme(palette: Palette = AmoledPalette, content: @Composable () -> Unit) {
    val shown = palette.eased()
    val scheme = remember(shown) { shown.toColorScheme() }
    WindowAppearance(palette)
    CompositionLocalProvider(LocalPalette provides shown) {
        MaterialTheme(
            colorScheme = scheme,
            typography = BlackTypography,
            shapes = BlackShapes,
            content = content,
        )
    }
}
