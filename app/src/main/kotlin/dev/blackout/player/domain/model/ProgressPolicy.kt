package dev.blackout.player.domain.model

import kotlin.math.abs

/** Pure persistence rules from CLAUDE.md §5.5. */
object ProgressPolicy {
    const val MIN_DURATION_MS = 10_000L
    const val MIN_DELTA_MS = 1_000L
    const val WATCHED_FRACTION = 0.95

    data class Update(val positionMs: Long, val watched: Boolean)

    /**
     * @return the row values to write, or `null` when nothing should be persisted
     * (clip shorter than 10 s, or position moved < 1 s since the stored one).
     */
    fun next(
        previousPositionMs: Long?,
        previouslyWatched: Boolean,
        positionMs: Long,
        durationMs: Long,
        ended: Boolean,
    ): Update? {
        if (durationMs < MIN_DURATION_MS) return null
        if (ended || positionMs >= durationMs * WATCHED_FRACTION) {
            // Watched: restart next time, but remember it was watched.
            return Update(positionMs = 0L, watched = true)
        }
        val position = positionMs.coerceIn(0L, durationMs)
        if (previousPositionMs != null && abs(position - previousPositionMs) < MIN_DELTA_MS) return null
        return Update(position, previouslyWatched)
    }
}
