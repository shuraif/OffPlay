package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.clickable
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.domain.model.DestinationFolder
import com.ei.ownplayer.domain.model.DestinationPolicy
import com.ei.ownplayer.domain.model.FolderNameResult
import com.ei.ownplayer.domain.model.FolderNameValidator
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.domain.model.TransferProgress
import com.ei.ownplayer.ui.components.BlackDivider
import com.ei.ownplayer.ui.components.BlackSidePanel
import com.ei.ownplayer.ui.components.PanelHeader
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.ErrorRed
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Surface1

/** "Copy to" / "Move to": the folders the selection can go to, plus a row that makes a new folder. */
@Composable
fun DestinationPanel(
    kind: TransferKind,
    count: Int,
    folders: List<DestinationFolder>,
    onChoose: (path: String) -> Unit,
    onOtherLocation: () -> Unit,
    onDismiss: () -> Unit,
) {
    var creating by rememberSaveable { mutableStateOf(false) }
    val title = pluralStringResource(
        if (kind == TransferKind.COPY) R.plurals.copy_to_title else R.plurals.move_to_title,
        count,
        count,
    )
    BlackSidePanel(title = title, onDismiss = onDismiss) {
        PanelHeader(title, onDismiss)
        BlackDivider()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            PanelRow(onClick = { creating = true }) {
                Icon(Icons.Filled.CreateNewFolder, contentDescription = null, tint = Accent)
                Text(
                    stringResource(R.string.transfer_new_folder),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Accent,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
            PanelRow(onClick = onOtherLocation) {
                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = Accent)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(stringResource(R.string.transfer_other_location), style = MaterialTheme.typography.bodyMedium, color = Accent)
                    Text(
                        stringResource(R.string.transfer_other_location_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = OnBlackMuted,
                    )
                }
            }
            BlackDivider()
            if (folders.isEmpty()) {
                Text(
                    stringResource(R.string.transfer_no_folders),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnBlackMuted,
                    modifier = Modifier.padding(16.dp),
                )
            }
            folders.forEachIndexed { index, folder ->
                StaggeredIn(index) {
                PanelRow(onClick = { onChoose(folder.path) }) {
                    Icon(Icons.Filled.Folder, contentDescription = null, tint = OnBlackMuted)
                    Column(Modifier.weight(1f).padding(start = 16.dp)) {
                        Text(folder.name, style = MaterialTheme.typography.bodyMedium, color = OnBlack, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(folder.path, style = MaterialTheme.typography.bodySmall, color = OnBlackMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(folder.videoCount.toString(), style = MaterialTheme.typography.bodySmall, color = OnBlackMuted, modifier = Modifier.padding(start = 8.dp))
                }
                }
            }
        }
    }
    if (creating) {
        NewFolderDialog(
            onCreate = { name -> creating = false; onChoose(DestinationPolicy.newFolderPath(name)) },
            onDismiss = { creating = false },
        )
    }
}

@Composable
private fun PanelRow(onClick: () -> Unit, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Asks for the name of a new folder, made under `Movies/`. The name is checked as it is typed. */
@Composable
private fun NewFolderDialog(onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val result = FolderNameValidator.validate(name)
    val error = when (result) {
        FolderNameResult.InvalidCharacters -> stringResource(R.string.new_folder_error_invalid)
        FolderNameResult.TooLong -> stringResource(R.string.new_folder_error_too_long)
        else -> null
    }
    val submit = { (result as? FolderNameResult.Ok)?.let { onCreate(it.name) } }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface1,
        tonalElevation = 0.dp,
        titleContentColor = OnBlack,
        title = { Text(stringResource(R.string.new_folder_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.new_folder_label)) },
                    supportingText = { Text(error ?: stringResource(R.string.new_folder_hint, DestinationPolicy.NEW_FOLDER_ROOT)) },
                    singleLine = true,
                    isError = error != null,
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
                        errorTextColor = OnBlack,
                        errorSupportingTextColor = ErrorRed,
                        focusedSupportingTextColor = OnBlackMuted,
                        unfocusedSupportingTextColor = OnBlackMuted,
                    ),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { submit() }, enabled = result is FolderNameResult.Ok) {
                Text(stringResource(R.string.new_folder_create), color = if (result is FolderNameResult.Ok) Accent else OnBlackMuted)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = OnBlack) } },
    )
}

/** Shown while files are copied or moved: which file, how far, and Cancel. Cannot be dismissed by a tap outside. */
@Composable
fun TransferProgressDialog(progress: TransferProgress, onCancel: () -> Unit) {
    val verb = if (progress.kind == TransferKind.COPY) R.string.transfer_copying else R.string.transfer_moving
    AlertDialog(
        onDismissRequest = {},
        containerColor = Surface1,
        tonalElevation = 0.dp,
        titleContentColor = OnBlack,
        textContentColor = OnBlackMuted,
        title = { Text(stringResource(verb, progress.fileIndex, progress.fileCount)) },
        text = {
            Column {
                // The next file's name fades in instead of replacing the last one in one frame.
                AnimatedContent(
                    targetState = progress.currentName,
                    transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(120))) },
                    label = "transferFile",
                ) { name -> Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis, color = OnBlack) }
                Spacer(Modifier.size(12.dp))
                val fraction = progress.fraction
                if (fraction != null) {
                    // Progress arrives about ten times a second; easing between those updates keeps the bar moving
                    // smoothly instead of in steps. Skipped when system animations are off.
                    val smooth by animateFloatAsState(fraction, tween(220, easing = LinearEasing), label = "transferFraction")
                    LinearProgressIndicator(progress = { smooth }, color = Accent, trackColor = Divider, modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(color = Accent, trackColor = Divider, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel), color = Accent) } },
    )
}

private const val STAGGER_STEP_MS = 30
private const val STAGGER_MAX_STEPS = 8

/**
 * Fades [content] in and lifts it a few dp when it first appears, a little later for each [index], so a list of rows
 * arrives one after another. The delay stops growing after [STAGGER_MAX_STEPS] rows, so a long list never makes the
 * last row wait. Plays once per appearance; skipped when system animations are off.
 */
@Composable
private fun StaggeredIn(index: Int, content: @Composable () -> Unit) {
    val shown = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown.value = true }
    val delay = minOf(index, STAGGER_MAX_STEPS) * STAGGER_STEP_MS
    val alpha by animateFloatAsState(if (shown.value) 1f else 0f, tween(180, delayMillis = delay), label = "rowAlpha")
    val liftPx = with(LocalDensity.current) { 8.dp.toPx() }
    val lift by animateFloatAsState(if (shown.value) 0f else liftPx, tween(220, delayMillis = delay), label = "rowLift")
    Box(Modifier.graphicsLayer { this.alpha = alpha; translationY = lift }) { content() }
}
