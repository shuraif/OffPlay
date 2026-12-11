package dev.blackout.player.data.repository

import dev.blackout.player.data.db.PlaybackProgressEntity
import dev.blackout.player.data.db.ProgressDao
import dev.blackout.player.data.media.MediaStoreDataSource
import dev.blackout.player.domain.model.VideoItem
import dev.blackout.player.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/** Joins MediaStore rows with Room progress in memory. `VideoItem` is never stored in Room. */
@Singleton
class LibraryRepositoryImpl @Inject constructor(
    private val mediaStore: MediaStoreDataSource,
    private val progressDao: ProgressDao,
) : LibraryRepository {

    override fun observeVideos(): Flow<List<VideoItem>> =
        combine(mediaStore.observeVideos(), progressDao.observeAll()) { videos, progress ->
            val byKey = progress.associateBy { it.mediaKey }
            videos.map { video -> video.withProgress(byKey[PlaybackProgressEntity.keyForMediaStoreId(video.id)]) }
        }

    override suspend fun refresh() = mediaStore.refresh()
}

internal fun VideoItem.withProgress(entity: PlaybackProgressEntity?): VideoItem =
    if (entity == null) {
        this
    } else {
        copy(
            progressMs = entity.positionMs,
            watched = entity.watched,
            everPlayed = true,
            lastPlayedAt = entity.lastPlayedAt,
        )
    }
