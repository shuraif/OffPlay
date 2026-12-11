package dev.blackout.player.feature.player.gesture

import android.app.Activity
import android.provider.Settings
import android.view.WindowManager
import kotlin.math.roundToInt

/**
 * Window-level brightness (CLAUDE.md §5.2.2). Writes `window.attributes.screenBrightness` only; it never
 * touches `Settings.System`, so no `WRITE_SETTINGS` permission is needed.
 */
class BrightnessController(private val activity: Activity) {
    private val window get() = activity.window

    /** Current brightness 0..1: the window's own value, or the system setting when the window follows the system. */
    fun current(): Float {
        val windowValue = window.attributes.screenBrightness
        if (windowValue != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) return windowValue.coerceIn(0f, 1f)
        val system = try {
            Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
        } catch (_: Settings.SettingNotFoundException) {
            SYSTEM_FALLBACK
        }
        return (system / MAX_SYSTEM_BRIGHTNESS).coerceIn(0f, 1f)
    }

    /** Applies [fraction]; the real value is floored so some panels do not switch off, the UI still shows 0%. */
    fun set(fraction: Float) {
        window.attributes = window.attributes.also { it.screenBrightness = BrightnessMath.windowValue(fraction) }
    }

    /** Hands brightness back to the system (§5.2.2: restore -1 on leaving the player). */
    fun restoreSystem() {
        window.attributes = window.attributes.also {
            it.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }

    private companion object {
        const val MAX_SYSTEM_BRIGHTNESS = 255f
        const val SYSTEM_FALLBACK = 128
    }
}

object BrightnessMath {
    const val MIN_WINDOW_VALUE = 0.01f

    fun windowValue(fraction: Float): Float = fraction.coerceIn(0f, 1f).coerceAtLeast(MIN_WINDOW_VALUE)

    fun percent(fraction: Float): Int = (fraction.coerceIn(0f, 1f) * 100).roundToInt()
}
