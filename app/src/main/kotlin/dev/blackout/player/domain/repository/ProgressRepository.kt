package dev.blackout.player.domain.repository

import dev.blackout.player.domain.model.PlaybackProgress
import dev.blackout.player.domain.model.TrackChoices

interface ProgressRepository {
    suspend fun get(mediaKey: String): PlaybackProgress?

    /** Records that a video was opened. Creates the row that clears its NEW badge; never moves the position. */
    suspend fun markOpened(mediaKey: String, durationMs: Long)

    suspend fun getChoices(mediaKey: String): TrackChoices?

    /**
     * Updates the audio/subtitle choice and subtitle delay for one video, without touching its position. [transform] runs on
     * the stored value, so a choice saved before the earlier ones were read never overwrites them.
     */
    suspend fun updateChoices(mediaKey: String, durationMs: Long, transform: (TrackChoices) -> TrackChoices)

    /**
     * Marks videos watched or unwatched ([entries] are `mediaKey` to duration). Either way the position resets to 0.
     * Marking watched also clears a NEW badge (it creates the row); unwatching a never-opened video changes nothing.
     */
    suspend fun setWatched(entries: List<Pair<String, Long>>, watched: Boolean)

    /** Forgets progress for videos that were deleted. */
    suspend fun delete(mediaKeys: List<String>)

    /** Persists position per CLAUDE.md §5.5 rules (see `ProgressPolicy`). */
    suspend fun record(mediaKey: String, positionMs: Long, durationMs: Long, ended: Boolean)
}
