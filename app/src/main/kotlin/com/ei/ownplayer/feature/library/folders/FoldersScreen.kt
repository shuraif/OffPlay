package com.ei.ownplayer.feature.library.folders

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ei.ownplayer.R
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.FolderSortField
import com.ei.ownplayer.feature.library.components.FolderGridCell
import com.ei.ownplayer.feature.library.components.FolderRow
import com.ei.ownplayer.feature.library.components.SortSheet
import com.ei.ownplayer.feature.library.components.ViewModeTransition
import com.ei.ownplayer.feature.library.components.labelRes
import com.ei.ownplayer.ui.components.BlackScaffold
import com.ei.ownplayer.ui.components.BlackTopBar
import com.ei.ownplayer.ui.components.EmptyState
import com.ei.ownplayer.ui.components.StateCrossfade

@Composable
fun FoldersRoute(
    onOpenFolder: (id: Long, name: String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: FoldersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    FoldersScreen(state, viewModel::onAction, onOpenFolder, onOpenSearch, onOpenSettings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoldersScreen(
    state: FoldersUiState,
    onAction: (FoldersAction) -> Unit,
    onOpenFolder: (id: Long, name: String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var showSort by rememberSaveable { mutableStateOf(false) }
    val isGrid = state.viewMode == LibraryViewMode.GRID

    BlackScaffold(
        topBar = {
            BlackTopBar(title = stringResource(R.string.app_name), actions = {
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search))
                }
                IconButton(onClick = { onAction(FoldersAction.ToggleViewMode) }) {
                    Icon(
                        imageVector = if (isGrid) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = stringResource(if (isGrid) R.string.action_view_list else R.string.action_view_grid),
                    )
                }
                IconButton(onClick = { showSort = true }) {
                    Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = stringResource(R.string.action_sort))
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.action_settings))
                }
            })
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { onAction(FoldersAction.Refresh) },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            StateCrossfade(state = !state.isLoading && state.folders.isEmpty(), modifier = Modifier.fillMaxSize()) { empty ->
            if (empty) {
                EmptyState(stringResource(R.string.empty_folders))
            } else {
                ViewModeTransition(state.viewMode, Modifier.fillMaxSize()) { mode ->
                    if (mode == LibraryViewMode.GRID) {
                        LazyVerticalGrid(columns = FolderGridColumns, modifier = Modifier.fillMaxSize()) {
                            gridItems(state.folders, key = { it.id }, contentType = { "folder" }) { folder ->
                                FolderGridCell(folder, onClick = { onOpenFolder(folder.id, folder.name) }, modifier = Modifier.animateItem())
                            }
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(state.folders, key = { it.id }, contentType = { "folder" }) { folder ->
                                FolderRow(folder, onClick = { onOpenFolder(folder.id, folder.name) }, modifier = Modifier.animateItem())
                            }
                        }
                    }
                }
            }
            }
        }
    }

    if (showSort) {
        SortSheet(
            fields = FolderSortField.entries,
            selected = state.sort.field,
            direction = state.sort.direction,
            label = { stringResource(it.labelRes()) },
            defaultDirection = { it.defaultDirection },
            onSelect = { field, direction ->
                onAction(FoldersAction.SortChanged(FolderSort(field, direction)))
                showSort = false
            },
            onDismiss = { showSort = false },
        )
    }
}

/**
 * Three columns on a phone in portrait, whatever its width: an adaptive 140 dp minimum gave two on phones narrower than
 * 420 dp (most of them) and three only on wide ones. Wider windows (landscape, tablets, an unfolded foldable) still get
 * more columns, each at least [FOLDER_CELL_MIN] wide, so cells never get cramped there.
 */
private val FolderGridColumns = object : GridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): List<Int> {
        val minCell = FOLDER_CELL_MIN.roundToPx()
        val count = maxOf(PHONE_COLUMNS, (availableSize + spacing) / (minCell + spacing))
        val cell = (availableSize - spacing * (count - 1)) / count
        val extra = (availableSize - spacing * (count - 1)) % count
        return List(count) { i -> cell + if (i < extra) 1 else 0 }
    }
}

private const val PHONE_COLUMNS = 3
private val FOLDER_CELL_MIN = 140.dp
