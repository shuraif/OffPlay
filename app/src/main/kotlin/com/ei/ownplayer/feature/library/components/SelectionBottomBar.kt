package com.ei.ownplayer.feature.library.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.delay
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
 * Actions on the selected videos, pinned to the bottom so a thumb reaches them (§5.1.4): Share, Delete, Move, Copy, a watched
 * toggle, and Rename / View info, which are about one file and so are dimmed while several are selected.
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
    /** `true` once the user has scrolled the bar before; the hint then never shows. */
    hintSeen: Boolean = true,
    /** Called the first time the user scrolls the bar, so the hint can be switched off for good. */
    onHintDismissed: () -> Unit = {},
) {
    val single = count == 1
    Column(modifier.fillMaxWidth().background(Surface1)) {
        HorizontalDivider(color = Divider, thickness = 1.dp)
        // Seven actions share the width on a wide screen; on a narrow one each keeps 64 dp and the row scrolls.
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val itemWidth = maxOf(64.dp, (maxWidth - 8.dp) / ACTION_COUNT)
            val scroll = rememberScrollState()
            // Buttons are cut off while a real part of the row is still past the right edge. A few dp of overhang (the
            // row's side padding on a screen just wide enough for all seven) hides no button, so it does not count.
            val minHiddenPx = with(LocalDensity.current) { MIN_HIDDEN.toPx() }
            val moreToTheRight by remember(minHiddenPx) {
                derivedStateOf { scroll.maxValue >= minHiddenPx && scroll.maxValue - scroll.value >= minHiddenPx / 2 }
            }
            val showHint = !hintSeen && moreToTheRight

            // True while the hint's own nudge moves the row, so that movement is not mistaken for the user's scroll.
            var nudging by remember { mutableStateOf(false) }
            LaunchedEffect(scroll) {
                snapshotFlow { scroll.isScrollInProgress }.collect { moving ->
                    if (moving && !nudging) onHintDismissed()
                }
            }
            // Once, when the bar first has hidden buttons: slide the row a little to the right and back, so the
            // button at the edge visibly moves. It is skipped when the user has already scrolled the bar before.
            LaunchedEffect(scroll.maxValue, hintSeen, minHiddenPx) {
                if (hintSeen || scroll.maxValue < minHiddenPx) return@LaunchedEffect
                delay(NUDGE_DELAY_MS)
                nudging = true
                try {
                    scroll.animateScrollTo(minOf(scroll.maxValue, NUDGE_PX), tween(NUDGE_MS))
                    scroll.animateScrollTo(0, tween(NUDGE_MS))
                } finally {
                    nudging = false
                }
            }
            Box {
            Row(
                Modifier.horizontalScroll(scroll).navigationBarsPadding().padding(horizontal = 4.dp),
            ) {
            // Ordered by how often they are needed, so a narrow phone shows the common ones and hides the rare ones.
            // Delete is second although it is the most dangerous: it is red and the system still asks to confirm it.
            // Rename and Info work on one video only, so they sit last (and are often dimmed anyway).
            BarAction(Icons.Filled.Share, R.string.action_share, itemWidth, onClick = { onAction(VideoActionsAction.Share) })
            BarAction(Icons.Filled.Delete, R.string.action_delete, itemWidth, tint = ErrorRed, onClick = { onAction(VideoActionsAction.Delete) })
            BarAction(Icons.AutoMirrored.Filled.DriveFileMove, R.string.action_move, itemWidth, onClick = { onAction(VideoActionsAction.StartTransfer(TransferKind.MOVE)) })
            BarAction(Icons.Filled.ContentCopy, R.string.action_copy, itemWidth, onClick = { onAction(VideoActionsAction.StartTransfer(TransferKind.COPY)) })
            BarAction(
                icon = if (allWatched) Icons.Filled.RemoveDone else Icons.Filled.DoneAll,
                label = if (allWatched) R.string.action_unwatched_short else R.string.action_watched_short,
                width = itemWidth,
                onClick = { onAction(VideoActionsAction.MarkWatched(!allWatched)) },
            )
            BarAction(Icons.Filled.DriveFileRenameOutline, R.string.action_rename, itemWidth, enabled = single, onClick = { onAction(VideoActionsAction.StartRename) })
            BarAction(Icons.Filled.Info, R.string.action_info_short, itemWidth, enabled = single, onClick = { onAction(VideoActionsAction.ShowInfo) })
            }
            MoreOnTheRightHint(visible = showHint, modifier = Modifier.align(Alignment.CenterEnd))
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

/** How much of the row must be past the right edge before a hint is worth showing: about a third of a button. */
private val MIN_HIDDEN = 24.dp

private const val NUDGE_DELAY_MS = 500L
private const val NUDGE_MS = 380
private const val NUDGE_PX = 140

/**
 * A soft fade over the right edge of the bar with a small chevron on it, shown while buttons are hidden past that
 * edge. It has no touch handling, so a tap or a scroll goes through to the bar underneath. It fades in and out, and is
 * skipped when system animations are off.
 */
@Composable
private fun MoreOnTheRightHint(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(160)), modifier = modifier) {
        Box(
            Modifier
                .width(40.dp)
                .height(56.dp)
                .background(Brush.horizontalGradient(listOf(Color.Transparent, Surface1))),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = stringResource(R.string.cd_more_actions),
                tint = OnBlack,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}
