package dev.blackout.player.domain.repository

import dev.blackout.player.domain.model.PlaybackProgress

interface ProgressRepository {
    suspend fun get(mediaKey: String): PlaybackProgress?

    /** Records that a video was opened. Creates the row that clears its NEW badge; never moves the position. */
    suspend fun markOpened(mediaKey: String, durationMs: Long)

    /** Persists position per CLAUDE.md §5.5 rules (see `ProgressPolicy`). */
    suspend fun record(mediaKey: String, positionMs: Long, durationMs: Long, ended: Boolean)
}
