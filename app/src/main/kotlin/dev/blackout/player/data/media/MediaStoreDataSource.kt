package dev.blackout.player.data.media

import android.content.ContentResolver
import android.content.ContentUris
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import dev.blackout.player.core.common.DispatcherProvider
import dev.blackout.player.domain.model.VideoItem
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Queries `MediaStore.Video` and exposes it as a self-refreshing [Flow]. MediaStore is the source of truth. */
@Singleton
class MediaStoreDataSource @Inject constructor(
    private val contentResolver: ContentResolver,
    private val dispatchers: DispatcherProvider,
) {
    private val collection: Uri = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    private val manualRefresh = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits the full list immediately, then again (debounced 500 ms) whenever the collection changes. */
    @OptIn(ExperimentalCoroutinesApi::class, kotlinx.coroutines.FlowPreview::class)
    fun observeVideos(): Flow<List<VideoItem>> =
        merge(contentChanges().debounce(OBSERVER_DEBOUNCE_MS), manualRefresh)
            .onStart { emit(Unit) }
            .conflate()
            .map { queryVideos() }
            .flowOn(dispatchers.io)

    suspend fun refresh() {
        manualRefresh.emit(Unit)
    }

    private fun contentChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        contentResolver.registerContentObserver(collection, /* notifyForDescendants = */ true, observer)
        awaitClose { contentResolver.unregisterContentObserver(observer) }
    }

    suspend fun queryVideos(): List<VideoItem> = withContext(dispatchers.io) {
        val result = ArrayList<VideoItem>()
        val selection = "${MediaStore.Video.Media.DURATION} > 0 AND ${MediaStore.Video.Media.IS_PENDING} = 0"
        val cursor = try {
            contentResolver.query(collection, PROJECTION, selection, null, null)
        } catch (_: SecurityException) {
            // Permission not granted (or only partially granted on API 34+): treat as "no access".
            null
        } ?: return@withContext emptyList()

        cursor.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val bucketIdCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
            val bucketNameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            val pathCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.RELATIVE_PATH)
            val durationCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val widthCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val addedCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val relativePath = c.getString(pathCol).orEmpty()
                result += VideoItem(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id).toString(),
                    name = c.getString(nameCol).orEmpty(),
                    folderId = c.getLong(bucketIdCol),
                    folderName = c.getString(bucketNameCol)?.takeIf { it.isNotBlank() } ?: UNKNOWN_FOLDER,
                    folderPath = relativePath,
                    durationMs = c.getLong(durationCol),
                    width = c.getInt(widthCol),
                    height = c.getInt(heightCol),
                    sizeBytes = c.getLong(sizeCol),
                    dateAddedSec = c.getLong(addedCol),
                    mimeType = c.getString(mimeCol).orEmpty(),
                )
            }
        }
        result
    }

    private companion object {
        const val OBSERVER_DEBOUNCE_MS = 500L
        const val UNKNOWN_FOLDER = "Unknown"

        val PROJECTION = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.BUCKET_ID,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.RELATIVE_PATH,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATE_MODIFIED,
            MediaStore.Video.Media.MIME_TYPE,
        )
    }
}
