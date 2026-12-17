package com.ei.ownplayer.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Surface1

/** Dropdown menu pinned to the AMOLED palette (CLAUDE.md §7.2): `#0D0D0D` container, no tonal elevation. */
@Composable
fun BlackDropdownMenu(expanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        border = BorderStroke(1.dp, Divider),
        content = content,
    )
}

@Composable
fun BlackMenuItem(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        enabled = enabled,
        colors = MenuDefaults.itemColors(textColor = OnBlack, disabledTextColor = OnBlackMuted),
    )
}
