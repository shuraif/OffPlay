package com.ei.ownplayer.feature.library.search

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import com.ei.ownplayer.R
import com.ei.ownplayer.data.settings.LibraryViewMode
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.model.VideoSelection
import com.ei.ownplayer.feature.library.components.VideoActionsAction
import com.ei.ownplayer.feature.library.components.SelectionBottomBar
import com.ei.ownplayer.feature.library.components.SelectionTopBar
import com.ei.ownplayer.feature.library.components.VideoActionsHost
import com.ei.ownplayer.feature.library.components.VideoCollection
import com.ei.ownplayer.ui.components.BlackScaffold
import com.ei.ownplayer.ui.components.EmptyState
import com.ei.ownplayer.ui.theme.Black
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Surface1

@Composable
fun SearchRoute(
    onBack: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val actionsState by viewModel.actions.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val onSelection = viewModel.actions::onAction
    SearchScreen(state, viewModel::onAction, onBack, onPlay, snackbar, actionsState.selection, onSelection)
    VideoActionsHost(
        state = actionsState,
        visibleIds = remember(state.results) { state.results.map { it.id }.toSet() },
        effects = viewModel.actions.effects,
        snackbar = snackbar,
        onAction = onSelection,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    state: SearchUiState,
    onAction: (SearchAction) -> Unit,
    onBack: () -> Unit,
    onPlay: (VideoItem) -> Unit,
    snackbar: SnackbarHostState? = null,
    selection: VideoSelection = VideoSelection(),
    onSelection: (VideoActionsAction) -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    BlackScaffold(
        snackbarHostState = snackbar,
        bottomBar = {
            if (selection.isActive) {
                SelectionBottomBar(
                    count = selection.count,
                    allWatched = state.results.filter { it.id in selection.ids }.let { picked -> picked.isNotEmpty() && picked.all { it.watched } },
                    onAction = onSelection,
                )
            }
        },
        topBar = {
            if (selection.isActive) {
                SelectionTopBar(selection.count, selection.allSelected(state.results.map { it.id }), onSelection)
                return@BlackScaffold
            }
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                title = {
                    TextField(
                        value = state.query,
                        onValueChange = { onAction(SearchAction.QueryChanged(it)) },
                        placeholder = { Text(stringResource(R.string.search_hint), color = OnBlackMuted) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Surface1,
                            unfocusedContainerColor = Surface1,
                            focusedTextColor = OnBlack,
                            unfocusedTextColor = OnBlack,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                    )
                },
                actions = {
                    if (state.query.isNotEmpty()) {
                        IconButton(onClick = { onAction(SearchAction.QueryChanged("")) }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Black,
                    scrolledContainerColor = Black,
                    navigationIconContentColor = OnBlack,
                    actionIconContentColor = OnBlack,
                ),
            )
        },
    ) { padding ->
        when {
            state.query.isBlank() ->
                EmptyState(stringResource(R.string.empty_search_idle), Modifier.fillMaxSize())
            state.results.isEmpty() ->
                EmptyState(stringResource(R.string.empty_search_no_results), Modifier.fillMaxSize())
            else -> VideoCollection(
                videos = state.results,
                newIds = state.newIds,
                viewMode = LibraryViewMode.LIST,
                onVideoClick = { if (selection.isActive) onSelection(VideoActionsAction.Toggle(it)) else onPlay(it) },
                onVideoLongClick = { onSelection(VideoActionsAction.LongPress(it)) },
                selectedIds = selection.ids.takeIf { selection.isActive },
                contentPadding = padding,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
