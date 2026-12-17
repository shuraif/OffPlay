package com.ei.ownplayer.domain.usecase

import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke(): Flow<List<VideoItem>> = repository.observeVideos()
}
