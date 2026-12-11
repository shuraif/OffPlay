package dev.blackout.player.feature.player.gesture

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val TouchSlop = 8.dp
private val EdgeDeadZone = 24.dp

/**
 * MX-style gesture layer over the video. One `pointerInput` running the axis-locked state machine in
 * [GestureReducer] (CLAUDE.md §5.2.1): tap toggles controls, left vertical drag = brightness, right = volume.
 *
 * @param readBrightness / [readVolume] current levels (0..1), read when a finger goes down.
 */
@Composable
fun GestureOverlay(
    enabled: Boolean,
    readBrightness: () -> Float,
    readVolume: () -> Float,
    readPosition: () -> Long,
    readDuration: () -> Long,
    onEffect: (GestureEffect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gestureInsets = WindowInsets.systemGestures
    val layoutDirection = LocalLayoutDirection.current
    val haptics = LocalHapticFeedback.current
    val currentOnEffect by rememberUpdatedState(onEffect)
    val currentReadBrightness by rememberUpdatedState(readBrightness)
    val currentReadVolume by rememberUpdatedState(readVolume)
    val currentReadPosition by rememberUpdatedState(readPosition)
    val currentReadDuration by rememberUpdatedState(readDuration)

    Box(
        modifier
            .fillMaxSize()
            .pointerInput(enabled, layoutDirection) {
                if (!enabled) return@pointerInput
                val slopPx = TouchSlop.toPx()
                val edgePx = EdgeDeadZone.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown()
                    val config = GestureConfig(size.width.toFloat(), size.height.toFloat(), slopPx)
                    val start = down.position.toPoint()
                    val deadZone = GestureReducer.isInDeadZone(
                        p = start,
                        widthPx = config.widthPx,
                        heightPx = config.heightPx,
                        insetLeftPx = gestureInsets.getLeft(this@pointerInput, layoutDirection).toFloat(),
                        insetTopPx = gestureInsets.getTop(this@pointerInput).toFloat(),
                        insetRightPx = gestureInsets.getRight(this@pointerInput, layoutDirection).toFloat(),
                        insetBottomPx = gestureInsets.getBottom(this@pointerInput).toFloat(),
                        edgePx = edgePx,
                    )
                    val startBrightness = currentReadBrightness()
                    var hapticPercent = (startBrightness * 100).roundToInt()
                    var state: GestureState = GestureState.Idle

                    fun dispatch(event: GestureEvent) {
                        val transition = GestureReducer.reduce(state, event, config)
                        state = transition.state
                        val effect = transition.effect ?: return
                        if (effect is GestureEffect.BrightnessChanged) {
                            val percent = (effect.value * 100).roundToInt()
                            if (GestureReducer.crossedDetent(hapticPercent, percent)) {
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            }
                            hapticPercent = percent
                        }
                        currentOnEffect(effect)
                    }

                    try {
                        dispatch(
                            GestureEvent.Down(
                                start, deadZone, startBrightness, currentReadVolume(),
                                currentReadPosition(), currentReadDuration(),
                            ),
                        )
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            val primary = pressed.firstOrNull { it.id == down.id }
                            when {
                                pressed.isEmpty() -> {
                                    dispatch(GestureEvent.AllUp)
                                    break
                                }
                                // A second finger (or the first one lifting while another stays) cancels.
                                pressed.size > 1 || primary == null ->
                                    if (state != GestureState.Cancelled) dispatch(GestureEvent.SecondPointerDown)
                                else -> dispatch(GestureEvent.Move(primary.position.toPoint()))
                            }
                            // Consume only once an axis is locked, so plain taps are never swallowed (§5.2.1).
                            if (state.isLocked()) event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } finally {
                        // Gesture interrupted (overlay disabled, screen left): never leave an indicator stuck.
                        if (state is GestureState.Brightness || state is GestureState.Volume) {
                            currentOnEffect(GestureEffect.LevelGestureEnded)
                        }
                        if (state is GestureState.Seek) currentOnEffect(GestureEffect.SeekCancelled)
                    }
                }
            },
    )
}

private fun Offset.toPoint() = Point(x, y)

private fun GestureState.isLocked() =
    this is GestureState.Brightness || this is GestureState.Volume ||
        this is GestureState.Seek || this is GestureState.Horizontal
