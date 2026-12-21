package com.ei.ownplayer.feature.library.videos

import androidx.compose.runtime.Immutable
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.model.VideoSort

@Immutable
data class FolderVideosUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** What is typed in the folder's search field; blank means no filter. */
    val query: String = "",
    val videos: List<VideoItem> = emptyList(),
    /** IDs of videos that currently carry the NEW badge. */
    val newIds: Set<Long> = emptySet(),
    val sort: VideoSort = VideoSort(),
    val viewMode: LibraryViewMode = LibraryViewMode.LIST,
    /** The selection bar's scroll hint has been dealt with (the user scrolled it once). */
    val selectionBarHintSeen: Boolean = true,
)

sealed interface FolderVideosAction {
    data class SortChanged(val sort: VideoSort) : FolderVideosAction
    data object ToggleViewMode : FolderVideosAction
    /** The user scrolled the selection bar, so its hint is not needed again. */
    data object SelectionBarHintSeen : FolderVideosAction
    data object Refresh : FolderVideosAction
    data class QueryChanged(val query: String) : FolderVideosAction
}
