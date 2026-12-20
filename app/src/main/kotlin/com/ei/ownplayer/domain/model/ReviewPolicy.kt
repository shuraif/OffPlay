package com.ei.ownplayer.domain.model

/** Decides when a watched video counts toward the rating prompt (pure; no Android imports). */
object PlayCountPolicy {
    const val MIN_PLAYED_MS = 60_000L
    private const val MIN_ENDED_PLAYED_MS = 10_000L

    /**
     * A video counts once it has really been watched: [playedMs] of actual playing time (not its position, so
     * resuming at 40:00 and closing straight away counts for nothing) reaches a minute, or a short clip was played
     * to its end after a few seconds. A video is counted once per service run, by the caller.
     */
    fun counts(playedMs: Long, durationMs: Long, ended: Boolean): Boolean {
        if (playedMs >= MIN_PLAYED_MS) return true
        if (!ended) return false
        val needed = if (durationMs > 0) minOf(MIN_ENDED_PLAYED_MS, durationMs / 2) else MIN_ENDED_PLAYED_MS
        return playedMs >= needed
    }
}

/**
 * When to ask for a Play rating: after the 2nd watched video, then after the 10th. [handled] is how many of those
 * milestones were already dealt with; it is stored when a prompt is requested, whether or not Google showed it
 * (Google limits how often the dialog appears and never says whether it did).
 */
object ReviewPolicy {
    val MILESTONES = listOf(2, 10)

    fun isDue(completedPlaybacks: Int, handled: Int): Boolean =
        handled < MILESTONES.size && completedPlaybacks >= MILESTONES[handled]

    /** After asking, every milestone already reached is handled: a user who jumps from 1 to 12 is asked once, not twice. */
    fun handledAfterPrompt(completedPlaybacks: Int): Int = MILESTONES.count { it <= completedPlaybacks }
}
