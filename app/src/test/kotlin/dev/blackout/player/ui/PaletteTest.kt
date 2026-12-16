package dev.blackout.player.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import dev.blackout.player.ui.theme.AmoledPalette
import dev.blackout.player.ui.theme.toColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    // The Material scheme the app used before palettes existed, copied here so the refactor can be checked against it.
    private val black = Color(0xFF000000)
    private val surface1 = Color(0xFF0D0D0D)
    private val divider = Color(0xFF1F1F1F)
    private val onBlack = Color(0xFFF2F2F2)
    private val muted = Color(0xFF9A9A9A)
    private val accent = Color(0xFF3D9BFF)
    private val errorRed = Color(0xFFFF5C5C)

    private val original: ColorScheme = darkColorScheme(
        primary = accent, onPrimary = Color.Black,
        primaryContainer = surface1, onPrimaryContainer = onBlack,
        secondary = accent, onSecondary = Color.Black,
        secondaryContainer = surface1, onSecondaryContainer = onBlack,
        tertiary = accent, onTertiary = Color.Black,
        tertiaryContainer = surface1, onTertiaryContainer = onBlack,
        background = Color.Black, onBackground = onBlack,
        surface = Color.Black, onSurface = onBlack,
        surfaceVariant = surface1, onSurfaceVariant = muted,
        surfaceTint = Color.Transparent,
        surfaceBright = surface1, surfaceDim = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color.Black,
        surfaceContainer = surface1,
        surfaceContainerHigh = surface1,
        surfaceContainerHighest = surface1,
        outline = divider, outlineVariant = divider,
        scrim = Color.Black, error = errorRed, onError = Color.Black,
        errorContainer = surface1, onErrorContainer = errorRed,
        inverseSurface = onBlack, inverseOnSurface = Color.Black,
        inversePrimary = accent,
    )

    /** Every role the old scheme set, by name, so a mismatch says which one differs. */
    private fun roles(s: ColorScheme) = linkedMapOf(
        "primary" to s.primary, "onPrimary" to s.onPrimary,
        "primaryContainer" to s.primaryContainer, "onPrimaryContainer" to s.onPrimaryContainer,
        "secondary" to s.secondary, "onSecondary" to s.onSecondary,
        "secondaryContainer" to s.secondaryContainer, "onSecondaryContainer" to s.onSecondaryContainer,
        "tertiary" to s.tertiary, "onTertiary" to s.onTertiary,
        "tertiaryContainer" to s.tertiaryContainer, "onTertiaryContainer" to s.onTertiaryContainer,
        "background" to s.background, "onBackground" to s.onBackground,
        "surface" to s.surface, "onSurface" to s.onSurface,
        "surfaceVariant" to s.surfaceVariant, "onSurfaceVariant" to s.onSurfaceVariant,
        "surfaceTint" to s.surfaceTint, "surfaceBright" to s.surfaceBright, "surfaceDim" to s.surfaceDim,
        "surfaceContainerLowest" to s.surfaceContainerLowest, "surfaceContainerLow" to s.surfaceContainerLow,
        "surfaceContainer" to s.surfaceContainer, "surfaceContainerHigh" to s.surfaceContainerHigh,
        "surfaceContainerHighest" to s.surfaceContainerHighest,
        "outline" to s.outline, "outlineVariant" to s.outlineVariant,
        "scrim" to s.scrim, "error" to s.error, "onError" to s.onError,
        "errorContainer" to s.errorContainer, "onErrorContainer" to s.onErrorContainer,
        "inverseSurface" to s.inverseSurface, "inverseOnSurface" to s.inverseOnSurface,
        "inversePrimary" to s.inversePrimary,
    )

    @Test
    fun `the AMOLED palette builds exactly the colour scheme the app used before palettes`() {
        val built = roles(AmoledPalette.toColorScheme())
        roles(original).forEach { (role, expected) -> assertEquals(role, expected, built.getValue(role)) }
    }

    @Test
    fun `the AMOLED palette keeps the original token values`() {
        assertEquals(black, AmoledPalette.background)
        assertEquals(surface1, AmoledPalette.surface1)
        assertEquals(divider, AmoledPalette.divider)
        assertEquals(onBlack, AmoledPalette.onBackground)
        assertEquals(muted, AmoledPalette.onMuted)
        assertEquals(accent, AmoledPalette.accent)
        assertEquals(Color(0xFFFFB020), AmoledPalette.warn)
        assertEquals(errorRed, AmoledPalette.error)
        assertEquals(Color.Black, AmoledPalette.onAccent)
        assertTrue(AmoledPalette.isDark)
    }
}
