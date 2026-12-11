package dev.blackout.player.feature.player.gesture

/** Allows at most one live seek per [minIntervalMs] while scrubbing (CLAUDE.md §5.2.4: one `seekTo` per 100 ms). */
class SeekThrottle(private val minIntervalMs: Long = 100L) {
    private var lastMs = Long.MIN_VALUE

    fun shouldSeek(nowMs: Long): Boolean {
        if (lastMs != Long.MIN_VALUE && nowMs - lastMs < minIntervalMs) return false
        lastMs = nowMs
        return true
    }

    fun reset() {
        lastMs = Long.MIN_VALUE
    }
}
