package dev.blackout.player.feature.player.sheets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.ui.components.BlackDivider
import dev.blackout.player.ui.components.BlackSidePanel
import dev.blackout.player.ui.components.PanelHeader
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnAccent
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.Surface1
import java.util.Locale

private val PRESETS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 2.5f, 3f)

fun formatSpeed(speed: Float): String = String.format(Locale.ROOT, "%.2f", speed).trimEnd('0').trimEnd('.').let {
    if ('.' !in it) "$it.0" else it
}

/** Preset chips plus a 0.05-step slider from 0.5x to 3.0x (§5.3.3). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedSheet(
    speed: Float,
    onSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    BlackSidePanel(title = stringResource(R.string.speed_title), onDismiss = onDismiss) {
        PanelHeader(stringResource(R.string.speed_title), onDismiss)
        BlackDivider()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)) {
            Text(
                text = stringResource(R.string.speed_value, formatSpeed(speed)),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = OnBlack,
            )
            Slider(
                value = speed,
                onValueChange = onSpeed,
                valueRange = 0.5f..3f,
                steps = 49, // 0.05 increments between 0.5 and 3.0
                colors = SliderDefaults.colors(
                    thumbColor = Accent,
                    activeTrackColor = Accent,
                    inactiveTrackColor = Divider,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PRESETS.forEach { preset ->
                    FilterChip(
                        selected = kotlin.math.abs(preset - speed) < 0.001f,
                        onClick = { onSpeed(preset) },
                        label = { Text(stringResource(R.string.speed_value, formatSpeed(preset))) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Surface1,
                            labelColor = OnBlack,
                            selectedContainerColor = Accent,
                            selectedLabelColor = OnAccent,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = kotlin.math.abs(preset - speed) < 0.001f,
                            borderColor = Divider,
                            selectedBorderColor = Accent,
                        ),
                    )
                }
            }
        }
    }
}
