package dev.blackout.player.feature.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.domain.model.SortDirection
import dev.blackout.player.ui.components.BlackBottomSheet
import dev.blackout.player.ui.components.SectionHeader
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.OnBlack

/**
 * Generic sort picker. Tapping the selected field flips direction; tapping another field selects it with its
 * default direction.
 */
@Composable
fun <F> SortSheet(
    fields: List<F>,
    selected: F,
    direction: SortDirection,
    label: @Composable (F) -> String,
    onSelect: (field: F, direction: SortDirection) -> Unit,
    defaultDirection: (F) -> SortDirection,
    onDismiss: () -> Unit,
) {
    BlackBottomSheet(onDismiss = onDismiss) {
        SectionHeader(stringResource(R.string.sort_title))
        fields.forEach { field ->
            val isSelected = field == selected
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable {
                        val next = if (isSelected) direction.toggled() else defaultDirection(field)
                        onSelect(field, next)
                    }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label(field),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSelected) Accent else OnBlack,
                    modifier = Modifier.weight(1f),
                )
                if (isSelected) {
                    Icon(
                        imageVector = if (direction == SortDirection.ASC) Icons.Filled.ArrowUpward else Icons.Filled.ArrowDownward,
                        contentDescription = stringResource(
                            if (direction == SortDirection.ASC) R.string.cd_sort_ascending else R.string.cd_sort_descending,
                        ),
                        tint = Accent,
                    )
                }
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.navigationBarsPadding().padding(bottom = 16.dp))
    }
}
