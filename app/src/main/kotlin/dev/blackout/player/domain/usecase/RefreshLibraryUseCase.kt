package dev.blackout.player.domain.usecase

import dev.blackout.player.domain.repository.LibraryRepository
import javax.inject.Inject

class RefreshLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke() = repository.refresh()
}
