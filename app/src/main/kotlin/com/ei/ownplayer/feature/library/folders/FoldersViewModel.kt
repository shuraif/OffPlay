package com.ei.ownplayer.feature.library.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.ei.ownplayer.core.common.Clock
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.data.settings.SettingsRepository
import com.ei.ownplayer.domain.usecase.GetFoldersUseCase
import com.ei.ownplayer.domain.usecase.ObserveLibraryUseCase
import com.ei.ownplayer.domain.usecase.RefreshLibraryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FoldersViewModel @Inject constructor(
    observeLibrary: ObserveLibraryUseCase,
    private val refreshLibrary: RefreshLibraryUseCase,
    private val getFolders: GetFoldersUseCase,
    private val settings: SettingsRepository,
    private val clock: Clock,
) : ViewModel() {

    private val refreshing = MutableStateFlow(false)

    val state: StateFlow<FoldersUiState> =
        combine(observeLibrary(), settings.settings, refreshing) { videos, prefs, isRefreshing ->
            FoldersUiState(
                isLoading = false,
                isRefreshing = isRefreshing,
                folders = getFolders(videos, clock.nowSec(), prefs.newBadgeDays, prefs.folderSort),
                sort = prefs.folderSort,
                viewMode = prefs.folderViewMode,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FoldersUiState())

    fun onAction(action: FoldersAction) {
        when (action) {
            FoldersAction.Refresh -> viewModelScope.launch {
                refreshing.update { true }
                try {
                    refreshLibrary()
                } finally {
                    refreshing.update { false }
                }
            }
            is FoldersAction.SortChanged -> viewModelScope.launch { settings.setFolderSort(action.sort) }
            FoldersAction.ToggleViewMode -> viewModelScope.launch {
                val next = if (state.value.viewMode == LibraryViewMode.LIST) LibraryViewMode.GRID else LibraryViewMode.LIST
                settings.setFolderViewMode(next)
            }
        }
    }
}
