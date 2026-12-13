package dev.blackout.player.feature.library.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.blackout.player.core.common.Clock
import dev.blackout.player.data.media.MediaFileActions
import dev.blackout.player.feature.library.components.VideoActionsController
import dev.blackout.player.data.settings.SettingsRepository
import dev.blackout.player.domain.model.NewVideoPolicy
import dev.blackout.player.domain.repository.ProgressRepository
import dev.blackout.player.domain.usecase.ObserveLibraryUseCase
import dev.blackout.player.domain.usecase.SearchVideosUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeLibrary: ObserveLibraryUseCase,
    private val searchVideos: SearchVideosUseCase,
    settings: SettingsRepository,
    private val clock: Clock,
    fileActions: MediaFileActions,
    progress: ProgressRepository,
) : ViewModel() {

    private val query = savedStateHandle.getStateFlow(KEY_QUERY, "")

    val state: StateFlow<SearchUiState> =
        combine(observeLibrary(), settings.settings, query) { all, prefs, q ->
            val results = searchVideos(all, q)
            val now = clock.nowSec()
            SearchUiState(
                query = q,
                results = results,
                newIds = results.filter { NewVideoPolicy.isNew(it, now, prefs.newBadgeDays) }.map { it.id }.toSet(),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    /** Multi-select: share, delete, mark watched/unwatched, view info, rename (§5.1.4). */
    val actions = VideoActionsController(viewModelScope, fileActions, progress) { state.value.results }

    fun onAction(action: SearchAction) {
        when (action) {
            is SearchAction.QueryChanged -> savedStateHandle[KEY_QUERY] = action.query
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
    }
}
