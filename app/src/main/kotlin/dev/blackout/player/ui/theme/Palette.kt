package dev.blackout.player.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * One complete set of app colours. Every screen reads its colours through the tokens in `Color.kt`, which return the
 * active palette's value, so a new look is a new [Palette] and nothing else. [isDark] picks the Material base scheme
 * and the system-bar icon colour.
 */
@Immutable
data class Palette(
    val isDark: Boolean,
    /** Window, scaffold and top-bar fill. */
    val background: Color,
    /** Cards, panels, dialogs, pills and text fields. */
    val surface1: Color,
    /** Dividers, outlines and progress tracks. */
    val divider: Color,
    /** Primary text and icons. */
    val onBackground: Color,
    /** Secondary text. */
    val onMuted: Color,
    val accent: Color,
    /** Text and icons drawn on top of [accent]. */
    val onAccent: Color,
    val warn: Color,
    val error: Color,
)

/** True AMOLED black, the original and default look (CLAUDE.md §7.1). */
val AmoledPalette = Palette(
    isDark = true,
    background = Color(0xFF000000),
    surface1 = Color(0xFF0D0D0D),
    divider = Color(0xFF1F1F1F),
    onBackground = Color(0xFFF2F2F2),
    onMuted = Color(0xFF9A9A9A),
    accent = Color(0xFF3D9BFF),
    onAccent = Color(0xFF000000),
    warn = Color(0xFFFFB020),
    error = Color(0xFFFF5C5C),
)

/** Dark grey surfaces instead of pure black, for people who find pure black too harsh. Text meets 7:1 on both surfaces. */
val DarkPalette = Palette(
    isDark = true,
    background = Color(0xFF121212),
    surface1 = Color(0xFF1E1E1E),
    divider = Color(0xFF2E2E2E),
    onBackground = Color(0xFFECECEC),
    onMuted = Color(0xFFB4B4B4),
    accent = Color(0xFF6EB4FF),
    onAccent = Color(0xFF00162E),
    warn = Color(0xFFFFB84D),
    error = Color(0xFFFF8A8A),
)

/** Deep navy surfaces with cool blue-grey text, a dark theme with more colour than plain dark grey. Text meets 7:1. */
val MidnightPalette = Palette(
    isDark = true,
    background = Color(0xFF0B1220),
    surface1 = Color(0xFF131C2E),
    divider = Color(0xFF24324A),
    onBackground = Color(0xFFE8EEF9),
    onMuted = Color(0xFFAEBBD3),
    accent = Color(0xFF7DB4FF),
    onAccent = Color(0xFF00152E),
    warn = Color(0xFFFFB84D),
    error = Color(0xFFFF8A8A),
)

/** White and light grey. A darker blue accent than the dark themes, so text on it meets 7:1 against white and the cards. */
val LightPalette = Palette(
    isDark = false,
    background = Color(0xFFFFFFFF),
    surface1 = Color(0xFFF1F3F6),
    divider = Color(0xFFD5DAE1),
    onBackground = Color(0xFF15181C),
    onMuted = Color(0xFF4A5058),
    accent = Color(0xFF0A4DA8),
    onAccent = Color(0xFFFFFFFF),
    warn = Color(0xFF7A3F00),
    error = Color(0xFF9C1F18),
)

val LocalPalette = staticCompositionLocalOf { AmoledPalette }
