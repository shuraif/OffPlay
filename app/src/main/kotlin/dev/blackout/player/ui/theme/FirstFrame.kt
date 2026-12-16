package dev.blackout.player.ui.theme

import android.content.Context

/**
 * The window colour from the last palette this device showed, so the first frame after launch uses the right colour
 * instead of black. It is a convenience for the first frame only: the saved choice in DataStore stays the source of
 * truth, and a missing or unreadable value just means the window starts black, as before.
 */
object FirstFrame {
    private const val PREFS = "first_frame"
    private const val KEY_BACKGROUND = "window_background"

    fun readBackground(context: Context): Int? = try {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_BACKGROUND)) prefs.getInt(KEY_BACKGROUND, 0) else null
    } catch (_: RuntimeException) {
        null
    }

    fun writeBackground(context: Context, argb: Int) {
        try {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_BACKGROUND, argb).apply()
        } catch (_: RuntimeException) {
            // Losing the cache only means the next first frame starts black, as it did before.
        }
    }
}
