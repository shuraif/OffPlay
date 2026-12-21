package com.ei.ownplayer.feature.library.search

import androidx.compose.runtime.Immutable
import com.ei.ownplayer.domain.model.VideoItem

@Immutable
data class SearchUiState(
    val query: String = "",
    val results: List<VideoItem> = emptyList(),
    val newIds: Set<Long> = emptySet(),
    val selectionBarHintSeen: Boolean = true,
)

sealed interface SearchAction {
    data class QueryChanged(val query: String) : SearchAction
    data object SelectionBarHintSeen : SearchAction
}
