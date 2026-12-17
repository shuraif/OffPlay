package com.ei.ownplayer.ui.components

import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1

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
