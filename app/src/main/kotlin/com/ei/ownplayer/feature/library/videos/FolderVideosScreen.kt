package com.ei.ownplayer.feature.library.videos

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ei.ownplayer.R
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.model.VideoSelection
import com.ei.ownplayer.domain.model.VideoSort
import com.ei.ownplayer.domain.model.VideoSortField
import com.ei.ownplayer.feature.library.components.SortSheet
import com.ei.ownplayer.feature.library.components.VideoActionsAction
import com.ei.ownplayer.feature.library.components.SelectionBarSlot
import com.ei.ownplayer.feature.library.components.SelectionBarState
import com.ei.ownplayer.feature.library.components.SelectionBottomBar
import com.ei.ownplayer.feature.library.components.SelectionTopBar
import com.ei.ownplayer.feature.library.components.VideoActionsHost
import com.ei.ownplayer.feature.library.components.VideoCollection
import com.ei.ownplayer.feature.library.components.labelRes
import com.ei.ownplayer.ui.components.BlackScaffold
import com.ei.ownplayer.ui.components.BlackTopBar
import com.ei.ownplayer.ui.components.EmptyState
import com.ei.ownplayer.ui.components.StateCrossfade
import com.ei.ownplayer.navigation.folderNameKey
import com.ei.ownplayer.navigation.sharedAcrossScreens

@Composable
fun FolderVideosRoute(
    onBack: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    viewModel: FolderVideosViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actionsState by viewModel.actions.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val onSelection = viewModel.actions::onAction
    FolderVideosScreen(
        title = viewModel.folderName,
        folderId = viewModel.folderId,
        state = state,
        selection = actionsState.selection,
        onAction = viewModel::onAction,
        onSelection = onSelection,
        onBack = onBack,
        onPlay = onPlay,
        snackbar = snackbar,
    )
    VideoActionsHost(
        state = actionsState,
        visibleIds = remember(state.videos) { state.videos.map { it.id }.toSet() },
        effects = viewModel.actions.effects,
        snackbar = snackbar,
        onAction = onSelection,
    )
}

@Composable
fun FolderVideosScreen(
    title: String,
    /** The folder's id, so its title can travel from the folders screen. `-1` (previews) shares nothing. */
    folderId: Long = -1L,
    state: FolderVideosUiState,
    onAction: (FolderVideosAction) -> Unit,
    onBack: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    snackbar: SnackbarHostState? = null,
    selection: VideoSelection = VideoSelection(),
    onSelection: (VideoActionsAction) -> Unit = {},
) {
    var showSort by rememberSaveable { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(state.query.isNotEmpty()) }
    val isGrid = state.viewMode == LibraryViewMode.GRID

    BlackScaffold(
        snackbarHostState = snackbar,
        bottomBar = {
            SelectionBarSlot(
                if (selection.isActive) {
                    SelectionBarState(
                        count = selection.count,
                        allWatched = state.videos.filter { it.id in selection.ids }.let { picked -> picked.isNotEmpty() && picked.all { it.watched } },
                    )
                } else {
                    null
                },
            ) { bar ->
                SelectionBottomBar(
                    count = bar.count,
                    allWatched = bar.allWatched,
                    onAction = onSelection,
                    hintSeen = state.selectionBarHintSeen,
                    onHintDismissed = { onAction(FolderVideosAction.SelectionBarHintSeen) },
                )
            }
        },
        topBar = {
            val bar = when {
                selection.isActive -> FolderTopBar.SELECTION
                searching -> FolderTopBar.SEARCH
                else -> FolderTopBar.TITLE
            }
            // The three top bars fade into one another (selecting, searching, the normal title bar) instead of swapping in one frame.
            StateCrossfade(state = bar) { shown ->
                when (shown) {
                    FolderTopBar.SELECTION ->
                        SelectionTopBar(selection.count, selection.allSelected(state.videos.map { it.id }), onSelection)
                    FolderTopBar.SEARCH -> FolderSearchBar(
                        query = state.query,
                        onQueryChange = { onAction(FolderVideosAction.QueryChanged(it)) },
                        onClose = {
                            // Closing the field also drops the filter, so the folder is never left silently filtered.
                            onAction(FolderVideosAction.QueryChanged(""))
                            searching = false
                        },
                    )
                    FolderTopBar.TITLE -> BlackTopBar(title = title, onBack = onBack, titleModifier = Modifier.sharedAcrossScreens(folderNameKey(folderId)), actions = {
                        IconButton(onClick = { searching = true }) {
                            Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search))
                        }
                        IconButton(onClick = { onAction(FolderVideosAction.ToggleViewMode) }) {
                            Icon(
                                imageVector = if (isGrid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                                contentDescription = stringResource(if (isGrid) R.string.action_view_list else R.string.action_view_grid),
                            )
                        }
                        IconButton(onClick = { showSort = true }) {
                            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.action_sort))
                        }
                    })
                }
            }
        },
    ) { padding ->
        // Pull down to re-scan the library, like the folders screen (§5.1.3).
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onAction(FolderVideosAction.Refresh) },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            StateCrossfade(state = !state.isLoading && state.videos.isEmpty(), modifier = Modifier.fillMaxSize()) { empty ->
            if (empty) {
                val filtered = state.query.isNotBlank()
                EmptyState(
                    stringResource(if (filtered) R.string.empty_search_no_results else R.string.empty_folder_videos),
                    Modifier.fillMaxSize(),
                )
            } else {
                VideoCollection(
                    videos = state.videos,
                    newIds = state.newIds,
                    viewMode = state.viewMode,
                    // While selecting, a tap toggles instead of playing.
                    onVideoClick = { if (selection.isActive) onSelection(VideoActionsAction.Toggle(it)) else onPlay(it) },
                    onVideoLongClick = { onSelection(VideoActionsAction.LongPress(it)) },
                    selectedIds = selection.ids.takeIf { selection.isActive },
                    contentPadding = PaddingValues(),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            }
        }
    }

    if (showSort) {
        SortSheet(
            fields = VideoSortField.entries,
            selected = state.sort.field,
            direction = state.sort.direction,
            label = { stringResource(it.labelRes()) },
            defaultDirection = { it.defaultDirection },
            onSelect = { field, direction ->
                onAction(FolderVideosAction.SortChanged(VideoSort(field, direction)))
                showSort = false
            },
            onDismiss = { showSort = false },
        )
    }
}

/** Which top bar the folder-videos screen shows, named so the screen can fade between them. */
private enum class FolderTopBar { TITLE, SEARCH, SELECTION }
