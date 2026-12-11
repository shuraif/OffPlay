package dev.blackout.player.ui.components

import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.blackout.player.ui.theme.Divider

@Composable
fun BlackDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier = modifier, color = Divider, thickness = 1.dp)
}
