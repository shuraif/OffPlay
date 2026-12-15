package dev.blackout.player.feature.library.videos

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.blackout.player.core.common.Clock
import dev.blackout.player.data.media.MediaFileActions
import dev.blackout.player.feature.library.components.VideoActionsController
import dev.blackout.player.data.settings.LibraryViewMode
import dev.blackout.player.data.settings.SettingsRepository
import dev.blackout.player.domain.model.NewVideoPolicy
import dev.blackout.player.domain.repository.ProgressRepository
import dev.blackout.player.domain.usecase.GetVideosInFolderUseCase
import dev.blackout.player.domain.usecase.ObserveLibraryUseCase
import dev.blackout.player.domain.usecase.RefreshLibraryUseCase
import dev.blackout.player.domain.usecase.SearchVideosUseCase
import dev.blackout.player.navigation.FolderVideosRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FolderVideosViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    observeLibrary: ObserveLibraryUseCase,
    private val getVideos: GetVideosInFolderUseCase,
    private val searchVideos: SearchVideosUseCase,
    private val refreshLibrary: RefreshLibraryUseCase,
    private val settings: SettingsRepository,
    private val clock: Clock,
    fileActions: MediaFileActions,
    progress: ProgressRepository,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<FolderVideosRoute>()
    val folderName: String = route.folderName

    private val refreshing = MutableStateFlow(false)

    /** Kept in the saved state so a typed filter survives rotation and process death. */
    private val query = savedStateHandle.getStateFlow(KEY_QUERY, "")

    val state: StateFlow<FolderVideosUiState> =
        combine(observeLibrary(), settings.settings, refreshing, query) { all, prefs, isRefreshing, q ->
            // The folder's own sort order stays; the filter only hides what does not match.
            val videos = searchVideos.filter(getVideos(all, route.folderId, prefs.videoSort), q)
            val now = clock.nowSec()
            FolderVideosUiState(
                isLoading = false,
                isRefreshing = isRefreshing,
                query = q,
                videos = videos,
                newIds = videos.filter { NewVideoPolicy.isNew(it, now, prefs.newBadgeDays) }.map { it.id }.toSet(),
                sort = prefs.videoSort,
                viewMode = prefs.libraryViewMode,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FolderVideosUiState())

    /** Multi-select: share, delete, mark watched/unwatched, view info, rename (§5.1.4). */
    val actions = VideoActionsController(viewModelScope, fileActions, progress) { state.value.videos }

    fun onAction(action: FolderVideosAction) {
        when (action) {
            is FolderVideosAction.SortChanged -> viewModelScope.launch { settings.setVideoSort(action.sort) }
            // Same as the folders screen: re-query MediaStore; the list updates through the library flow.
            FolderVideosAction.Refresh -> viewModelScope.launch {
                refreshing.update { true }
                try {
                    refreshLibrary()
                } finally {
                    refreshing.update { false }
                }
            }
            is FolderVideosAction.QueryChanged -> savedStateHandle[KEY_QUERY] = action.query
            FolderVideosAction.ToggleViewMode -> viewModelScope.launch {
                val next = if (state.value.viewMode == LibraryViewMode.LIST) LibraryViewMode.GRID else LibraryViewMode.LIST
                settings.setLibraryViewMode(next)
            }
        }
    }

    private companion object {
        const val KEY_QUERY = "query"
    }
}
