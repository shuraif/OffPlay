package com.ei.ownplayer.feature.library.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.ei.ownplayer.core.common.Clock
import com.ei.ownplayer.data.media.MediaFileActions
import com.ei.ownplayer.feature.library.components.VideoActionsController
import com.ei.ownplayer.data.settings.SettingsRepository
import com.ei.ownplayer.domain.model.NewVideoPolicy
import com.ei.ownplayer.domain.repository.ProgressRepository
import com.ei.ownplayer.domain.usecase.ObserveLibraryUseCase
import com.ei.ownplayer.domain.usecase.SearchVideosUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeLibrary: ObserveLibraryUseCase,
    private val searchVideos: SearchVideosUseCase,
    private val settings: SettingsRepository,
    private val clock: Clock,
    fileActions: MediaFileActions,
    progress: ProgressRepository,
) : ViewModel() {

    private val query = savedStateHandle.getStateFlow(KEY_QUERY, "")

    /** The whole library, shared with [state] so Copy / Move can list every folder. */
    private val library = observeLibrary().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val state: StateFlow<SearchUiState> =
        combine(library, settings.settings, query) { all, prefs, q ->
            val results = searchVideos(all, q)
            val now = clock.nowSec()
            SearchUiState(
                query = q,
                results = results,
                newIds = results.filter { NewVideoPolicy.isNew(it, now, prefs.newBadgeDays) }.map { it.id }.toSet(),
                selectionBarHintSeen = prefs.selectionBarHintSeen,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    /** Multi-select: share, delete, mark watched/unwatched, view info, rename, copy, move (§5.1.4). */
    val actions = VideoActionsController(
        scope = viewModelScope,
        files = fileActions,
        progress = progress,
        visibleVideos = { state.value.results },
        allVideos = { library.value },
    )

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.QueryChanged -> savedStateHandle[KEY_QUERY] = action.query
            SearchAction.SelectionBarHintSeen -> viewModelScope.launch { settings.setSelectionBarHintSeen(true) }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
    }
}
