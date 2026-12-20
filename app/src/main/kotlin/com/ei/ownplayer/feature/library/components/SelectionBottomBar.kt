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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.ui.unit.Dp
import com.ei.ownplayer.domain.model.TransferKind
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
 * Actions on the selected videos, pinned to the bottom so a thumb reaches them (§5.1.4): Share, Copy, Move, Delete, a watched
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
        // Seven actions share the width on a wide screen; on a narrow one each keeps 64 dp and the row scrolls.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val itemWidth = maxOf(64.dp, (maxWidth - 8.dp) / ACTION_COUNT)
            Row(
                Modifier.horizontalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 4.dp),
            ) {
            BarAction(Icons.Filled.Share, R.string.action_share, itemWidth, onClick = { onAction(VideoActionsAction.Share) })
            BarAction(Icons.Filled.ContentCopy, R.string.action_copy, itemWidth, onClick = { onAction(VideoActionsAction.StartTransfer(TransferKind.COPY)) })
            BarAction(Icons.AutoMirrored.Filled.DriveFileMove, R.string.action_move, itemWidth, onClick = { onAction(VideoActionsAction.StartTransfer(TransferKind.MOVE)) })
            BarAction(
                icon = if (allWatched) Icons.Filled.RemoveDone else Icons.Filled.DoneAll,
                label = if (allWatched) R.string.action_unwatched_short else R.string.action_watched_short,
                width = itemWidth,
                onClick = { onAction(VideoActionsAction.MarkWatched(!allWatched)) },
            )
            BarAction(Icons.Filled.Info, R.string.action_info_short, itemWidth, enabled = single, onClick = { onAction(VideoActionsAction.ShowInfo) })
            BarAction(Icons.Filled.DriveFileRenameOutline, R.string.action_rename, itemWidth, enabled = single, onClick = { onAction(VideoActionsAction.StartRename) })
            BarAction(Icons.Filled.Delete, R.string.action_delete, itemWidth, tint = ErrorRed, onClick = { onAction(VideoActionsAction.Delete) })
            }
        }
    }
}

private const val ACTION_COUNT = 7

@Composable
private fun BarAction(
    icon: ImageVector,
    label: Int,
    width: Dp,
    onClick: () -> Unit,
    enabled: Boolean = true,
    tint: Color = OnBlack,
) {
    val color = if (enabled) tint else OnBlackMuted.copy(alpha = 0.5f)
    val text = stringResource(label)
    Column(
        Modifier
            .width(width)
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

/**
 * Slides the selection action bar up from the bottom edge when selection starts and back down when it ends, instead of
 * popping in. [content] gets the last [bar] that was not null, so while the bar slides out it still shows the count and
 * labels it had, and does not flip to empty values mid-slide. Pass `null` when nothing is selected. Skipped when system
 * animations are off.
 */
@Composable
fun <T : Any> SelectionBarSlot(bar: T?, content: @Composable (T) -> Unit) {
    val last = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<T?>(null) }
    if (bar != null) last.value = bar
    androidx.compose.animation.AnimatedVisibility(
        visible = bar != null,
        enter = androidx.compose.animation.slideInVertically(androidx.compose.animation.core.tween(220)) { it } +
            androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(160)),
        exit = androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(180)) { it } +
            androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(140)),
    ) { last.value?.let { content(it) } }
}

/** What the selection bar shows; a value type so the slot can remember the last one. */
data class SelectionBarState(val count: Int, val allWatched: Boolean)
