package dev.blackout.player.ui.theme

import android.graphics.drawable.ColorDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import dev.blackout.player.core.common.findActivity

/**
 * Makes the window match [palette]: the status and navigation bar icons are dark on a light palette and light on a dark
 * one, and the window behind the app takes the palette's background so a rotation or a transition does not flash the
 * wrong colour. What was there before is put back when this leaves composition, so the player's black palette, nested
 * inside a light app theme, hands the window back when you leave the player.
 */
@Composable
fun WindowAppearance(palette: Palette) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(palette) {
        val window = view.context.findActivity()?.window
        if (window == null) return@DisposableEffect onDispose { }
        val controller = WindowCompat.getInsetsController(window, view)
        val previousStatus = controller.isAppearanceLightStatusBars
        val previousNavigation = controller.isAppearanceLightNavigationBars
        val previousBackground = window.decorView.background
        controller.isAppearanceLightStatusBars = !palette.isDark
        controller.isAppearanceLightNavigationBars = !palette.isDark
        window.setBackgroundDrawable(ColorDrawable(palette.background.toArgb()))
        FirstFrame.writeBackground(view.context, palette.background.toArgb())
        onDispose {
            controller.isAppearanceLightStatusBars = previousStatus
            controller.isAppearanceLightNavigationBars = previousNavigation
            if (previousBackground != null) window.setBackgroundDrawable(previousBackground)
        }
    }
}
