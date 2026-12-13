package dev.blackout.player.feature.library.components

import dev.blackout.player.data.media.MediaFileActions
import dev.blackout.player.data.media.RenameOutcome
import dev.blackout.player.domain.model.MediaKeys
import dev.blackout.player.domain.model.VideoItem
import dev.blackout.player.domain.repository.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Multi-select and file actions for the video lists (CLAUDE.md §5.1.4), shared by the folder-videos and search
 * ViewModels. Holds no Android UI types; `PendingIntent`s are only handed through to the screen, which launches them.
 *
 * @param visibleVideos the videos currently listed, used to turn selected ids back into items.
 */
class VideoActionsController(
    private val scope: CoroutineScope,
    private val files: MediaFileActions,
    private val progress: ProgressRepository,
    private val visibleVideos: () -> List<VideoItem>,
) {
    private val _state = MutableStateFlow(VideoActionsUiState())
    val state: StateFlow<VideoActionsUiState> = _state.asStateFlow()

    private val _effects = Channel<VideoActionsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    /** The rename waiting for the user's consent, retried once it is granted. */
    private var pendingRename: Pair<VideoItem, String>? = null
    /** Videos in the delete confirmation that is showing. */
    private var pendingDeleteItems: List<VideoItem> = emptyList()

    private fun selected(): List<VideoItem> {
        val ids = _state.value.selection.ids
        return visibleVideos().filter { it.id in ids }
    }

    fun onAction(action: VideoActionsAction) {
        when (action) {
            is VideoActionsAction.LongPress -> _state.update { it.copy(selection = it.selection.longPress(action.video.id)) }
            is VideoActionsAction.Toggle -> _state.update { it.copy(selection = it.selection.toggle(action.video.id)) }
            VideoActionsAction.SelectAll ->
                _state.update { it.copy(selection = it.selection.selectAll(visibleVideos().map(VideoItem::id))) }
            VideoActionsAction.ClearSelection -> _state.update { it.copy(selection = it.selection.cleared()) }
            is VideoActionsAction.Prune -> _state.update { it.copy(selection = it.selection.pruned(action.visibleIds)) }
            is VideoActionsAction.MarkWatched -> markWatched(action.watched)
            VideoActionsAction.Share -> {
                val uris = selected().map { it.uri }
                if (uris.isNotEmpty()) scope.launch { _effects.send(VideoActionsEffect.Share(uris)) }
            }
            VideoActionsAction.Delete -> {
                val items = selected()
                if (items.isEmpty()) return
                pendingDeleteItems = items
                // Always confirmed by the system dialog (§5.1.4): nothing is deleted until the user approves.
                _state.update { it.copy(pendingDelete = files.deleteRequest(items)) }
            }
            is VideoActionsAction.DeleteResult -> onDeleteResult(action.confirmed)
            VideoActionsAction.ShowInfo -> selected().singleOrNull()?.let(::showInfo)
            VideoActionsAction.StartRename -> selected().singleOrNull()?.let { video ->
                _state.update { it.copy(renameFor = video, renameError = null) }
            }
            is VideoActionsAction.Rename -> rename(action.video, action.newName)
            is VideoActionsAction.RenameConsentResult -> {
                _state.update { it.copy(pendingRenameConsent = null) }
                val pending = pendingRename
                pendingRename = null
                if (action.granted && pending != null) rename(pending.first, pending.second)
            }
            VideoActionsAction.DismissDialog -> {
                pendingRename = null
                _state.update { it.copy(infoFor = null, info = null, renameFor = null, renameError = null) }
            }
        }
    }

    private fun showInfo(video: VideoItem) {
        _state.update { it.copy(infoFor = video, info = null) }
        scope.launch {
            val info = files.info(video)
            _state.update { if (it.infoFor?.id == video.id) it.copy(info = info) else it }
        }
    }

    private fun markWatched(watched: Boolean) {
        val items = selected()
        if (items.isEmpty()) return
        scope.launch {
            progress.setWatched(items.map { MediaKeys.forMediaStoreId(it.id) to it.durationMs }, watched)
            _state.update { it.copy(selection = it.selection.cleared()) }
            _effects.send(VideoActionsEffect.MarkedWatched(items.size, watched))
        }
    }

    private fun onDeleteResult(confirmed: Boolean) {
        val items = pendingDeleteItems
        pendingDeleteItems = emptyList()
        _state.update { it.copy(pendingDelete = null) }
        if (!confirmed || items.isEmpty()) return
        scope.launch {
            // The system has deleted the files; forget their progress so a new file with the same id starts fresh.
            progress.delete(items.map { MediaKeys.forMediaStoreId(it.id) })
            _state.update { it.copy(selection = it.selection.cleared()) }
            _effects.send(VideoActionsEffect.Deleted(items.size))
        }
    }

    private fun rename(video: VideoItem, newName: String) {
        scope.launch {
            when (val outcome = files.rename(video, newName)) {
                RenameOutcome.Done -> {
                    _state.update { it.copy(renameFor = null, renameError = null, selection = it.selection.cleared()) }
                    _effects.send(VideoActionsEffect.Renamed(newName))
                }
                is RenameOutcome.NeedsConsent -> {
                    pendingRename = video to newName
                    _state.update { it.copy(pendingRenameConsent = outcome.intent, renameError = null) }
                }
                RenameOutcome.NameTaken -> _state.update { it.copy(renameError = RenameError.NAME_TAKEN) }
                RenameOutcome.Failed -> _state.update { it.copy(renameError = RenameError.FAILED) }
            }
        }
    }
}
