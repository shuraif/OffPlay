package com.ei.ownplayer.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.ei.ownplayer.data.settings.AccentChoice
import com.ei.ownplayer.data.settings.ThemeChoice
import com.ei.ownplayer.ui.theme.AmoledPalette
import com.ei.ownplayer.ui.theme.DarkPalette
import com.ei.ownplayer.ui.theme.LightPalette
import com.ei.ownplayer.ui.theme.MidnightPalette
import com.ei.ownplayer.ui.theme.Palette
import com.ei.ownplayer.ui.theme.accentColors
import com.ei.ownplayer.ui.theme.paletteFor
import com.ei.ownplayer.ui.theme.wallpaperIsDark
import com.ei.ownplayer.ui.theme.withAccent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeChoiceTest {
    private val wallpaper = Palette(
        isDark = true, background = Color(0xFF101418), surface1 = Color(0xFF1C2024), divider = Color(0xFF42474E),
        onBackground = Color(0xFFE0E2E8), onMuted = Color(0xFFC2C7CF), accent = Color(0xFF9ECAFF),
        onAccent = Color(0xFF003258), warn = Color(0xFFFFB84D), error = Color(0xFFFFB4AB),
    )

    @Test fun `the fixed choices ignore the phone setting and the wallpaper`() {
        for (dark in listOf(true, false)) {
            assertSame(AmoledPalette, paletteFor(ThemeChoice.AMOLED, dark, wallpaper))
            assertSame(MidnightPalette, paletteFor(ThemeChoice.MIDNIGHT, dark, wallpaper))
        }
    }

    @Test fun `only the material you choices use the wallpaper`() {
        for (dark in listOf(true, false)) {
            assertEquals(null, wallpaperIsDark(ThemeChoice.AMOLED, dark))
            assertEquals(null, wallpaperIsDark(ThemeChoice.MIDNIGHT, dark))
        }
    }

    @Test fun `material you dark and light ignore the phone setting`() {
        for (dark in listOf(true, false)) {
            assertEquals(true, wallpaperIsDark(ThemeChoice.MATERIAL_YOU_DARK, dark))
            assertEquals(false, wallpaperIsDark(ThemeChoice.MATERIAL_YOU_LIGHT, dark))
        }
    }

    @Test fun `material you follow system is dark exactly when the phone is`() {
        assertEquals(true, wallpaperIsDark(ThemeChoice.MATERIAL_YOU_SYSTEM, systemDark = true))
        assertEquals(false, wallpaperIsDark(ThemeChoice.MATERIAL_YOU_SYSTEM, systemDark = false))
    }

    @Test fun `the material you choices use the wallpaper palette when there is one`() {
        for (choice in listOf(ThemeChoice.MATERIAL_YOU_DARK, ThemeChoice.MATERIAL_YOU_LIGHT, ThemeChoice.MATERIAL_YOU_SYSTEM)) {
            assertSame(choice.name, wallpaper, paletteFor(choice, systemDark = true, wallpaper = wallpaper))
        }
    }

    @Test fun `material you without wallpaper colours falls back to grey dark or light`() {
        assertSame(DarkPalette, paletteFor(ThemeChoice.MATERIAL_YOU_DARK, systemDark = false, wallpaper = null))
        assertSame(LightPalette, paletteFor(ThemeChoice.MATERIAL_YOU_LIGHT, systemDark = true, wallpaper = null))
        assertSame(DarkPalette, paletteFor(ThemeChoice.MATERIAL_YOU_SYSTEM, systemDark = true, wallpaper = null))
        assertSame(LightPalette, paletteFor(ThemeChoice.MATERIAL_YOU_SYSTEM, systemDark = false, wallpaper = null))
    }

    @Test fun `the picker offers amoled midnight and three material you themes`() {
        assertEquals(
            listOf("AMOLED", "MIDNIGHT", "MATERIAL_YOU_DARK", "MATERIAL_YOU_LIGHT", "MATERIAL_YOU_SYSTEM"),
            ThemeChoice.entries.map { it.name },
        )
    }

    @Test fun `the default is the midnight theme with a green accent`() {
        val d = com.ei.ownplayer.data.settings.Settings()
        assertEquals(ThemeChoice.MIDNIGHT, d.themeChoice)
        assertEquals(AccentChoice.GREEN, d.accentChoice)
    }

    @Test fun `the default look keeps the contrast the other dark themes are held to`() {
        // Midnight with the green accent is what a new install shows, so it gets the same 7:1 check as Dark and Light.
        val p = MidnightPalette.withAccent(AccentChoice.GREEN)
        for ((surfaceName, surface) in listOf("page" to p.background, "card" to p.surface1)) {
            assertTrue("accent on $surfaceName", contrast(p.accent, surface) >= 7.0)
            assertTrue("text on $surfaceName", contrast(p.onBackground, surface) >= 7.0)
            assertTrue("muted text on $surfaceName", contrast(p.onMuted, surface) >= 7.0)
        }
        assertTrue("text on accent", contrast(p.onAccent, p.accent) >= 7.0)
    }

    private fun contrast(a: Color, b: Color): Double {
        val hi = maxOf(a.luminance(), b.luminance()).toDouble()
        val lo = minOf(a.luminance(), b.luminance()).toDouble()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertReadable(name: String, p: Palette, floor: Double) {
        for ((surfaceName, surface) in listOf("page" to p.background, "card" to p.surface1)) {
            assertTrue("$name text on $surfaceName", contrast(p.onBackground, surface) >= floor)
            assertTrue("$name muted text on $surfaceName", contrast(p.onMuted, surface) >= floor)
            assertTrue("$name accent on $surfaceName", contrast(p.accent, surface) >= floor)
            assertTrue("$name error on $surfaceName", contrast(p.error, surface) >= floor)
        }
        assertTrue("$name text on accent", contrast(p.onAccent, p.accent) >= floor)
    }

    /** CLAUDE.md §7.3 asks for 7:1 text on the page and on cards; the new Dark and Light palettes are held to it. */
    @Test fun `the dark and light palettes meet 7 to 1 on the page and on cards`() {
        assertReadable("dark", DarkPalette, 7.0)
        assertReadable("midnight", MidnightPalette, 7.0)
        assertReadable("light", LightPalette, 7.0)
    }

    /**
     * The original AMOLED palette is fixed by CLAUDE.md §7.1 and is kept exactly. Measured, it is just under 7:1 in three
     * places (error red on black 6.94, accent on a card 6.79, muted text on a card 6.91), so it is held to the ordinary
     * 4.5:1 minimum here; closing that gap would change the look and is a separate decision.
     */
    @Test fun `the original amoled palette meets the ordinary 4 point 5 to 1 minimum`() {
        assertReadable("amoled", AmoledPalette, 4.5)
    }

    @Test fun `light palettes are marked light and dark ones dark`() {
        assertTrue(AmoledPalette.isDark)
        assertTrue(DarkPalette.isDark)
        assertTrue(MidnightPalette.isDark)
        assertTrue(!LightPalette.isDark)
    }

    @Test fun `the default accent leaves the palette alone`() {
        for (p in listOf(AmoledPalette, DarkPalette, MidnightPalette, LightPalette)) {
            assertSame(p, p.withAccent(AccentChoice.DEFAULT))
        }
        assertEquals(null, accentColors(AccentChoice.DEFAULT, isDark = true))
    }

    @Test fun `a chosen accent replaces only the accent and the text on it`() {
        val p = DarkPalette.withAccent(AccentChoice.GREEN)
        assertEquals(DarkPalette.copy(accent = p.accent, onAccent = p.onAccent), p)
        assertTrue(p.accent != DarkPalette.accent)
    }

    @Test fun `dark palettes get the lighter accent and light palettes the darker one`() {
        for (choice in AccentChoice.entries.filter { it != AccentChoice.DEFAULT }) {
            val onDark = accentColors(choice, isDark = true)!!.first
            val onLight = accentColors(choice, isDark = false)!!.first
            assertTrue("$choice", onDark.luminance() > onLight.luminance())
        }
    }

    /** Every accent, on every fixed palette's page and card, and the text on the accent, meets 7:1 (CLAUDE.md §7.3). */
    @Test fun `every accent meets 7 to 1 on every fixed palette`() {
        val palettes = listOf("dark" to DarkPalette, "midnight" to MidnightPalette, "light" to LightPalette)
        for ((name, base) in palettes) {
            for (choice in AccentChoice.entries.filter { it != AccentChoice.DEFAULT }) {
                val p = base.withAccent(choice)
                assertTrue("$name $choice on page", contrast(p.accent, p.background) >= 7.0)
                assertTrue("$name $choice on card", contrast(p.accent, p.surface1) >= 7.0)
                assertTrue("$name $choice text on accent", contrast(p.onAccent, p.accent) >= 7.0)
            }
        }
    }

    /** The AMOLED palette is held to 4.5:1 elsewhere (see above); the accents on it must at least meet that. */
    @Test fun `every accent meets 4 point 5 to 1 on the amoled palette`() {
        for (choice in AccentChoice.entries.filter { it != AccentChoice.DEFAULT }) {
            val p = AmoledPalette.withAccent(choice)
            assertTrue("$choice on page", contrast(p.accent, p.background) >= 4.5)
            assertTrue("$choice on card", contrast(p.accent, p.surface1) >= 4.5)
            assertTrue("$choice text on accent", contrast(p.onAccent, p.accent) >= 4.5)
        }
    }
}
