package dev.blackout.player.core.common

import java.util.Locale

object SizeFormat {
    private val units = arrayOf("B", "KB", "MB", "GB", "TB")

    /** Human readable size using 1024 steps, e.g. `1.4 GB`. */
    fun bytes(bytes: Long, locale: Locale = Locale.getDefault()): String {
        if (bytes < 1024L) return "$bytes B"
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        val pattern = if (value >= 100 || unit == 0) "%.0f %s" else "%.1f %s"
        return String.format(locale, pattern, value, units[unit])
    }
}
