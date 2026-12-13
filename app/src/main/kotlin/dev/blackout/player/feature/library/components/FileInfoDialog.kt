package dev.blackout.player.feature.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.core.common.SizeFormat
import dev.blackout.player.core.common.TimeFormat
import dev.blackout.player.domain.model.FileInfo
import dev.blackout.player.domain.model.StreamInfo
import dev.blackout.player.domain.model.StreamKind
import dev.blackout.player.playback.TrackLabels
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.OnBlackMuted
import dev.blackout.player.ui.theme.Surface1
import java.util.Locale

/** "View info": name, location, size, duration, format, date and every stream. [info] is `null` while loading. */
@Composable
fun FileInfoDialog(info: FileInfo?, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        tonalElevation = 0.dp,
        titleContentColor = OnBlack,
        title = { Text(stringResource(R.string.info_title)) },
        text = {
            if (info == null) {
                CircularProgressIndicator(color = Accent)
            } else {
                SelectionContainer {
                    Column(Modifier.verticalScroll(rememberScrollState())) { InfoBody(info) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_ok), color = Accent) } },
    )
}

@Composable
private fun InfoBody(info: FileInfo) {
    val unknown = stringResource(R.string.info_unknown)
    Field(stringResource(R.string.info_name), info.name)
    Field(stringResource(R.string.info_path), info.path ?: unknown)
    Field(stringResource(R.string.info_size), if (info.sizeBytes > 0) SizeFormat.bytes(info.sizeBytes) else unknown)
    Field(stringResource(R.string.info_duration), if (info.durationMs > 0) TimeFormat.duration(info.durationMs) else unknown)
    Field(stringResource(R.string.info_format), info.mimeType ?: unknown)
    if (info.dateAddedSec > 0) Field(stringResource(R.string.info_date_added), TimeFormat.date(info.dateAddedSec))
    info.streams.forEach { stream ->
        val label = when (stream.kind) {
            StreamKind.VIDEO -> stringResource(R.string.info_video)
            StreamKind.AUDIO -> stringResource(R.string.info_audio)
            StreamKind.SUBTITLE -> stringResource(R.string.info_subtitle)
            StreamKind.OTHER -> null
        } ?: return@forEach
        Field(label, describe(stream))
    }
}

/** `HEVC · 1920×1080 · 23.98 fps · 4.5 Mbps` / `English · AAC · 5.1 · 48 kHz`. */
fun describe(s: StreamInfo): String = when (s.kind) {
    StreamKind.VIDEO -> listOfNotNull(
        TrackLabels.codecName(s.mimeType) ?: s.mimeType,
        if (s.width > 0 && s.height > 0) "${s.width}×${s.height}" else null,
        if (s.frameRate > 0f) String.format(Locale.ROOT, "%.2f fps", s.frameRate).replace(".00 ", " ") else null,
        megabits(s.bitrate),
    )
    StreamKind.AUDIO -> listOfNotNull(
        TrackLabels.language(s.language),
        TrackLabels.codecName(s.mimeType) ?: s.mimeType,
        TrackLabels.channels(s.channels),
        if (s.sampleRate > 0) "${s.sampleRate / 1000.0} kHz".replace(".0 ", " ") else null,
        TrackLabels.bitrate(s.bitrate),
    )
    else -> listOfNotNull(TrackLabels.language(s.language), TrackLabels.codecName(s.mimeType) ?: s.mimeType)
}.joinToString(" · ")

private fun megabits(bps: Int): String? =
    if (bps <= 0) null else if (bps >= 1_000_000) String.format(Locale.ROOT, "%.1f Mbps", bps / 1_000_000.0) else TrackLabels.bitrate(bps)

@Composable
private fun Field(label: String, value: String) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = OnBlackMuted, modifier = Modifier.padding(top = 8.dp))
    Text(value, style = MaterialTheme.typography.bodyMedium, color = OnBlack)
}
