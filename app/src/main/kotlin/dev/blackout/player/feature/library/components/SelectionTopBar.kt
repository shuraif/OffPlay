package dev.blackout.player.feature.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.blackout.player.R
import dev.blackout.player.ui.components.BlackDropdownMenu
import dev.blackout.player.ui.components.BlackMenuItem
import dev.blackout.player.ui.theme.OnBlack

/** Contextual top bar while selecting: close, `N selected`, select all, share, delete and a menu (§5.1.4). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    onAction: (VideoActionsAction) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    TopAppBar(
        navigationIcon = {
            IconButton(onClick = { onAction(VideoActionsAction.ClearSelection) }) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear_selection))
            }
        },
        title = { Text(pluralStringResource(R.plurals.selected_count, count, count)) },
        actions = {
            if (!allSelected) {
                IconButton(onClick = { onAction(VideoActionsAction.SelectAll) }) {
                    Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.action_select_all))
                }
            }
            IconButton(onClick = { onAction(VideoActionsAction.Share) }) {
                Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.action_share))
            }
            IconButton(onClick = { onAction(VideoActionsAction.Delete) }) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete))
            }
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.player_more))
            }
            BlackDropdownMenu(expanded = menu, onDismiss = { menu = false }) {
                fun run(action: VideoActionsAction) {
                    menu = false
                    onAction(action)
                }
                BlackMenuItem(stringResource(R.string.action_mark_watched), onClick = { run(VideoActionsAction.MarkWatched(true)) })
                BlackMenuItem(stringResource(R.string.action_mark_unwatched), onClick = { run(VideoActionsAction.MarkWatched(false)) })
                // Info and rename are about one file.
                BlackMenuItem(stringResource(R.string.action_view_info), onClick = { run(VideoActionsAction.ShowInfo) }, enabled = count == 1)
                BlackMenuItem(stringResource(R.string.action_rename), onClick = { run(VideoActionsAction.StartRename) }, enabled = count == 1)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Black,
            scrolledContainerColor = Color.Black,
            titleContentColor = OnBlack,
            navigationIconContentColor = OnBlack,
            actionIconContentColor = OnBlack,
        ),
    )
}
