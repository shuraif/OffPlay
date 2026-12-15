package dev.blackout.player.feature.library.videos

import androidx.compose.runtime.Immutable
import dev.blackout.player.data.settings.LibraryViewMode
import dev.blackout.player.domain.model.VideoItem
import dev.blackout.player.domain.model.VideoSort

@Immutable
data class FolderVideosUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val videos: List<VideoItem> = emptyList(),
    /** IDs of videos that currently carry the NEW badge. */
    val newIds: Set<Long> = emptySet(),
    val sort: VideoSort = VideoSort(),
    val viewMode: LibraryViewMode = LibraryViewMode.LIST,
)

sealed interface FolderVideosAction {
    data class SortChanged(val sort: VideoSort) : FolderVideosAction
    data object ToggleViewMode : FolderVideosAction
    data object Refresh : FolderVideosAction
}
