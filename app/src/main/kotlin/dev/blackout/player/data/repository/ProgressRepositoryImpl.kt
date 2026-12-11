package dev.blackout.player.data.repository

import dev.blackout.player.core.common.Clock
import dev.blackout.player.data.db.PlaybackProgressEntity
import dev.blackout.player.data.db.ProgressDao
import dev.blackout.player.domain.model.PlaybackProgress
import dev.blackout.player.domain.model.ProgressPolicy
import dev.blackout.player.domain.repository.ProgressRepository
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProgressRepositoryImpl @Inject constructor(
    private val dao: ProgressDao,
    private val clock: Clock,
) : ProgressRepository {

    /** Writes are read-modify-write; serialise them so ticks and transitions never interleave. */
    private val mutex = Mutex()

    override suspend fun get(mediaKey: String): PlaybackProgress? =
        dao.get(mediaKey)?.let { PlaybackProgress(it.positionMs, it.durationMs, it.watched) }

    override suspend fun markOpened(mediaKey: String, durationMs: Long) = mutex.withLock {
        val now = clock.nowSec()
        val existing = dao.get(mediaKey)
        dao.upsert(
            existing?.copy(lastPlayedAt = now, durationMs = maxOf(existing.durationMs, durationMs))
                ?: newEntity(mediaKey, durationMs, now),
        )
    }

    override suspend fun record(mediaKey: String, positionMs: Long, durationMs: Long, ended: Boolean) = mutex.withLock {
        val existing = dao.get(mediaKey)
        // The caller may not know the duration (e.g. an item that already left the player): reuse the stored one.
        val durationMs = if (durationMs > 0) durationMs else existing?.durationMs ?: 0L
        val update = ProgressPolicy.next(
            previousPositionMs = existing?.positionMs,
            previouslyWatched = existing?.watched ?: false,
            positionMs = positionMs,
            durationMs = durationMs,
            ended = ended,
        ) ?: return
        val now = clock.nowSec()
        val base = existing ?: newEntity(mediaKey, durationMs, now)
        dao.upsert(
            base.copy(
                positionMs = update.positionMs,
                durationMs = durationMs,
                watched = update.watched,
                lastPlayedAt = now,
            ),
        )
    }

    private fun newEntity(key: String, durationMs: Long, now: Long) = PlaybackProgressEntity(
        mediaKey = key, positionMs = 0L, durationMs = durationMs, watched = false,
        audioTrackId = null, subtitleTrackId = null, subtitleDelayMs = 0L,
        lastPlayedAt = now, firstOpenedAt = now,
    )
}
