package com.ei.ownplayer.feature.player.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.TimeFormat
import com.ei.ownplayer.data.settings.AspectButton as AspectButtonSetting
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.data.settings.TimeDisplay
import com.ei.ownplayer.feature.player.PlayerAction
import com.ei.ownplayer.feature.player.PlayerSheet
import com.ei.ownplayer.feature.player.PlayerUiState
import com.ei.ownplayer.feature.player.sheets.formatSpeed
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnBlack

private val ControlSize = 48.dp

/** Width from which the landscape layout (title row + one bottom row with the full transport) is used. */
private val ROOMY_WIDTH = 600.dp

/**
 * Gesture-driven overlay (§5.2.8). The same buttons sit in the same places in both orientations: lock with audio / subtitles /
 * overflow at the top right, aspect at the bottom left, rotate at the bottom right, and the transport centred between.
 *
 * Wide (landscape): one title row (back, title, lock, audio, subtitles, play as audio, decoder) and one row under the seek bar: aspect,
 * the full transport with ±N-second buttons, then speed and rotate. Narrow (a phone held upright): the title row is only
 * back and the title, so a long name has the whole width; a second row holds speed on the left and lock / audio /
 * subtitles / play as audio / decoder on the right. There is no overflow menu: every action is a button. The portrait transport drops the ±N-second buttons (the seek bar and double-tap
 * still seek; TalkBack gets both as actions on the play button).
 */
@Composable
fun PlayerControls(
    state: PlayerUiState,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= ROOMY_WIDTH
        // The second top row of a narrow layout needs a taller fade to stay readable over bright pictures.
        Scrim(top = true, height = if (wide) 140.dp else 200.dp, Modifier.align(Alignment.TopCenter))
        Scrim(top = false, height = 140.dp, Modifier.align(Alignment.BottomCenter))

        Column(Modifier.align(Alignment.TopCenter).fillMaxWidth().safeDrawingPadding().padding(horizontal = 4.dp)) {
            TopBar(state.title, onBack) {
                if (wide) {
                    LockButton(onAction)
                    TrackButtons(state, onAction)
                }
            }
            if (!wide) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    SpeedChip(state, onAction)
                    Spacer(Modifier.weight(1f))
                    LockButton(onAction)
                    TrackButtons(state, onAction)
                }
            }
        }

        Column(Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(horizontal = 4.dp)) {
            SeekBar(state, onAction, Modifier.padding(horizontal = 12.dp))
            BottomRow(state, onAction, wide)
        }
        // Audio and subtitle tracks are reached from their own buttons in the top bar, so there is no tracks
        // button here: a second one opened the same Audio sheet and looked like a duplicate.
    }
}

/**
 * Aspect at the start, rotate at the end, the transport centred between them (equal-weight sides keep it exactly
 * centred). Landscape adds the ±N-second buttons and puts speed beside rotate. PiP arrives with Milestone 4.
 */
@Composable
private fun BottomRow(state: PlayerUiState, onAction: (PlayerAction) -> Unit, wide: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Start) { AspectButton(state, onAction) }
        TransportButtons(state, onAction, seekButtons = wide)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            if (wide) SpeedChip(state, onAction)
            RotateButton(onAction)
        }
    }
}

@Composable
private fun LockButton(onAction: (PlayerAction) -> Unit) {
    IconButton(onClick = { onAction(PlayerAction.Lock) }, Modifier.size(ControlSize)) {
        Icon(Icons.Filled.Lock, stringResource(R.string.player_lock), tint = OnBlack)
    }
}

@Composable
private fun RotateButton(onAction: (PlayerAction) -> Unit) {
    IconButton(onClick = { onAction(PlayerAction.ToggleRotation) }, Modifier.size(ControlSize)) {
        Icon(Icons.Filled.ScreenRotation, stringResource(R.string.player_rotate), tint = OnBlack)
    }
}

@Composable
private fun SpeedChip(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    val value = stringResource(R.string.speed_value, formatSpeed(state.speed))
    val description = stringResource(R.string.player_speed) + " " + value
    Box(
        Modifier
            .defaultMinSize(minWidth = ControlSize, minHeight = ControlSize)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = { onAction(PlayerAction.OpenSheet(PlayerSheet.SPEED)) })
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        // The value cross-fades when the speed changes (1.0x -> 1.25x), instead of snapping.
        AnimatedContent(targetState = value, transitionSpec = valueFade, label = "speedValue") { shown ->
            Text(shown, color = OnBlack, style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"))
        }
    }
}

/** Value labels (speed, decoder, aspect) fade to a new value over a short cross-fade; skipped when animations are off. */
private val valueFade: AnimatedContentTransitionScope<String>.() -> ContentTransform = {
    fadeIn(tween(140)).togetherWith(fadeOut(tween(100)))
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
    Row(
        Modifier
            .defaultMinSize(minWidth = ControlSize, minHeight = ControlSize)
            .clip(CircleShape)
            .combinedClickable(
                role = Role.Button,
                onClickLabel = null,
                onLongClickLabel = switchLabel,
                onClick = { onAction(PlayerAction.CycleAspect) },
                onLongClick = { onAction(PlayerAction.SwitchAspectSet) },
            )
            .padding(horizontal = 8.dp)
            .semantics {
                contentDescription = description
                customActions = listOf(CustomAccessibilityAction(switchLabel) { onAction(PlayerAction.SwitchAspectSet); true })
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.AspectRatio, contentDescription = null, tint = OnBlack)
        // The current value beside the icon, so it can be read without opening anything. One line, so a long value
        // is cut with an ellipsis instead of pushing the transport off centre.
        AnimatedContent(targetState = stringResource(state.aspectMode.labelRes), transitionSpec = valueFade, label = "aspectValue") { shown ->
            Text(
                text = shown,
                color = OnBlack,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

/** The only gradient allowed: black scrim fading 70% → 0% (CLAUDE.md §7.1). */
@Composable
private fun Scrim(top: Boolean, height: Dp, modifier: Modifier) {
    val colors = listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)
    Box(
        modifier
            .fillMaxWidth()
            .size(width = 0.dp, height = height)
            .background(Brush.verticalGradient(if (top) colors else colors.reversed())),
    )
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit, trailing: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
        trailing()
    }
}

/** Audio tracks, subtitles, play as audio and the decoder: all plain buttons, there is no overflow menu. */
@Composable
private fun TrackButtons(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    IconButton(onClick = { onAction(PlayerAction.OpenSheet(PlayerSheet.AUDIO)) }, Modifier.size(ControlSize)) {
        Icon(Icons.Filled.Audiotrack, stringResource(R.string.audio_title), tint = OnBlack)
    }
    IconButton(onClick = { onAction(PlayerAction.OpenSheet(PlayerSheet.SUBTITLES)) }, Modifier.size(ControlSize)) {
        Icon(Icons.Filled.Subtitles, stringResource(R.string.subtitles_title), tint = OnBlack)
    }
    IconButton(onClick = { onAction(PlayerAction.PlayAsAudio) }, Modifier.size(ControlSize)) {
        Icon(Icons.Filled.Headphones, stringResource(R.string.player_play_as_audio), tint = OnBlack)
    }
    DecoderChip(state, onAction)
}

/** `HW` or `SW`: the decoder in use, as text like the speed chip, so it is readable without opening the panel. */
@Composable
private fun DecoderChip(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    val hardware = state.decoderMode == DecoderMode.HARDWARE_FIRST
    val short = stringResource(if (hardware) R.string.decoder_short_hardware else R.string.decoder_short_software)
    val description = stringResource(
        R.string.player_decoder_current,
        stringResource(if (hardware) R.string.decoder_hardware else R.string.decoder_software),
    )
    Box(
        Modifier
            .defaultMinSize(minWidth = ControlSize, minHeight = ControlSize)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = { onAction(PlayerAction.OpenSheet(PlayerSheet.DECODER)) })
            .padding(horizontal = 4.dp)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(targetState = short, transitionSpec = valueFade, label = "decoderValue") { shown ->
            Text(shown, color = OnBlack, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Dragging the bar goes through the same scrub path as the horizontal swipe (`ScrubChanged` / `ScrubCommit`), so it gets
 * the same time-and-offset pill, live picture preview, seek modes and playback hold (§5.2.4), not just a seek on release.
 */
@Composable
private fun SeekBar(state: PlayerUiState, onAction: (PlayerAction) -> Unit, modifier: Modifier = Modifier) {
    var dragValue by remember { mutableFloatStateOf(0f) }
    var dragStartMs by remember { mutableLongStateOf(0L) }
    var dragging by remember { mutableStateOf(false) }
    val duration = state.durationMs.coerceAtLeast(1L)
    val shown = if (dragging) dragValue else state.positionMs.coerceIn(0L, duration).toFloat()
    val seekBarLabel = stringResource(R.string.player_seek_bar)

    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        TimeText(TimeFormat.duration(shown.toLong()))
        Slider(
            value = shown,
            onValueChange = {
                if (!dragging) {
                    dragStartMs = state.positionMs.coerceIn(0L, duration)
                    onAction(PlayerAction.Dragging(true))
                }
                dragging = true
                dragValue = it
                onAction(PlayerAction.ScrubChanged(targetMs = it.toLong(), deltaMs = it.toLong() - dragStartMs))
            },
            onValueChangeFinished = {
                dragging = false
                onAction(PlayerAction.ScrubCommit(dragValue.toLong()))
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
        // Right-hand time: the total length, or the time left counting down (a saved setting). Without a known length
        // there is nothing to count down from, so it stays at 0:00 either way.
        val left = state.timeDisplay == TimeDisplay.REMAINING && state.durationMs > 0
        TimeText(if (left) TimeFormat.remaining(state.durationMs - shown.toLong()) else TimeFormat.duration(state.durationMs))
    }
}

@Composable
private fun TimeText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
        color = OnBlack,
    )
}

/**
 * Previous, (rewind), play/pause, (forward), next. Without [seekButtons] the ±N-second seeks are TalkBack actions on the
 * play button instead, so screen-reader users keep them (§7.3).
 */
@Composable
private fun TransportButtons(state: PlayerUiState, onAction: (PlayerAction) -> Unit, seekButtons: Boolean) {
    val step = state.seekStepSec
    ControlButton(Icons.Filled.SkipPrevious, R.string.player_previous, enabled = true) { onAction(PlayerAction.Previous) }
    if (seekButtons) {
        ControlButton(Icons.Filled.FastRewind, R.string.player_rewind, step) { onAction(PlayerAction.SeekBy(-step * 1000L)) }
    }
    val (icon, label) = when {
        state.isEnded -> Icons.Filled.Replay to R.string.player_replay
        state.isPlaying -> Icons.Filled.Pause to R.string.player_pause
        else -> Icons.Filled.PlayArrow to R.string.player_play
    }
    val rewindLabel = stringResource(R.string.player_rewind, step)
    val forwardLabel = stringResource(R.string.player_forward, step)
    IconButton(
        onClick = { onAction(PlayerAction.TogglePlay) },
        modifier = Modifier.size(64.dp).semantics {
            if (!seekButtons) {
                customActions = listOf(
                    CustomAccessibilityAction(rewindLabel) { onAction(PlayerAction.SeekBy(-step * 1000L)); true },
                    CustomAccessibilityAction(forwardLabel) { onAction(PlayerAction.SeekBy(step * 1000L)); true },
                )
            }
        },
    ) {
        // The play, pause and replay glyphs cross-fade with a small scale, so a tap reads as a change, not a jump.
        // Skipped when system animations are off.
        AnimatedContent(
            targetState = icon,
            transitionSpec = {
                (fadeIn(tween(160)) + scaleIn(tween(160), initialScale = 0.8f))
                    .togetherWith(fadeOut(tween(100)) + scaleOut(tween(100), targetScale = 0.8f))
            },
            label = "playPauseIcon",
        ) { shown -> Icon(shown, stringResource(label), tint = OnBlack, modifier = Modifier.size(44.dp)) }
    }
    if (seekButtons) {
        ControlButton(Icons.Filled.FastForward, R.string.player_forward, step) { onAction(PlayerAction.SeekBy(step * 1000L)) }
    }
    ControlButton(Icons.Filled.SkipNext, R.string.player_next, enabled = state.hasNext) { onAction(PlayerAction.Next) }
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
