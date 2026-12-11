package dev.blackout.player.feature.library.folders

import androidx.compose.runtime.Immutable
import dev.blackout.player.domain.model.FolderSort
import dev.blackout.player.domain.model.VideoFolder

@Immutable
data class FoldersUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val folders: List<VideoFolder> = emptyList(),
    val sort: FolderSort = FolderSort(),
)

sealed interface FoldersAction {
    data object Refresh : FoldersAction
    data class SortChanged(val sort: FolderSort) : FoldersAction
}
