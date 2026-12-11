package dev.blackout.player.domain.model

object ResumePolicy {
    const val MIN_RESUME_MS = 5_000L

    /** Returns the position to resume from, or `null` to start from the beginning. §5.5: 5 s < pos < 95%. */
    fun resumePosition(savedPositionMs: Long, durationMs: Long): Long? =
        if (durationMs > 0 &&
            savedPositionMs > MIN_RESUME_MS &&
            savedPositionMs < durationMs * ProgressPolicy.WATCHED_FRACTION
        ) {
            savedPositionMs
        } else {
            null
        }
}
