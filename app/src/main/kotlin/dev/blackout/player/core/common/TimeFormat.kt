package dev.blackout.player.core.common

import java.text.DateFormat
import java.util.Date
import java.util.Locale

object TimeFormat {
    /** `4:05` or `1:23:45`. Used for duration pills. */
    fun duration(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0) {
            String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.ROOT, "%d:%02d", m, s)
        }
    }

    /**
     * Time left, counting down: `−1:10`, `−1:02:03` (true minus sign). It rounds *up* to the next second, while the
     * elapsed time rounds down, so the two always add up to the length (`0:31` with `−0:59` in a 1:30 video). Nothing
     * left is shown without a sign (`0:00`), so the end of a video does not read as `−0:00`.
     */
    fun remaining(ms: Long): String {
        val left = ms.coerceAtLeast(0L)
        if (left == 0L) return duration(0L)
        return "\u2212" + duration((left + 999L) / 1000L * 1000L)
    }

    /** `+00:32` / `−01:10` (true minus sign) / `+1:02:03` for the seek-scrub delta. */
    fun signedDelta(ms: Long): String {
        val sign = if (ms < 0) "\u2212" else "+"
        val total = kotlin.math.abs(ms) / 1000L
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) {
            String.format(Locale.ROOT, "%s%d:%02d:%02d", sign, h, m, s)
        } else {
            String.format(Locale.ROOT, "%s%02d:%02d", sign, m, s)
        }
    }

    fun date(epochSec: Long, locale: Locale = Locale.getDefault()): String =
        DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(epochSec * 1000L))
}
