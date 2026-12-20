package com.ei.ownplayer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1

/**
 * The snackbar host. Each message slides up a short way from below while fading in, and drops away while fading out,
 * on top of Material's own fade, so a message such as "Copied 1 video" does not just appear. Skipped when system
 * animations are off.
 */
@Composable
fun BlackSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        // One transition per message: it starts hidden and is switched on the first frame, so the entrance plays.
        val visible = remember(data) { MutableTransitionState(false).apply { targetState = true } }
        AnimatedVisibility(
            visibleState = visible,
            enter = slideInVertically(tween(220)) { it / 2 } + fadeIn(tween(180)),
            exit = slideOutVertically(tween(160)) { it / 2 } + fadeOut(tween(140)),
        ) {
            Snackbar(
                snackbarData = data,
                containerColor = Surface1,
                contentColor = OnBlack,
                actionColor = Accent,
                dismissActionContentColor = OnBlack,
                modifier = Modifier,
            )
        }
    }
}
