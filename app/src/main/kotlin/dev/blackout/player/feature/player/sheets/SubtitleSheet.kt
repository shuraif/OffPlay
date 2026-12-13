package dev.blackout.player.feature.player.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.data.settings.SubtitleColor
import dev.blackout.player.data.settings.SubtitleEdge
import dev.blackout.player.domain.model.TrackOption
import dev.blackout.player.feature.player.SubtitleStyle
import dev.blackout.player.ui.components.BlackBottomSheet
import dev.blackout.player.ui.components.BlackDivider
import dev.blackout.player.ui.components.SectionHeader
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.OnBlackMuted
import dev.blackout.player.ui.theme.Surface1
import java.util.Locale
import kotlin.math.roundToInt

/** Off · Embedded · External (Add subtitle file…) · Delay · Style (CLAUDE.md §5.3.2). */
@Suppress("LongParameterList")
@Composable
fun SubtitleSheet(
    tracks: List<TrackOption>,
    off: Boolean,
    style: SubtitleStyle,
    delayMs: Long,
    delaySupported: Boolean,
    onSelect: (TrackOption?) -> Unit,
    onAddFile: () -> Unit,
    onDelay: (Long) -> Unit,
    onResetDelay: () -> Unit,
    onStyle: (SubtitleStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    BlackBottomSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            SectionHeader(stringResource(R.string.subtitles_title))
            RadioRow(stringResource(R.string.subtitles_off), selected = off, onClick = { onSelect(null) })

            val embedded = tracks.filterNot { it.external }
            val external = tracks.filter { it.external }
            if (embedded.isNotEmpty()) {
                SectionHeader(stringResource(R.string.subtitles_embedded))
                embedded.forEach { track ->
                    RadioRow(
                        label = track.label,
                        selected = track.selected,
                        enabled = track.supported,
                        reason = when {
                            !track.supported -> stringResource(R.string.audio_unsupported)
                            track.bitmap -> stringResource(R.string.subtitles_bitmap_note)
                            else -> null
                        },
                        onClick = { onSelect(track) },
                    )
                }
            }
            SectionHeader(stringResource(R.string.subtitles_external))
            external.forEach { track -> RadioRow(track.label, track.selected, onClick = { onSelect(track) }) }
            TextButton(onClick = onAddFile, modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = 48.dp)) {
                Icon(Icons.Filled.UploadFile, contentDescription = null, tint = Accent)
                Text(stringResource(R.string.subtitles_add_file), color = Accent, modifier = Modifier.padding(start = 8.dp))
            }
            if (tracks.isEmpty()) {
                Text(
                    stringResource(R.string.subtitles_none_available),
                    style = MaterialTheme.typography.bodySmall,
                    color = OnBlackMuted,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            BlackDivider(Modifier.padding(top = 8.dp))
            DelayRow(delayMs, delaySupported, onDelay, onResetDelay)

            BlackDivider()
            StyleSection(style, onStyle)
        }
    }
}

@Composable
private fun DelayRow(delayMs: Long, supported: Boolean, onDelay: (Long) -> Unit, onReset: () -> Unit) {
    SectionHeader(stringResource(R.string.subtitles_delay))
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { onDelay(-100) }, enabled = supported, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Remove, stringResource(R.string.subtitles_delay_earlier), tint = if (supported) OnBlack else Divider)
        }
        Text(
            text = stringResource(R.string.subtitles_delay_value, formatDelay(delayMs)),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            color = if (supported) OnBlack else OnBlackMuted,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        IconButton(onClick = { onDelay(100) }, enabled = supported, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Filled.Add, stringResource(R.string.subtitles_delay_later), tint = if (supported) OnBlack else Divider)
        }
        TextButton(onClick = onReset, enabled = supported && delayMs != 0L, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.subtitles_delay_reset), color = if (supported && delayMs != 0L) Accent else OnBlackMuted)
        }
    }
    if (!supported) {
        // Never a control that silently does nothing (§5.3.2): say why it is disabled.
        Text(
            stringResource(R.string.subtitles_delay_embedded_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = OnBlackMuted,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

/** `+0.3`, `−1.2`, `0.0` (true minus sign). */
fun formatDelay(ms: Long): String {
    val value = String.format(Locale.ROOT, "%.1f", kotlin.math.abs(ms) / 1000.0)
    return when {
        ms > 0 -> "+$value"
        ms < 0 -> "−$value"
        else -> value
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleSection(style: SubtitleStyle, onStyle: (SubtitleStyle) -> Unit) {
    SectionHeader(stringResource(R.string.subtitles_style))
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(
            stringResource(R.string.subtitles_size) + "  " + stringResource(R.string.subtitles_size_value, (style.scale * 100).roundToInt()),
            style = MaterialTheme.typography.bodyMedium,
            color = OnBlack,
        )
        Slider(
            value = style.scale,
            onValueChange = { onStyle(style.copy(scale = (it * 20).roundToInt() / 20f)) },
            valueRange = 0.5f..3f,
            colors = sliderColors(),
        )
        LabeledChips(
            label = stringResource(R.string.subtitles_color),
            options = listOf(SubtitleColor.WHITE to R.string.subtitles_color_white, SubtitleColor.YELLOW to R.string.subtitles_color_yellow),
            selected = style.color,
            onSelect = { onStyle(style.copy(color = it)) },
        )
        LabeledChips(
            label = stringResource(R.string.subtitles_edge),
            options = listOf(
                SubtitleEdge.OUTLINE to R.string.subtitles_edge_outline,
                SubtitleEdge.DROP_SHADOW to R.string.subtitles_edge_shadow,
                SubtitleEdge.NONE to R.string.subtitles_edge_none,
            ),
            selected = style.edge,
            onSelect = { onStyle(style.copy(edge = it)) },
        )
        Text(
            stringResource(R.string.subtitles_background) + "  " + stringResource(R.string.subtitles_size_value, (style.background * 100).roundToInt()),
            style = MaterialTheme.typography.bodyMedium,
            color = OnBlack,
            modifier = Modifier.padding(top = 8.dp),
        )
        Slider(
            value = style.background,
            onValueChange = { onStyle(style.copy(background = (it * 10).roundToInt() / 10f)) },
            valueRange = 0f..1f,
            colors = sliderColors(),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> LabeledChips(label: String, options: List<Pair<T, Int>>, selected: T, onSelect: (T) -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyMedium, color = OnBlack, modifier = Modifier.padding(top = 8.dp))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, res) ->
            val isSelected = value == selected
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(value) },
                label = { Text(stringResource(res)) },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = Surface1,
                    labelColor = OnBlack,
                    selectedContainerColor = Accent,
                    selectedLabelColor = Color.Black,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = Divider,
                    selectedBorderColor = Accent,
                ),
            )
        }
    }
}

@Composable
private fun sliderColors() = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Divider)
