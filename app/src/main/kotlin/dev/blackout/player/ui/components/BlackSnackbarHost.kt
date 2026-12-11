package dev.blackout.player.ui.components

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.Surface1

@Composable
fun BlackSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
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
