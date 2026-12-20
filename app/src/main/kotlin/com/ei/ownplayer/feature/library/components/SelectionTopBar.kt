package com.ei.ownplayer.feature.library.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Deselect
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
 * Contextual top bar while selecting: close, `N selected` and a select-all / deselect-all toggle (§5.1.4). The actions on the selection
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
            // One button that flips: select all, and once everything is selected, deselect all (which also
            // leaves selection mode, since the mode is "something is selected"). It must never disappear.
            IconButton(onClick = { onAction(if (allSelected) VideoActionsAction.ClearSelection else VideoActionsAction.SelectAll) }) {
                Icon(
                    imageVector = if (allSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
                    contentDescription = stringResource(if (allSelected) R.string.action_deselect_all else R.string.action_select_all),
                )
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
