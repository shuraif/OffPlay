package dev.blackout.player.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color

/** Scaffold pinned to pure black; feature code uses this instead of raw [Scaffold]. */
@Composable
fun BlackScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        modifier = modifier,
        topBar = topBar,
        snackbarHost = { snackbarHostState?.let { BlackSnackbarHost(it) } },
        containerColor = Color.Black,
        contentColor = dev.blackout.player.ui.theme.OnBlack,
        content = content,
    )
}
