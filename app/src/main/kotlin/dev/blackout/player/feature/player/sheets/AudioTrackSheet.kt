package dev.blackout.player.feature.player.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.domain.model.TrackOption
import dev.blackout.player.ui.components.BlackDivider
import dev.blackout.player.ui.components.BlackSidePanel
import dev.blackout.player.ui.components.PanelHeader
import dev.blackout.player.ui.theme.OnBlackMuted

/** `Language · codec · channels · bitrate` for each audio track; unsupported ones greyed with a reason (§5.3.1). */
@Composable
fun AudioTrackSheet(
    tracks: List<TrackOption>,
    onSelect: (TrackOption) -> Unit,
    onDismiss: () -> Unit,
) {
    BlackSidePanel(title = stringResource(R.string.audio_title), onDismiss = onDismiss) {
        PanelHeader(stringResource(R.string.audio_title), onDismiss)
        BlackDivider()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            if (tracks.isEmpty()) {
                Text(
                    stringResource(R.string.audio_none),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnBlackMuted,
                    modifier = Modifier.padding(16.dp),
                )
            }
            tracks.forEach { track ->
                RadioRow(
                    label = track.label,
                    selected = track.selected,
                    enabled = track.supported,
                    reason = if (track.supported) null else stringResource(R.string.audio_unsupported),
                    onClick = { onSelect(track) },
                    dense = true,
                )
            }
        }
    }
}
