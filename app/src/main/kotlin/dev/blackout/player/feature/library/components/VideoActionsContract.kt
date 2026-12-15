package dev.blackout.player.feature.library.components

import android.app.PendingIntent
import androidx.compose.runtime.Immutable
import dev.blackout.player.domain.model.FileInfo
import dev.blackout.player.domain.model.VideoItem
import dev.blackout.player.domain.model.VideoSelection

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
}

/** One-shot results the screen shows as a snackbar, or hands to another app. */
sealed interface VideoActionsEffect {
    data class Renamed(val newName: String) : VideoActionsEffect
    data class Deleted(val count: Int) : VideoActionsEffect
    data class MarkedWatched(val count: Int, val watched: Boolean) : VideoActionsEffect
    /** Content URIs to share; the screen opens the system share sheet. */
    data class Share(val uris: List<String>) : VideoActionsEffect
}
