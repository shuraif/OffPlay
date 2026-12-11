package dev.blackout.player.domain.usecase

import dev.blackout.player.domain.model.VideoItem
import dev.blackout.player.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    operator fun invoke(): Flow<List<VideoItem>> = repository.observeVideos()
}
