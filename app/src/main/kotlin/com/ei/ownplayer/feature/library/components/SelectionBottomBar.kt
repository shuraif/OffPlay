package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.RemoveDone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ei.ownplayer.R
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.ErrorRed
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Surface1

/**
 * Actions on the selected videos, pinned to the bottom so a thumb reaches them (§5.1.4): Share, Delete, a watched
 * toggle, and View info / Rename, which are about one file and so are dimmed while several are selected.
 *
 * The watched button offers the opposite of what every selected video already is: "Mark as unwatched" only when
 * all of them are watched, "Mark as watched" otherwise.
 */
@Composable
fun SelectionBottomBar(
    count: Int,
    allWatched: Boolean,
    onAction: (VideoActionsAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val single = count == 1
    Column(modifier.fillMaxWidth().background(Surface1)) {
        HorizontalDivider(color = Divider, thickness = 1.dp)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BarAction(Icons.Filled.Share, R.string.action_share, onClick = { onAction(VideoActionsAction.Share) })
            BarAction(
                icon = if (allWatched) Icons.Filled.RemoveDone else Icons.Filled.DoneAll,
                label = if (allWatched) R.string.action_unwatched_short else R.string.action_watched_short,
                onClick = { onAction(VideoActionsAction.MarkWatched(!allWatched)) },
            )
            BarAction(Icons.Filled.Info, R.string.action_info_short, enabled = single, onClick = { onAction(VideoActionsAction.ShowInfo) })
            BarAction(Icons.Filled.DriveFileRenameOutline, R.string.action_rename, enabled = single, onClick = { onAction(VideoActionsAction.StartRename) })
            BarAction(Icons.Filled.Delete, R.string.action_delete, tint = ErrorRed, onClick = { onAction(VideoActionsAction.Delete) })
        }
    }
}

@Composable
private fun RowScope.BarAction(
    icon: ImageVector,
    label: Int,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = OnBlack,
) {
    val color = if (enabled) tint else OnBlackMuted.copy(alpha = 0.5f)
    val text = stringResource(label)
    Column(
        Modifier
            .weight(1f)
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Text(text, color = color, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
