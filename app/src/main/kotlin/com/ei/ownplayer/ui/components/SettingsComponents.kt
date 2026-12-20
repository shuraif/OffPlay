package com.ei.ownplayer.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Black
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnAccent
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Surface1

/**
 * Material 3 settings building blocks in the AMOLED palette (CLAUDE.md §7): a section title, a rounded `#0D0D0D` card
 * that groups rows, rows with a leading icon in an accent-tinted circle, and a single-choice dialog.
 */
@Composable
fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = Accent,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Surface1,
            border = BorderStroke(1.dp, Divider),
            tonalElevation = 0.dp,
        ) {
            Column(content = content)
        }
    }
}

/** A thin inset divider between rows of one group. */
@Composable
fun SettingsRowDivider() {
    HorizontalDivider(color = Divider, thickness = 1.dp, modifier = Modifier.padding(start = 72.dp))
}

@Composable
private fun RowIcon(icon: ImageVector) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(Accent.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun RowText(title: String, summary: String?, modifier: Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.bodyLarge, color = OnBlack)
        if (summary != null) {
            // The current value ("Off", "Audio only", "The player shows the time left...") fades to its new text instead
            // of swapping in one frame, and the row eases to its new height. Skipped when system animations are off.
            AnimatedContent(
                targetState = summary,
                transitionSpec = { fadeIn(tween(180, delayMillis = 60)).togetherWith(fadeOut(tween(120))) },
                label = "settingSummary",
            ) { text -> Text(text, style = MaterialTheme.typography.bodyMedium, color = OnBlackMuted) }
        }
    }
}

/** A row that opens a choice; [value] is the current choice, shown under the title. */
@Composable
fun SettingsChoiceRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        RowText(title, value, Modifier.weight(1f).padding(horizontal = 16.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = OnBlackMuted)
    }
}

/** An on/off row; the whole row toggles, not just the switch (48 dp+ target). */
@Composable
fun SettingsSwitchRow(icon: ImageVector, title: String, summary: String?, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        RowText(title, summary, Modifier.weight(1f).padding(horizontal = 16.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = OnAccent,
                checkedTrackColor = Accent,
                checkedBorderColor = Accent,
                uncheckedThumbColor = OnBlackMuted,
                uncheckedTrackColor = Black,
                uncheckedBorderColor = Divider,
            ),
        )
    }
}

/** A single-choice dialog: each option has a label and an optional one-line description. */
@Composable
fun <T> SettingsChoiceDialog(
    title: String,
    options: List<Triple<T, String, String?>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        tonalElevation = 0.dp,
        titleContentColor = OnBlack,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { (value, label, description) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) })
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = OnBlackMuted),
                        )
                        Column(Modifier.padding(start = 16.dp)) {
                            Text(label, style = MaterialTheme.typography.bodyLarge, color = OnBlack)
                            if (description != null) {
                                Text(description, style = MaterialTheme.typography.bodySmall, color = OnBlackMuted)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(dismissLabel, color = Accent) } },
    )
}
