package com.ei.ownplayer.feature.player.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.ei.ownplayer.R
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.ui.components.BlackDivider
import com.ei.ownplayer.ui.components.BlackSidePanel
import com.ei.ownplayer.ui.components.PanelHeader
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted

@Composable
fun DecoderSheet(
    selected: DecoderMode,
    onSelect: (DecoderMode) -> Unit,
    onDismiss: () -> Unit,
) {
    BlackSidePanel(title = stringResource(R.string.decoder_title), onDismiss = onDismiss) {
        PanelHeader(stringResource(R.string.decoder_title), onDismiss)
        BlackDivider()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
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
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(stringResource(mode.pickerLabelRes()), style = MaterialTheme.typography.bodyMedium, color = OnBlack)
                        Text(stringResource(mode.descriptionRes()), style = MaterialTheme.typography.bodySmall, color = OnBlackMuted)
                    }
                }
            }
        }
    }
}

/** The name shown while choosing: the same as [labelRes], with Hardware marked as the recommended choice. */
fun DecoderMode.pickerLabelRes(): Int = when (this) {
    DecoderMode.HARDWARE_FIRST -> R.string.decoder_hardware_recommended
    DecoderMode.SOFTWARE_PREFERRED -> R.string.decoder_software
}

/** The plain name, for the settings summary, the player's chip and the snackbar. */
fun DecoderMode.labelRes(): Int = when (this) {
    DecoderMode.HARDWARE_FIRST -> R.string.decoder_hardware
    DecoderMode.SOFTWARE_PREFERRED -> R.string.decoder_software
}

private fun DecoderMode.descriptionRes(): Int = when (this) {
    DecoderMode.HARDWARE_FIRST -> R.string.decoder_hardware_desc
    DecoderMode.SOFTWARE_PREFERRED -> R.string.decoder_software_desc
}
