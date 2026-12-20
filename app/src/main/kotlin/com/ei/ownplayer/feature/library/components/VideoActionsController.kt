package com.ei.ownplayer.feature.library.components

import com.ei.ownplayer.data.media.MediaFileActions
import com.ei.ownplayer.data.media.RenameOutcome
import com.ei.ownplayer.data.media.TransferOutcome
import com.ei.ownplayer.domain.model.DestinationPolicy
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.domain.model.TransferProgress
import com.ei.ownplayer.domain.model.MediaKeys
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.repository.ProgressRepository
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
    /** Every video in the library, to list the folders a copy or move can go to. */
    private val allVideos: () -> List<VideoItem> = visibleVideos,
) {
    private val _state = MutableStateFlow(VideoActionsUiState())
    val state: StateFlow<VideoActionsUiState> = _state.asStateFlow()

    private val _effects = Channel<VideoActionsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    /** The rename waiting for the user's consent, retried once it is granted. */
    private var pendingRename: Pair<VideoItem, String>? = null
    /** Videos in the delete confirmation that is showing. */
    private var pendingDeleteItems: List<VideoItem> = emptyList()

    /** The running copy or move, so Cancel can stop it. */
    private var transferJob: kotlinx.coroutines.Job? = null
    /** What a transfer waiting for consent was doing, so it can be retried once the user agrees. */
    private var pendingTransfer: Triple<TransferKind, List<VideoItem>, String>? = null
    /** The kind and videos waiting while the folder picker is open. */
    private var pickingFor: Pair<TransferKind, List<VideoItem>>? = null
    /** Videos copied by a move through the picker, whose originals are in the delete confirmation. */
    private var pendingMoveItems: List<VideoItem> = emptyList()
    private var pendingMoveFolder: String = ""
    private var pendingMoveFailed: Int = 0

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
                _state.update {
                    it.copy(infoFor = null, info = null, renameFor = null, renameError = null, chooseDestinationFor = null, destinations = emptyList())
                }
            }
            is VideoActionsAction.StartTransfer -> {
                val items = selected()
                if (items.isEmpty() || _state.value.transfer != null) return
                _state.update {
                    it.copy(
                        chooseDestinationFor = action.kind,
                        destinations = DestinationPolicy.folders(allVideos(), items, action.kind),
                    )
                }
            }
            is VideoActionsAction.ChooseDestination -> {
                val kind = _state.value.chooseDestinationFor ?: return
                _state.update { it.copy(chooseDestinationFor = null, destinations = emptyList()) }
                transfer(kind, selected(), action.path)
            }
            VideoActionsAction.PickOtherLocation -> {
                val kind = _state.value.chooseDestinationFor ?: return
                pickingFor = kind to selected()
                _state.update { it.copy(chooseDestinationFor = null, destinations = emptyList(), pickingFolder = true) }
            }
            is VideoActionsAction.FolderPicked -> {
                _state.update { it.copy(pickingFolder = false) }
                val (kind, items) = pickingFor ?: return
                pickingFor = null
                val tree = action.tree ?: return // backed out: nothing happens, the selection stays
                // A folder on phone storage that MediaStore accepts keeps the fast path (a move keeps progress).
                val mapped = DestinationPolicy.pathFromDocumentId(files.treeDocumentId(tree))
                    ?.takeIf { DestinationPolicy.isAllowed(kind, it) }
                if (mapped != null) transfer(kind, items, mapped) else transferToTree(kind, items, tree)
            }
            is VideoActionsAction.MoveDeleteResult -> onMoveDeleteResult(action.confirmed)
            VideoActionsAction.CancelTransfer -> transferJob?.cancel()
            is VideoActionsAction.TransferConsentResult -> {
                _state.update { it.copy(pendingTransferConsent = null) }
                val pending = pendingTransfer
                pendingTransfer = null
                if (action.granted && pending != null) transfer(pending.first, pending.second, pending.third)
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

    private fun transfer(kind: TransferKind, items: List<VideoItem>, destPath: String) {
        if (items.isEmpty() || transferJob?.isActive == true) return
        val folderName = destPath.trimEnd('/').substringAfterLast('/')
        transferJob = scope.launch {
            _state.update { it.copy(transfer = TransferProgress(kind, 1, items.size, items.first().name)) }
            var lastCompleted = 0
            try {
                val outcome = files.transfer(kind, items, destPath) { p ->
                    lastCompleted = p.completed
                    _state.update { it.copy(transfer = p) }
                }
                when (outcome) {
                    is TransferOutcome.Done -> {
                        _state.update { it.copy(selection = it.selection.cleared()) }
                        _effects.send(VideoActionsEffect.Transferred(kind, outcome.done, outcome.failed, folderName))
                    }
                    is TransferOutcome.NeedsConsent -> {
                        pendingTransfer = Triple(kind, items, destPath)
                        _state.update { it.copy(pendingTransferConsent = outcome.intent) }
                    }
                    TransferOutcome.NoSpace -> _effects.send(VideoActionsEffect.TransferNoSpace(kind))
                    // Only the folder-picker path produces a delete confirmation; this path never does.
                    TransferOutcome.Failed, is TransferOutcome.NeedsDeleteConfirmation ->
                        _effects.send(VideoActionsEffect.TransferFailed(kind))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Cancel keeps what was already finished; a half-written copy was removed by the file layer.
                _state.update { it.copy(selection = it.selection.cleared()) }
                scope.launch { _effects.send(VideoActionsEffect.TransferCancelled(kind, lastCompleted)) }
                throw e
            } finally {
                _state.update { it.copy(transfer = null) }
            }
        }
    }

    /** Copy or move into a folder from the system picker; a move ends in a delete confirmation for the originals. */
    private fun transferToTree(kind: TransferKind, items: List<VideoItem>, tree: android.net.Uri) {
        if (items.isEmpty() || transferJob?.isActive == true) return
        transferJob = scope.launch {
            _state.update { it.copy(transfer = TransferProgress(kind, 1, items.size, items.first().name)) }
            var lastCompleted = 0
            try {
                val folder = files.treeFolderName(tree)
                when (val outcome = files.transferToTree(kind, items, tree) { p ->
                    lastCompleted = p.completed
                    _state.update { it.copy(transfer = p) }
                }) {
                    is TransferOutcome.Done -> {
                        _state.update { it.copy(selection = it.selection.cleared()) }
                        _effects.send(VideoActionsEffect.Transferred(kind, outcome.done, outcome.failed, folder))
                    }
                    is TransferOutcome.NeedsDeleteConfirmation -> {
                        pendingMoveItems = outcome.copied
                        pendingMoveFolder = folder
                        pendingMoveFailed = outcome.failed
                        _state.update { it.copy(pendingMoveDelete = outcome.intent) }
                    }
                    TransferOutcome.NoSpace -> _effects.send(VideoActionsEffect.TransferNoSpace(kind))
                    else -> _effects.send(VideoActionsEffect.TransferFailed(kind))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                _state.update { it.copy(selection = it.selection.cleared()) }
                scope.launch { _effects.send(VideoActionsEffect.TransferCancelled(kind, lastCompleted)) }
                throw e
            } finally {
                _state.update { it.copy(transfer = null) }
            }
        }
    }

    /** The user answered the delete confirmation of a move through the picker. */
    private fun onMoveDeleteResult(confirmed: Boolean) {
        val items = pendingMoveItems
        val folder = pendingMoveFolder
        val failed = pendingMoveFailed
        pendingMoveItems = emptyList()
        pendingMoveFailed = 0
        _state.update { it.copy(pendingMoveDelete = null) }
        if (items.isEmpty()) return
        scope.launch {
            _state.update { it.copy(selection = it.selection.cleared()) }
            if (confirmed) {
                // The originals are gone; forget their progress so a new file with the same id starts fresh.
                progress.delete(items.map { MediaKeys.forMediaStoreId(it.id) })
                _effects.send(VideoActionsEffect.Transferred(TransferKind.MOVE, items.size, failed, folder))
            } else {
                // Copies exist, originals stay: say so rather than pretend it was a move.
                _effects.send(VideoActionsEffect.MoveKeptOriginals(items.size, folder))
            }
        }
    }
}
