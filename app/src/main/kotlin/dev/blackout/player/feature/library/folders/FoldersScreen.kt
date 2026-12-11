package dev.blackout.player.feature.library.folders

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.blackout.player.R
import dev.blackout.player.domain.model.FolderSort
import dev.blackout.player.domain.model.FolderSortField
import dev.blackout.player.feature.library.components.FolderRow
import dev.blackout.player.feature.library.components.SortSheet
import dev.blackout.player.feature.library.components.labelRes
import dev.blackout.player.ui.components.BlackScaffold
import dev.blackout.player.ui.components.BlackTopBar
import dev.blackout.player.ui.components.EmptyState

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

    BlackScaffold(
        topBar = {
            BlackTopBar(title = stringResource(R.string.app_name), actions = {
                IconButton(onClick = onOpenSearch) {
                    Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.action_search))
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
            if (!state.isLoading && state.folders.isEmpty()) {
                EmptyState(stringResource(R.string.empty_folders))
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    items(state.folders, key = { it.id }, contentType = { "folder" }) { folder ->
                        FolderRow(folder, onClick = { onOpenFolder(folder.id, folder.name) })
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
