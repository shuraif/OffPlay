package dev.blackout.player.domain.repository

import dev.blackout.player.domain.model.VideoItem
import kotlinx.coroutines.flow.Flow

interface LibraryRepository {
    /** All playable videos, with Room progress joined in. Re-emits when MediaStore or progress changes. */
    fun observeVideos(): Flow<List<VideoItem>>

    /** Forces a MediaStore re-query (pull-to-refresh). */
    suspend fun refresh()
}
