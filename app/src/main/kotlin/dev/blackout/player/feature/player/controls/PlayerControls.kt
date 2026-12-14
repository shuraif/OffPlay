package dev.blackout.player.feature.player.controls

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.core.common.TimeFormat
import dev.blackout.player.data.settings.AspectButton as AspectButtonSetting
import dev.blackout.player.feature.player.PlayerAction
import dev.blackout.player.feature.player.PlayerSheet
import dev.blackout.player.feature.player.PlayerUiState
import dev.blackout.player.feature.player.sheets.formatSpeed
import dev.blackout.player.ui.components.BlackDropdownMenu
import dev.blackout.player.ui.components.BlackMenuItem
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnBlack

private val ControlSize = 48.dp

/** Basic MX-style overlay: back/title/overflow on top, transport and seek bar at the bottom. */
@Composable
fun PlayerControls(
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        Scrim(top = true, Modifier.align(Alignment.TopCenter))
        Scrim(top = false, Modifier.align(Alignment.BottomCenter))

        TopBar(state.title, onBack, onOpenMenu, onAction, Modifier.align(Alignment.TopCenter))

        Column(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(horizontal = 16.dp)) {
            SeekBar(state, onAction)
            Transport(state, onAction)
            ActionRow(state, onAction)
        }
    }
}

/** Lock, aspect, rotate, speed chip (§5.2.8). PiP arrives with Milestone 4. */
@Composable
private fun ActionRow(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onAction(PlayerAction.Lock) }, Modifier.size(ControlSize)) {
            Icon(Icons.Filled.Lock, stringResource(R.string.player_lock), tint = OnBlack)
        }
        AspectButton(state, onAction)
        IconButton(onClick = { onAction(PlayerAction.ToggleRotation) }, Modifier.size(ControlSize)) {
            Icon(Icons.Filled.ScreenRotation, stringResource(R.string.player_rotate), tint = OnBlack)
        }
        val speedDescription = stringResource(R.string.player_speed) + " " + stringResource(R.string.speed_value, formatSpeed(state.speed))
        TextButton(
            onClick = { onAction(PlayerAction.OpenSheet(PlayerSheet.SPEED)) },
            modifier = Modifier.heightIn(min = ControlSize).semantics { contentDescription = speedDescription },
        ) {
            Text(stringResource(R.string.speed_value, formatSpeed(state.speed)), color = OnBlack, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
        }
        // Audio and subtitle tracks are reached from their own buttons in the top bar, so there is no tracks
        // button here: a second one opened the same Audio sheet and looked like a duplicate.
    }
}

/**
 * Tap cycles the saved set (modes or ratios); long-press flips between the sets. TalkBack gets the same flip as a custom
 * action, so no function is gesture-only (§7.3). The description names the current choice and the active set.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AspectButton(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    val ratios = state.aspectButton == AspectButtonSetting.RATIOS
    val description = stringResource(
        if (ratios) R.string.player_aspect_ratio else R.string.player_aspect,
        stringResource(state.aspectMode.labelRes),
    )
    val switchLabel = stringResource(if (ratios) R.string.aspect_switch_to_modes else R.string.aspect_switch_to_ratios)
    Box(
        Modifier
            .size(ControlSize)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = null,
                onLongClickLabel = switchLabel,
                onClick = { onAction(PlayerAction.CycleAspect) },
                onLongClick = { onAction(PlayerAction.SwitchAspectSet) },
            )
            .semantics {
                contentDescription = description
                customActions = listOf(CustomAccessibilityAction(switchLabel) { onAction(PlayerAction.SwitchAspectSet); true })
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.AspectRatio, contentDescription = null, tint = OnBlack)
    }
}

/** The only gradient allowed: black scrim fading 70% → 0% (CLAUDE.md §7.1). */
@Composable
private fun Scrim(top: Boolean, modifier: Modifier) {
    val colors = listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
    Box(
        modifier
            .fillMaxWidth()
            .size(width = 0.dp, height = 140.dp)
            .background(Brush.verticalGradient(if (top) colors else colors.reversed())),
    )
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit, onOpenMenu: () -> Unit, onAction: (PlayerAction) -> Unit, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack, Modifier.size(ControlSize)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), tint = OnBlack)
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = OnBlack,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        )
        IconButton(onClick = { onAction(PlayerAction.OpenSheet(PlayerSheet.AUDIO)) }, Modifier.size(ControlSize)) {
            Icon(Icons.Filled.Audiotrack, stringResource(R.string.audio_title), tint = OnBlack)
        }
        IconButton(onClick = { onAction(PlayerAction.OpenSheet(PlayerSheet.SUBTITLES)) }, Modifier.size(ControlSize)) {
            Icon(Icons.Filled.Subtitles, stringResource(R.string.subtitles_title), tint = OnBlack)
        }
        Box {
            var menu by remember { mutableStateOf(false) }
            fun setMenu(open: Boolean) {
                menu = open
                onAction(PlayerAction.MenuOpen(open))
            }
            IconButton(onClick = { setMenu(true) }, Modifier.size(ControlSize)) {
                Icon(Icons.Filled.MoreVert, stringResource(R.string.player_more), tint = OnBlack)
            }
            BlackDropdownMenu(expanded = menu, onDismiss = { setMenu(false) }) {
                BlackMenuItem(stringResource(R.string.player_play_as_audio), onClick = {
                    setMenu(false)
                    onAction(PlayerAction.PlayAsAudio)
                })
                BlackMenuItem(stringResource(R.string.decoder_title), onClick = {
                    setMenu(false)
                    onOpenMenu()
                })
            }
        }
    }
}

@Composable
private fun SeekBar(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    var dragValue by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    val duration = state.durationMs.coerceAtLeast(1L)
    val shown = if (dragging) dragValue else state.positionMs.coerceIn(0L, duration).toFloat()
    val seekBarLabel = stringResource(R.string.player_seek_bar)

    Row(verticalAlignment = Alignment.CenterVertically) {
        TimeText(shown.toLong())
        Slider(
            value = shown,
            onValueChange = {
                if (!dragging) onAction(PlayerAction.Dragging(true))
                dragging = true
                dragValue = it
            },
            onValueChangeFinished = {
                dragging = false
                onAction(PlayerAction.SeekTo(dragValue.toLong()))
                onAction(PlayerAction.Dragging(false))
            },
            valueRange = 0f..duration.toFloat(),
            enabled = state.durationMs > 0,
            colors = SliderDefaults.colors(
                thumbColor = Accent,
                activeTrackColor = Accent,
                inactiveTrackColor = Divider,
                disabledThumbColor = Divider,
                disabledActiveTrackColor = Divider,
                disabledInactiveTrackColor = Divider,
            ),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics { contentDescription = seekBarLabel },
        )
        TimeText(state.durationMs)
    }
}

@Composable
private fun TimeText(ms: Long) {
    Text(
        text = TimeFormat.duration(ms),
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = OnBlack,
    )
}

@Composable
private fun Transport(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        ControlButton(Icons.Filled.SkipPrevious, R.string.player_previous, enabled = true) { onAction(PlayerAction.Previous) }
        val step = state.seekStepSec
        ControlButton(Icons.Filled.FastRewind, R.string.player_rewind, step) {
            onAction(PlayerAction.SeekBy(-step * 1000L))
        }
        val (icon, label) = when {
            state.isEnded -> Icons.Filled.Replay to R.string.player_replay
            state.isPlaying -> Icons.Filled.Pause to R.string.player_pause
            else -> Icons.Filled.PlayArrow to R.string.player_play
        }
        IconButton(onClick = { onAction(PlayerAction.TogglePlay) }, Modifier.size(64.dp)) {
            Icon(icon, stringResource(label), tint = OnBlack, modifier = Modifier.size(44.dp))
        }
        ControlButton(Icons.Filled.FastForward, R.string.player_forward, step) {
            onAction(PlayerAction.SeekBy(step * 1000L))
        }
        ControlButton(Icons.Filled.SkipNext, R.string.player_next, enabled = state.hasNext) { onAction(PlayerAction.Next) }
    }
}

@Composable
private fun ControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: Int,
    formatArg: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val description = if (formatArg != null) stringResource(label, formatArg) else stringResource(label)
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(ControlSize)) {
        Icon(icon, description, tint = if (enabled) OnBlack else Divider)
    }
}
