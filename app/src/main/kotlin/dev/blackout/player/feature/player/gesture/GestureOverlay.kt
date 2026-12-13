package dev.blackout.player.feature.player.gesture

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlin.math.roundToInt

private val TouchSlop = 8.dp
private val EdgeDeadZone = 24.dp
private val DoubleTapSlop = 100.dp

/** Inputs the overlay reads at the moment a finger goes down. */
class GestureInputs(
    val brightness: () -> Float,
    val volume: () -> Float,
    val position: () -> Long,
    val duration: () -> Long,
    val zoomed: () -> Boolean,
    /** 1 for 0–100%, 2 when the volume boost to 200% is available. */
    val volumeMax: () -> Float,
)

/** Pinch updates: a zoom factor around [centroid] (view px) plus a pan, both relative to the previous event. */
data class PinchDelta(val zoom: Float, val centroid: Offset, val pan: Offset)

/**
 * MX-style gesture layer over the video. A single `pointerInput` runs the axis-locked state machine in
 * [GestureReducer] (CLAUDE.md §5.2.1): single and double taps (§5.2.5), brightness/volume swipes (§5.2.2–3),
 * horizontal scrub (§5.2.4), and pinch-zoom / pan (§5.2.6).
 */
@Composable
fun GestureOverlay(
    enabled: Boolean,
    inputs: GestureInputs,
    onEffect: (GestureEffect) -> Unit,
    onPinch: (PinchDelta) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gestureInsets = WindowInsets.systemGestures
    val layoutDirection = LocalLayoutDirection.current
    val haptics = LocalHapticFeedback.current
    val currentOnEffect by rememberUpdatedState(onEffect)
    val currentOnPinch by rememberUpdatedState(onPinch)
    val currentInputs by rememberUpdatedState(inputs)

    // Taps are resolved off the pointer loop: a single tap is only known once the double-tap window has passed.
    val taps = remember { Channel<Pair<Point, Float>>(Channel.UNLIMITED) }
    val resolverHolder = remember { arrayOfNulls<TapResolver>(1) }
    LaunchedEffect(Unit) {
        var expiry: Job? = null
        coroutineScope {
            taps.receiveAsFlow().collect { (point, width) ->
                val resolver = resolverHolder[0] ?: return@collect
                when (val r = resolver.onTap(point, width, System.nanoTime() / NANOS_PER_MS)) {
                    is TapResult.Pending -> {
                        expiry?.cancel()
                        expiry = launch {
                            delay(TapResolver.DOUBLE_TAP_WINDOW_MS)
                            if (resolver.expire(r.token) != null) currentOnEffect(GestureEffect.SingleTap)
                        }
                    }
                    is TapResult.DoubleTap -> {
                        expiry?.cancel()
                        currentOnEffect(GestureEffect.DoubleTap(r.zone, r.count))
                    }
                    TapResult.SingleTap -> currentOnEffect(GestureEffect.SingleTap)
                }
            }
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .pointerInput(enabled, layoutDirection) {
                if (!enabled) return@pointerInput
                val slopPx = TouchSlop.toPx()
                val edgePx = EdgeDeadZone.toPx()
                resolverHolder[0] = TapResolver(slopPx = DoubleTapSlop.toPx())

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val read = currentInputs
                    val config = GestureConfig(size.width.toFloat(), size.height.toFloat(), slopPx, read.volumeMax())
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
                    var hapticPercent = (read.brightness() * 100).roundToInt()
                    var state: GestureState = GestureState.Idle

                    fun emit(effect: GestureEffect) {
                        when (effect) {
                            is GestureEffect.Tap -> taps.trySend(effect.position to config.widthPx)
                            is GestureEffect.BrightnessChanged -> {
                                val percent = (effect.value * 100).roundToInt()
                                if (GestureReducer.crossedDetent(hapticPercent, percent)) {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                }
                                hapticPercent = percent
                                currentOnEffect(effect)
                            }
                            else -> currentOnEffect(effect)
                        }
                    }

                    fun dispatch(event: GestureEvent) {
                        val t = GestureReducer.reduce(state, event, config)
                        state = t.state
                        t.effects.forEach(::emit)
                    }

                    try {
                        dispatch(
                            GestureEvent.Down(
                                start, deadZone, read.brightness(), read.volume(), read.position(), read.duration(),
                                read.zoomed(),
                            ),
                        )
                        var previous: PointerEvent? = null
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            val primary = pressed.firstOrNull { it.id == down.id }
                            when {
                                pressed.isEmpty() -> {
                                    dispatch(GestureEvent.AllUp)
                                    break
                                }
                                pressed.size > 1 || primary == null -> {
                                    if (state != GestureState.Zoom && state != GestureState.Cancelled) {
                                        dispatch(GestureEvent.SecondPointerDown)
                                    }
                                    if (state == GestureState.Zoom) previous?.let { pinchDelta(it, event) }?.let(currentOnPinch)
                                }
                                else -> dispatch(GestureEvent.Move(primary.position.toPoint()))
                            }
                            previous = event
                            // Consume only once a gesture is locked, so plain taps are never swallowed (§5.2.1).
                            if (state.isLocked()) event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } finally {
                        // Interrupted (overlay disabled, screen left): never leave an indicator or a scrub hanging.
                        when (state) {
                            is GestureState.Brightness, is GestureState.Volume -> currentOnEffect(GestureEffect.LevelGestureEnded)
                            is GestureState.Seek -> currentOnEffect(GestureEffect.SeekCancelled)
                            GestureState.Zoom -> currentOnEffect(GestureEffect.ZoomEnded)
                            else -> Unit
                        }
                    }
                }
            },
    )
}

/** Zoom factor, centroid and pan between two multi-touch events, using only pointers present in both. */
private fun pinchDelta(previous: PointerEvent, current: PointerEvent): PinchDelta? {
    val now = current.changes.filter { it.pressed }
    val before = previous.changes.filter { it.pressed }.associateBy { it.id }
    val pairs = now.mapNotNull { c -> before[c.id]?.let { b -> b.position to c.position } }
    if (pairs.size < 2) return null
    val c0 = pairs.map { it.first }.reduce(Offset::plus) / pairs.size.toFloat()
    val c1 = pairs.map { it.second }.reduce(Offset::plus) / pairs.size.toFloat()
    val d0 = pairs.map { (it.first - c0).getDistance() }.average().toFloat()
    val d1 = pairs.map { (it.second - c1).getDistance() }.average().toFloat()
    val zoom = if (d0 > 0f) d1 / d0 else 1f
    return PinchDelta(zoom = zoom, centroid = c1, pan = c1 - c0)
}

private const val NANOS_PER_MS = 1_000_000L

private fun Offset.toPoint() = Point(x, y)

private fun GestureState.isLocked() =
    this is GestureState.Brightness || this is GestureState.Volume || this is GestureState.Seek ||
        this is GestureState.Horizontal || this is GestureState.Pan || this == GestureState.Zoom
