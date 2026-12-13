package dev.blackout.player.data.media

import android.app.PendingIntent
import android.app.RecoverableSecurityException
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.MetadataRetriever
import dev.blackout.player.core.common.DispatcherProvider
import dev.blackout.player.core.common.awaitOnMain
import dev.blackout.player.domain.model.FileInfo
import dev.blackout.player.domain.model.StreamInfo
import dev.blackout.player.domain.model.StreamKind
import dev.blackout.player.domain.model.VideoItem
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RenameOutcome {
    data object Done : RenameOutcome

    /** The app does not own the file: the user must approve via this system dialog, then the rename is retried. */
    data class NeedsConsent(val intent: PendingIntent) : RenameOutcome

    data object NameTaken : RenameOutcome
    data object Failed : RenameOutcome
}

/** "View info" and "Rename" for library videos. MediaStore is the source of truth, so both go through it. */
@Singleton
class MediaFileActions @Inject constructor(
    @ApplicationContext private val context: Context,
    private val contentResolver: ContentResolver,
    private val dispatchers: DispatcherProvider,
) {
    /**
     * Reads container and stream details with Media3's own extractors, the same ones playback uses. The platform
     * `MediaExtractor` was tried first and silently drops streams the device cannot decode (AC-3, SRT in MKV, ...), so
     * the dialog listed fewer tracks than the file has. Never throws; unreadable parts stay empty.
     */
    suspend fun info(video: VideoItem): FileInfo {
        val base = FileInfo(
            name = video.name,
            path = video.folderPath.ifBlank { null },
            sizeBytes = video.sizeBytes,
            durationMs = video.durationMs,
            mimeType = video.mimeType.ifBlank { null },
            dateAddedSec = video.dateAddedSec,
        )
        val groups = try {
            withContext(dispatchers.main) {
                MetadataRetriever.Builder(context, MediaItem.fromUri(video.uri)).build().use { it.retrieveTrackGroups().awaitOnMain(context) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return base // unreadable or unsupported container: show what MediaStore knows
        }
        val streams = (0 until groups.length).flatMap { g ->
            val group = groups[g]
            (0 until group.length).map { t -> stream(group.getFormat(t)) }
        }
        return base.copy(streams = streams)
    }

    private fun stream(format: Format): StreamInfo {
        val mime = if (format.sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) format.codecs ?: format.sampleMimeType else format.sampleMimeType
        val kind = when (MimeTypes.getTrackType(mime)) {
            C.TRACK_TYPE_VIDEO -> StreamKind.VIDEO
            C.TRACK_TYPE_AUDIO -> StreamKind.AUDIO
            C.TRACK_TYPE_TEXT -> StreamKind.SUBTITLE
            else -> StreamKind.OTHER
        }
        return StreamInfo(
            kind = kind,
            mimeType = mime,
            language = format.language?.takeIf { it.isNotBlank() && it != "und" },
            width = format.width.coerceAtLeast(0),
            height = format.height.coerceAtLeast(0),
            frameRate = format.frameRate.takeIf { it > 0f } ?: 0f,
            bitrate = format.bitrate.takeIf { it > 0 } ?: 0,
            channels = format.channelCount.coerceAtLeast(0),
            sampleRate = format.sampleRate.coerceAtLeast(0),
        )
    }

    /** Renames a MediaStore video in place, keeping its folder. [newName] must already be validated. */
    suspend fun rename(video: VideoItem, newName: String): RenameOutcome = withContext(dispatchers.io) {
        val uri = Uri.parse(video.uri)
        if (nameTaken(video, newName)) return@withContext RenameOutcome.NameTaken
        try {
            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newName) }
            if (contentResolver.update(uri, values, null, null) > 0) RenameOutcome.Done else RenameOutcome.Failed
        } catch (e: RecoverableSecurityException) {
            RenameOutcome.NeedsConsent(e.userAction.actionIntent)
        } catch (_: SecurityException) {
            // Not ours and not recoverable from the exception: ask for write access explicitly (Android 11+).
            RenameOutcome.NeedsConsent(MediaStore.createWriteRequest(contentResolver, listOf(uri)))
        } catch (_: IllegalStateException) {
            // MediaStore refuses a name that already exists in the folder.
            RenameOutcome.NameTaken
        } catch (_: IllegalArgumentException) {
            RenameOutcome.Failed
        }
    }

    /**
     * A system confirmation for deleting [videos] (CLAUDE.md §5.1.4: delete is always confirmed by the system dialog).
     * Nothing is deleted until the user approves it; the result is delivered to the activity result launcher.
     */
    fun deleteRequest(videos: List<VideoItem>): PendingIntent =
        MediaStore.createDeleteRequest(contentResolver, videos.map { Uri.parse(it.uri) })

    private fun nameTaken(video: VideoItem, newName: String): Boolean = try {
        contentResolver.query(
            MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL),
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns._ID} != ?",
            arrayOf(video.folderPath, newName, video.id.toString()),
            null,
        )?.use { it.count > 0 } ?: false
    } catch (_: SecurityException) {
        false
    }
}

