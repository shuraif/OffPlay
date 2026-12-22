package com.ei.ownplayer.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView

/**
 * The scope that lets one element travel between two screens: a folder's name on the folders screen glides into the
 * title of that folder's video list when it opens, and back when you leave. [shared] is the layout around the whole
 * navigation host; [visibility] is the screen's own enter/exit animation. Both are `null` outside the host (previews,
 * tests), and then [sharedAcrossScreens] does nothing, so screens never depend on it being there.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
class NavSharedScope(val shared: SharedTransitionScope, val visibility: AnimatedVisibilityScope)

val LocalNavSharedScope = compositionLocalOf<NavSharedScope?> { null }

/** Gives the screen inside a `composable<…>` route the navigation scope, so its elements can be shared. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ProvideNavScope(shared: SharedTransitionScope, visibility: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavSharedScope provides NavSharedScope(shared, visibility)) {
        IgnoreTouchesWhileLeaving(visibility, content)
    }
}

/**
 * A screen that is sliding out stays on screen for the length of the transition (about 300 ms), and on going back it
 * is drawn above the screen it reveals, so it also received the touches meant for that screen: a tap on the folders
 * list just after going back opened the video at that position in the list still leaving.
 *
 * While the screen is leaving, its own buttons and rows are blocked (the touch is consumed at the first pass). A touch
 * cannot be handed to the screen underneath instead: consuming it hides it from that screen too, and shrinking the
 * leaving screen does not stop it being hit. So a single tap made in that moment is **held**, and when the screen is
 * gone it is replayed on the view, where it lands on the screen the user was looking at. The tap is late by the rest
 * of the transition, never lost, and never opens the wrong thing. Drags, long presses and multi-finger touches are
 * dropped, not replayed.
 */
@Composable
private fun IgnoreTouchesWhileLeaving(visibility: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    val leaving = visibility.transition.targetState == EnterExitState.PostExit
    val view = LocalView.current
    val held = remember { HeldTap() }
    LaunchedEffect(leaving) { if (!leaving) held.clear() }
    DisposableEffect(Unit) { onDispose { held.replayOn(view) } }
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        Modifier.onGloballyPositioned { coordinates = it }.then(
            if (leaving) Modifier.pointerInput(Unit) { holdTaps(held) { coordinates } } else Modifier,
        ),
    ) { content() }
}

/** A tap made while a screen was leaving: where the finger went down, and whether it has lifted. */
private class HeldTap {
    private var x = 0f
    private var y = 0f
    private var down = false
    private var up = false

    fun press(x: Float, y: Float) {
        this.x = x
        this.y = y
        down = true
        up = false
    }

    fun release() {
        if (down) up = true
    }

    fun clear() {
        down = false
        up = false
    }

    /** Sends the held tap, if there is a complete one, to [view] as a fresh press and release. */
    fun replayOn(view: View) {
        if (!(down && up)) return
        val (px, py) = x to y
        clear()
        view.post {
            val now = SystemClock.uptimeMillis()
            val press = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, px, py, 0)
            val lift = MotionEvent.obtain(now, now + TAP_GAP_MS, MotionEvent.ACTION_UP, px, py, 0)
            view.dispatchTouchEvent(press)
            view.dispatchTouchEvent(lift)
            press.recycle()
            lift.recycle()
        }
    }
}

private const val TAP_GAP_MS = 20L

private suspend fun PointerInputScope.holdTaps(held: HeldTap, coordinates: () -> LayoutCoordinates?) {
    awaitPointerEventScope {
        var downAt: Offset? = null
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull()
            if (change != null) {
                when {
                    event.changes.size > 1 -> {
                        held.clear()
                        downAt = null
                    }
                    event.type == PointerEventType.Press -> {
                        downAt = change.position
                        val root = coordinates()?.takeIf { it.isAttached }?.localToRoot(change.position) ?: change.position
                        held.press(root.x, root.y)
                    }
                    event.type == PointerEventType.Move -> {
                        val start = downAt
                        if (start != null && (change.position - start).getDistance() > viewConfiguration.touchSlop) {
                            held.clear()
                            downAt = null
                        }
                    }
                    event.type == PointerEventType.Release -> {
                        if (downAt != null) held.release()
                        downAt = null
                    }
                }
            }
            event.changes.forEach { it.consume() }
        }
    }
}

/**
 * Marks this element as the same thing on two screens, by [key]. When the route changes it glides and resizes from its
 * place on one screen to its place on the other, on a damped spring, while the rest of each screen keeps the normal
 * slide. Like every Compose animation it follows the system animation scale, so it is skipped when animations are off.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedAcrossScreens(key: Any): Modifier {
    val scope = LocalNavSharedScope.current ?: return this
    return with(scope.shared) {
        this@sharedAcrossScreens.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = scope.visibility,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.9f, stiffness = 420f) },
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
        )
    }
}

/** The key that ties a folder's name on the folders screen to the title of its video list. */
fun folderNameKey(folderId: Long): String = "nav-folder-name-$folderId"
