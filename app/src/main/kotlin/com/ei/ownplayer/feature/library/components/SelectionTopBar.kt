package com.ei.ownplayer.feature.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.ei.ownplayer.R
import com.ei.ownplayer.ui.theme.Black
import com.ei.ownplayer.ui.theme.OnBlack

/**
 * Contextual top bar while selecting: close, `N selected` and select all (§5.1.4). The actions on the selection
 * live in [SelectionBottomBar], within thumb reach.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(
    count: Int,
    allSelected: Boolean,
    onAction: (VideoActionsAction) -> Unit,
) {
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
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Black,
            scrolledContainerColor = Black,
            titleContentColor = OnBlack,
            navigationIconContentColor = OnBlack,
            actionIconContentColor = OnBlack,
        ),
    )
}
