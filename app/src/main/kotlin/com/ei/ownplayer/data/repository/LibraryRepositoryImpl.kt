package com.ei.ownplayer.data.repository

import com.ei.ownplayer.data.db.PlaybackProgressEntity
import com.ei.ownplayer.data.db.ProgressDao
import com.ei.ownplayer.data.media.MediaStoreDataSource
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.repository.LibraryRepository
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
