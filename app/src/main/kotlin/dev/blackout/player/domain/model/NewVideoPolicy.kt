package dev.blackout.player.domain.model

/**
 * NEW = added within the last N days AND never opened (no Room progress row). §5.1.3.
 * The badge clears per-video the first time it is opened because opening writes a progress row.
 */
object NewVideoPolicy {
    const val DEFAULT_WINDOW_DAYS = 7
    val ALLOWED_WINDOWS_DAYS = listOf(1, 3, 7, 30)
    private const val SECONDS_PER_DAY = 86_400L

    fun isNew(video: VideoItem, nowSec: Long, windowDays: Int): Boolean =
        !video.everPlayed && nowSec - video.dateAddedSec <= windowDays * SECONDS_PER_DAY
}
