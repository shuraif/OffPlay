package dev.blackout.player.feature.player.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.ui.components.BlackBottomSheet
import dev.blackout.player.ui.components.SectionHeader
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.OnBlackMuted

@Composable
fun DecoderSheet(
    selected: DecoderMode,
    onSelect: (DecoderMode) -> Unit,
    onDismiss: () -> Unit,
) {
    BlackBottomSheet(onDismiss) {
        SectionHeader(stringResource(R.string.decoder_title))
        Column(Modifier.navigationBarsPadding().padding(bottom = 16.dp)) {
            DecoderMode.entries.forEach { mode ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.RadioButton) { onSelect(mode) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = mode == selected,
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = Divider),
                    )
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(stringResource(mode.labelRes()), style = MaterialTheme.typography.bodyLarge, color = OnBlack)
                        Text(stringResource(mode.descriptionRes()), style = MaterialTheme.typography.bodySmall, color = OnBlackMuted)
                    }
                }
            }
        }
    }
}

fun DecoderMode.labelRes(): Int = when (this) {
    DecoderMode.HARDWARE_FIRST -> R.string.decoder_hardware
    DecoderMode.SOFTWARE_PREFERRED -> R.string.decoder_software
}

private fun DecoderMode.descriptionRes(): Int = when (this) {
    DecoderMode.HARDWARE_FIRST -> R.string.decoder_hardware_desc
    DecoderMode.SOFTWARE_PREFERRED -> R.string.decoder_software_desc
}
