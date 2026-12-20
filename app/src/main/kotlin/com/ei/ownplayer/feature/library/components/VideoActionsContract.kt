package com.ei.ownplayer.feature.library.components

import android.app.PendingIntent
import androidx.compose.runtime.Immutable
import com.ei.ownplayer.domain.model.DestinationFolder
import com.ei.ownplayer.domain.model.FileInfo
import com.ei.ownplayer.domain.model.TransferKind
import com.ei.ownplayer.domain.model.TransferProgress
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.domain.model.VideoSelection

enum class RenameError { NAME_TAKEN, FAILED }

@Immutable
data class VideoActionsUiState(
    /** Multi-select (CLAUDE.md §5.1.4). Selection mode is on while anything is selected. */
    val selection: VideoSelection = VideoSelection(),
    val infoFor: VideoItem? = null,
    /** Loaded details for [infoFor]; `null` while still reading. */
    val info: FileInfo? = null,
    val renameFor: VideoItem? = null,
    val renameError: RenameError? = null,
    /** Non-null when the system must ask the user before OwnPlay may rename someone else's file. */
    val pendingRenameConsent: PendingIntent? = null,
    /** Non-null while the system delete confirmation should be shown. */
    val pendingDelete: PendingIntent? = null,
    /** Non-null while the "choose a folder" panel for Copy or Move is open. */
    val chooseDestinationFor: TransferKind? = null,
    /** The folders the open panel offers, already filtered for the selection. */
    val destinations: List<DestinationFolder> = emptyList(),
    /** Non-null while a copy or move runs; the screen shows a progress dialog with Cancel. */
    val transfer: TransferProgress? = null,
    /** Non-null when the system must ask before OwnPlay may move files it does not own. */
    val pendingTransferConsent: PendingIntent? = null,
    /** True while the system folder picker should be launched (the "Other location" row was tapped). */
    val pickingFolder: Boolean = false,
    /** Non-null while the system asks to delete the originals of a move through the folder picker. */
    val pendingMoveDelete: PendingIntent? = null,
)

sealed interface VideoActionsAction {
    /** Long-press: starts a selection, or toggles the item when one is running. */
    data class LongPress(val video: VideoItem) : VideoActionsAction
    /** Tap while selecting: toggles the item. */
    data class Toggle(val video: VideoItem) : VideoActionsAction
    data object SelectAll : VideoActionsAction
    data object ClearSelection : VideoActionsAction
    /** The list changed (deleted, renamed, re-sorted): drop selected ids that are gone. */
    data class Prune(val visibleIds: Set<Long>) : VideoActionsAction
    data class MarkWatched(val watched: Boolean) : VideoActionsAction
    data object Share : VideoActionsAction
    data object Delete : VideoActionsAction
    data class DeleteResult(val confirmed: Boolean) : VideoActionsAction
    /** View info / Rename act on the single selected video. */
    data object ShowInfo : VideoActionsAction
    data object StartRename : VideoActionsAction
    data class Rename(val video: VideoItem, val newName: String) : VideoActionsAction
    data class RenameConsentResult(val granted: Boolean) : VideoActionsAction
    data object DismissDialog : VideoActionsAction
    /** Copy / Move button: opens the folder panel. */
    data class StartTransfer(val kind: TransferKind) : VideoActionsAction
    /** A folder was picked in the panel (an existing one, or the path of a new one). */
    data class ChooseDestination(val path: String) : VideoActionsAction
    /** "Other location…" in the panel: open the system folder picker. */
    data object PickOtherLocation : VideoActionsAction
    /** The picker closed: the chosen folder, or `null` if the user backed out. */
    data class FolderPicked(val tree: android.net.Uri?) : VideoActionsAction
    /** The delete confirmation for a move through the picker was answered. */
    data class MoveDeleteResult(val confirmed: Boolean) : VideoActionsAction
    data object CancelTransfer : VideoActionsAction
    data class TransferConsentResult(val granted: Boolean) : VideoActionsAction
}

/** One-shot results the screen shows as a snackbar, or hands to another app. */
sealed interface VideoActionsEffect {
    data class Renamed(val newName: String) : VideoActionsEffect
    data class Deleted(val count: Int) : VideoActionsEffect
    data class MarkedWatched(val count: Int, val watched: Boolean) : VideoActionsEffect
    data class Transferred(val kind: TransferKind, val done: Int, val failed: Int, val folderName: String) : VideoActionsEffect
    /** A move through the picker was copied, but the user kept the originals. */
    data class MoveKeptOriginals(val count: Int, val folderName: String) : VideoActionsEffect
    data class TransferNoSpace(val kind: TransferKind) : VideoActionsEffect
    data class TransferFailed(val kind: TransferKind) : VideoActionsEffect
    data class TransferCancelled(val kind: TransferKind, val done: Int) : VideoActionsEffect
    /** Content URIs to share; the screen opens the system share sheet. */
    data class Share(val uris: List<String>) : VideoActionsEffect
}
