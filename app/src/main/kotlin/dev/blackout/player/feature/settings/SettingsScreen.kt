package dev.blackout.player.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.graphics.Color
import dev.blackout.player.ui.theme.OnBlackMuted
import dev.blackout.player.ui.theme.Surface1
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.blackout.player.R
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.data.settings.ResumeBehavior
import dev.blackout.player.domain.model.NewVideoPolicy
import dev.blackout.player.feature.player.sheets.labelRes
import dev.blackout.player.ui.components.BlackDivider
import dev.blackout.player.ui.components.BlackScaffold
import dev.blackout.player.ui.components.BlackTopBar
import dev.blackout.player.ui.components.SectionHeader
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnBlack

@Composable
fun SettingsRoute(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsScreen(state, viewModel::onAction, onBack)
}

@Composable
fun SettingsScreen(state: SettingsUiState, onAction: (SettingsAction) -> Unit, onBack: () -> Unit) {
    BlackScaffold(topBar = { BlackTopBar(stringResource(R.string.settings_title), onBack = onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SectionHeader(stringResource(R.string.settings_decoder))
            DecoderMode.entries.forEach { mode ->
                Choice(stringResource(mode.labelRes()), mode == state.decoderMode) { onAction(SettingsAction.SetDecoder(mode)) }
            }
            BlackDivider()
            SectionHeader(stringResource(R.string.settings_resume))
            ResumeBehavior.entries.forEach { behavior ->
                Choice(stringResource(behavior.labelRes()), behavior == state.resumeBehavior) {
                    onAction(SettingsAction.SetResume(behavior))
                }
            }
            BlackDivider()
            SectionHeader(stringResource(R.string.settings_gestures))
            ToggleRow(
                title = stringResource(R.string.settings_seek_while_dragging),
                summary = stringResource(R.string.settings_seek_while_dragging_desc),
                checked = state.seekWhileDragging,
                onCheckedChange = { onAction(SettingsAction.SetSeekWhileDragging(it)) },
            )
            BlackDivider()
            SectionHeader(stringResource(R.string.settings_new_badge))
            NewVideoPolicy.ALLOWED_WINDOWS_DAYS.forEach { days ->
                val label = stringResource(if (days == 1) R.string.settings_new_badge_day else R.string.settings_new_badge_days, days)
                Choice(label, days == state.newBadgeDays) { onAction(SettingsAction.SetNewBadgeDays(days)) }
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, summary: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = OnBlack)
            Text(summary, style = MaterialTheme.typography.bodySmall, color = OnBlackMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = Accent,
                uncheckedThumbColor = OnBlackMuted,
                uncheckedTrackColor = Surface1,
                uncheckedBorderColor = Divider,
            ),
        )
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.RadioButton, onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = Divider))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = OnBlack, modifier = Modifier.padding(start = 16.dp))
    }
}

private fun ResumeBehavior.labelRes(): Int = when (this) {
    ResumeBehavior.ASK -> R.string.resume_ask
    ResumeBehavior.AUTO -> R.string.resume_auto
    ResumeBehavior.NEVER -> R.string.resume_never
}
