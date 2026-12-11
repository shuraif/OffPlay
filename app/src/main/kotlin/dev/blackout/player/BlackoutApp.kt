package dev.blackout.player

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.video.VideoFrameDecoder
import dagger.hilt.android.HiltAndroidApp
import okio.Path.Companion.toPath

@HiltAndroidApp
class BlackoutApp : Application(), SingletonImageLoader.Factory {

    /** Local video frames only: no network fetcher is on the classpath (CLAUDE.md §3.4). */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.20).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("thumbnails").absolutePath.toPath())
                    .maxSizeBytes(THUMBNAIL_DISK_CACHE_BYTES)
                    .build()
            }
            .build()

    private companion object {
        const val THUMBNAIL_DISK_CACHE_BYTES = 128L * 1024 * 1024
    }
}
