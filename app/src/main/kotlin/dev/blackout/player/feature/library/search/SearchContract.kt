package dev.blackout.player.feature.library.search

import androidx.compose.runtime.Immutable
import dev.blackout.player.domain.model.VideoItem

@Immutable
data class SearchUiState(
    val query: String = "",
    val results: List<VideoItem> = emptyList(),
    val newIds: Set<Long> = emptySet(),
)

sealed interface SearchAction {
    data class QueryChanged(val query: String) : SearchAction
}
