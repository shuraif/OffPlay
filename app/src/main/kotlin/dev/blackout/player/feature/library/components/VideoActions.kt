package dev.blackout.player.feature.library.components

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import dev.blackout.player.R

/**
 * Renders the selection side effects: system delete and rename consent dialogs, the share sheet, info and rename
 * dialogs, Back to leave selection mode, and the result snackbars. The ViewModel owns all state.
 */
@Composable
fun VideoActionsHost(
    state: VideoActionsUiState,
    visibleIds: Set<Long>,
    effects: kotlinx.coroutines.flow.Flow<VideoActionsEffect>,
    snackbar: SnackbarHostState,
    onAction: (VideoActionsAction) -> Unit,
) {
    val context = LocalContext.current
    val renameConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onAction(VideoActionsAction.RenameConsentResult(result.resultCode == Activity.RESULT_OK))
    }
    val deleteConsent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        onAction(VideoActionsAction.DeleteResult(result.resultCode == Activity.RESULT_OK))
    }
    LaunchedEffect(state.pendingRenameConsent) {
        state.pendingRenameConsent?.let { renameConsent.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }
    LaunchedEffect(state.pendingDelete) {
        state.pendingDelete?.let { deleteConsent.launch(IntentSenderRequest.Builder(it.intentSender).build()) }
    }
    // The list changes after a delete or rename: keep the selection to what is still listed.
    LaunchedEffect(visibleIds) { onAction(VideoActionsAction.Prune(visibleIds)) }
    BackHandler(enabled = state.selection.isActive) { onAction(VideoActionsAction.ClearSelection) }

    // Counts are only known when an effect arrives, so plurals are resolved then, with the real number.
    val resources = context.resources
    val shareTitle = stringResource(R.string.share_title)
    LaunchedEffect(effects) {
        effects.collect { effect ->
            when (effect) {
                is VideoActionsEffect.Renamed -> snackbar.showSnackbar(resources.getString(R.string.rename_done, effect.newName))
                is VideoActionsEffect.Deleted ->
                    snackbar.showSnackbar(resources.getQuantityString(R.plurals.deleted_count, effect.count, effect.count))
                is VideoActionsEffect.MarkedWatched -> {
                    val plural = if (effect.watched) R.plurals.marked_watched_count else R.plurals.marked_unwatched_count
                    snackbar.showSnackbar(resources.getQuantityString(plural, effect.count, effect.count))
                }
                is VideoActionsEffect.Share -> context.startActivity(Intent.createChooser(shareIntent(effect.uris), shareTitle))
            }
        }
    }

    if (state.infoFor != null) FileInfoDialog(state.info, onDismiss = { onAction(VideoActionsAction.DismissDialog) })
    state.renameFor?.let { video ->
        val error = when (state.renameError) {
            RenameError.NAME_TAKEN -> stringResource(R.string.rename_error_exists)
            RenameError.FAILED -> stringResource(R.string.rename_error_failed)
            null -> null
        }
        RenameDialog(
            originalName = video.name,
            serverError = error,
            onRename = { onAction(VideoActionsAction.Rename(video, it)) },
            onDismiss = { onAction(VideoActionsAction.DismissDialog) },
        )
    }
}

/** `ACTION_SEND` for one video, `ACTION_SEND_MULTIPLE` for several; read access is granted to the receiving app only. */
private fun shareIntent(uris: List<String>): Intent {
    val parsed = uris.map(Uri::parse)
    return if (parsed.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, parsed.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(parsed))
    }.apply {
        type = "video/*"
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
