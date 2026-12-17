package com.ei.ownplayer.domain.usecase

import com.ei.ownplayer.domain.repository.LibraryRepository
import javax.inject.Inject

class RefreshLibraryUseCase @Inject constructor(private val repository: LibraryRepository) {
    suspend operator fun invoke() = repository.refresh()
}
