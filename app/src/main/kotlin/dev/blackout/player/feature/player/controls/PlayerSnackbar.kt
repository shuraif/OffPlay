package dev.blackout.player.feature.player.controls

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.Surface1

/**
 * Compact notice pill for the player ("Resumed from 12:34 · Start over", decoder changes, ...): one line, sized to its
 * content instead of the full-width Material snackbar, so it stays out of the picture.
 */
@Composable
fun PlayerSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data ->
        val action = data.visuals.actionLabel
        Surface(
            shape = CircleShape,
            color = Surface1.copy(alpha = 0.95f),
            contentColor = OnBlack,
            border = BorderStroke(1.dp, Divider),
            modifier = Modifier.widthIn(max = 360.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.height(40.dp).padding(start = 16.dp, end = if (action != null) 4.dp else 16.dp),
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    color = OnBlack,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (action != null) {
                    TextButton(
                        onClick = data::performAction,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(40.dp),
                    ) {
                        Text(action, style = MaterialTheme.typography.labelLarge, color = Accent, maxLines = 1)
                    }
                }
            }
        }
    }
}
