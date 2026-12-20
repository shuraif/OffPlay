package com.ei.ownplayer.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Fades between the states of a screen body (loading, empty, list, "no results") instead of swapping them in one frame,
 * so a screen does not flash when its state changes. [state] must be a small value that names the state (an enum or a
 * boolean), not the data: changing the data inside one state (a video was renamed) must not trigger a fade. Skipped
 * when system animations are off.
 */
@Composable
fun <S> StateCrossfade(state: S, modifier: Modifier = Modifier, content: @Composable (S) -> Unit) {
    Crossfade(targetState = state, modifier = modifier, animationSpec = tween(180), label = "screenState") { content(it) }
}
