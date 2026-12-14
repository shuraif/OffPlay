package dev.blackout.player.feature.player.sheets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.OnBlackMuted

/**
 * A 48 dp+ radio row; disabled rows are greyed with a [reason] underneath (§5.3.1 "Unsupported by device").
 * [dense] is the tighter variant for side panels: still 48 dp to touch, smaller text and padding.
 */
@Composable
fun RadioRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
    reason: String? = null,
    dense: Boolean = false,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (dense) 48.dp else 56.dp)
            .clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = if (dense) 4.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
            colors = RadioButtonDefaults.colors(
                selectedColor = Accent,
                unselectedColor = Divider,
                disabledSelectedColor = Divider,
                disabledUnselectedColor = Divider,
            ),
        )
        Column(Modifier.padding(start = if (dense) 12.dp else 16.dp)) {
            Text(
                label,
                style = if (dense) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
                color = if (enabled) OnBlack else OnBlackMuted,
            )
            if (reason != null) Text(reason, style = MaterialTheme.typography.bodySmall, color = OnBlackMuted)
        }
    }
}
