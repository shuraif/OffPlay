package dev.blackout.player.ui.theme

import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import dev.blackout.player.data.settings.AccentChoice
import dev.blackout.player.data.settings.ThemeChoice

/**
 * Whether a wallpaper (Material You) choice is dark, or null for the choices that do not use the wallpaper. The
 * follow-system choice is dark exactly when the phone is. Pure, so it is unit-tested without Compose.
 */
fun wallpaperIsDark(choice: ThemeChoice, systemDark: Boolean): Boolean? = when (choice) {
    ThemeChoice.AMOLED, ThemeChoice.MIDNIGHT -> null
    ThemeChoice.MATERIAL_YOU_DARK -> true
    ThemeChoice.MATERIAL_YOU_LIGHT -> false
    ThemeChoice.MATERIAL_YOU_SYSTEM -> systemDark
}

/**
 * The palette for a saved [choice]. [wallpaper] is the Material You palette built for [wallpaperIsDark]; without it
 * (never on API 33+, which this app requires) the Material You choices fall back to the fixed grey Dark or light palette.
 */
fun paletteFor(choice: ThemeChoice, systemDark: Boolean, wallpaper: Palette?): Palette = when (choice) {
    ThemeChoice.AMOLED -> AmoledPalette
    ThemeChoice.MIDNIGHT -> MidnightPalette
    ThemeChoice.MATERIAL_YOU_DARK -> wallpaper ?: DarkPalette
    ThemeChoice.MATERIAL_YOU_LIGHT -> wallpaper ?: LightPalette
    ThemeChoice.MATERIAL_YOU_SYSTEM -> wallpaper ?: if (systemDark) DarkPalette else LightPalette
}

/**
 * Colours taken from the wallpaper (Material You), mapped onto the app's palette roles. Needs Android 12 or newer, so it
 * is always available here (minSdk 33). The surface and text roles come from the system scheme as it is, so contrast
 * is whatever Android guarantees for dynamic colour, and has not been checked against the 7:1 rule in §7.3.
 */
@Composable
fun wallpaperPalette(dark: Boolean): Palette? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    val s = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    return Palette(
        isDark = dark,
        background = s.surface,
        surface1 = s.surfaceContainer,
        divider = s.outlineVariant,
        onBackground = s.onSurface,
        onMuted = s.onSurfaceVariant,
        accent = s.primary,
        onAccent = s.onPrimary,
        warn = if (dark) Color(0xFFFFB84D) else Color(0xFF7A3F00),
        error = s.error,
    )
}

/**
 * The accent colour (and the colour of text on it) for [choice] on a dark or light palette, or null for
 * [AccentChoice.DEFAULT], which keeps the palette's own. Light palettes get darker variants so the accent keeps 7:1 on
 * white and on cards; dark palettes get lighter ones.
 */
fun accentColors(choice: AccentChoice, isDark: Boolean): Pair<Color, Color>? {
    if (choice == AccentChoice.DEFAULT) return null
    val white = Color(0xFFFFFFFF)
    return if (isDark) {
        when (choice) {
            AccentChoice.GREEN -> Color(0xFF5FD38D) to Color(0xFF00140A)
            AccentChoice.PURPLE -> Color(0xFFB79CFF) to Color(0xFF12062E)
            AccentChoice.ORANGE -> Color(0xFFFF9F5A) to Color(0xFF2B1000)
            AccentChoice.PINK -> Color(0xFFFF8FB8) to Color(0xFF2E0016)
            AccentChoice.TEAL -> Color(0xFF4DD6D0) to Color(0xFF00201F)
            AccentChoice.DEFAULT -> null
        }
    } else {
        when (choice) {
            AccentChoice.GREEN -> Color(0xFF085C31) to white
            AccentChoice.PURPLE -> Color(0xFF5B31B8) to white
            AccentChoice.ORANGE -> Color(0xFF7C3600) to white
            AccentChoice.PINK -> Color(0xFF92134A) to white
            AccentChoice.TEAL -> Color(0xFF00535D) to white
            AccentChoice.DEFAULT -> null
        }
    }
}

/** This palette with the chosen accent in place of its own; the same palette when the choice is [AccentChoice.DEFAULT]. */
fun Palette.withAccent(choice: AccentChoice): Palette {
    val (accent, onAccent) = accentColors(choice, isDark) ?: return this
    return copy(accent = accent, onAccent = onAccent)
}

/** The saved accent choice, for screens that build their own palette (the player, which is always black). */
val LocalAccentChoice = staticCompositionLocalOf { AccentChoice.DEFAULT }
