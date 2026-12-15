package dev.blackout.player.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.playback.PlayerError
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.OnBlack

@Composable
fun errorMessage(error: PlayerError): String = when (error) {
    is PlayerError.DecoderFailed -> {
        val hardware = error.used == DecoderMode.HARDWARE_FIRST
        when {
            error.codec != null -> stringResource(if (hardware) R.string.error_hw_decoder_codec else R.string.error_sw_decoder_codec, error.codec)
            else -> stringResource(if (hardware) R.string.error_hw_decoder_generic else R.string.error_sw_decoder_generic)
        }
    }
    PlayerError.UnsupportedFormat -> stringResource(R.string.error_unsupported)
    PlayerError.FileUnreadable -> stringResource(R.string.error_unreadable)
    PlayerError.Generic -> stringResource(R.string.error_generic)
}

/** Friendly full-screen error (never raw exception text) with the relevant recovery actions. */
@Composable
fun PlayerErrorView(
    error: PlayerError,
    audioOnlyAvailable: Boolean,
    onAction: (PlayerAction) -> Unit,
    onGrantAccess: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = errorMessage(error),
            style = MaterialTheme.typography.titleMedium,
            color = OnBlack,
            textAlign = TextAlign.Center,
        )
        if (error is PlayerError.DecoderFailed) {
            Button(
                onClick = { onAction(PlayerAction.TryDecoder(error.other)) },
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
            ) {
                Text(stringResource(if (error.other == DecoderMode.SOFTWARE_PREFERRED) R.string.decoder_try_software else R.string.decoder_try_hardware))
            }
            if (audioOnlyAvailable) {
                OutlinedButton(onClick = { onAction(PlayerAction.PlayAudioOnly) }) {
                    Text(stringResource(R.string.error_play_audio_only), color = Accent)
                }
            }
        }
        if (error == PlayerError.FileUnreadable) {
            Button(
                onClick = onGrantAccess,
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Color.Black),
            ) { Text(stringResource(R.string.error_grant_access)) }
        }
    }
}
