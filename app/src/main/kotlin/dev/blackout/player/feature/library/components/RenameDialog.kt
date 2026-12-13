package dev.blackout.player.feature.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.domain.model.RenameResult
import dev.blackout.player.domain.model.RenameValidator
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.ErrorRed
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.OnBlackMuted
import dev.blackout.player.ui.theme.Surface1

/**
 * Rename: the field holds the name without its extension (pre-selected) and the extension is always kept.
 * [serverError] is a message from the last attempt (name taken / failed), shown under the field.
 */
@Composable
fun RenameDialog(
    originalName: String,
    serverError: String?,
    onRename: (fullName: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val base = RenameValidator.baseName(originalName)
    var field by rememberSaveable(originalName, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(base, selection = TextRange(0, base.length)))
    }
    val result = RenameValidator.validate(field.text, originalName)
    val error = when (result) {
        RenameResult.Blank -> stringResource(R.string.rename_error_blank)
        RenameResult.InvalidCharacters -> stringResource(R.string.rename_error_invalid)
        RenameResult.TooLong -> stringResource(R.string.rename_error_too_long)
        else -> serverError
    }
    val submit = { (result as? RenameResult.Ok)?.let { onRename(it.fullName) } }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val ext = originalName.substringAfterLast('.', "").takeIf { '.' in originalName && it.isNotEmpty() }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        tonalElevation = 0.dp,
        titleContentColor = OnBlack,
        title = { Text(stringResource(R.string.rename_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = field,
                    onValueChange = { field = it },
                    label = { Text(stringResource(R.string.rename_label)) },
                    singleLine = true,
                    isError = error != null && field.text.isNotEmpty(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = OnBlack,
                        unfocusedTextColor = OnBlack,
                        focusedBorderColor = Accent,
                        unfocusedBorderColor = Divider,
                        focusedLabelColor = Accent,
                        unfocusedLabelColor = OnBlackMuted,
                        cursorColor = Accent,
                        errorBorderColor = ErrorRed,
                        errorLabelColor = ErrorRed,
                    ),
                    modifier = Modifier.focusRequester(focus),
                )
                val hint = error ?: ext?.let { stringResource(R.string.rename_extension_kept, ".$it") }
                if (hint != null) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (error != null) ErrorRed else OnBlackMuted,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }, enabled = result is RenameResult.Ok) {
                Text(stringResource(R.string.action_rename), color = if (result is RenameResult.Ok) Accent else OnBlackMuted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = Accent) } },
    )
}
