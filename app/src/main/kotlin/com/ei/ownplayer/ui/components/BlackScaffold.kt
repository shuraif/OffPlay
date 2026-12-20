package com.ei.ownplayer.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ei.ownplayer.ui.theme.Black

/** Scaffold pinned to pure black; feature code uses this instead of raw [Scaffold]. */
@Composable
fun BlackScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        bottomBar = bottomBar,
        snackbarHost = { snackbarHostState?.let { BlackSnackbarHost(it) } },
        containerColor = Black,
        contentColor = com.ei.ownplayer.ui.theme.OnBlack,
        content = content,
    )
}
