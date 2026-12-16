package dev.blackout.player.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * The colour tokens used across the app. They are not constants: each returns the value from the active [Palette], so
 * they can only be read in composition. The names come from the original AMOLED palette (CLAUDE.md §7.1) and are kept
 * so call sites did not change; `Black` is the palette's background and `OnBlack` its primary text, whatever the theme.
 */
val Black: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.background
val Surface1: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.surface1
val Divider: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.divider
val OnBlack: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onBackground
val OnBlackMuted: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onMuted
val Accent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.accent
val OnAccent: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.onAccent
val Warn: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.warn
val ErrorRed: Color @Composable @ReadOnlyComposable get() = LocalPalette.current.error
