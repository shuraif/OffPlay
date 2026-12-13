package dev.blackout.player.playback

import android.content.ContentResolver
import android.net.Uri
import dev.blackout.player.core.common.DispatcherProvider
import dev.blackout.player.domain.model.PartialFile
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Injectable, off-main-thread wrapper over [PartialFileProbe] for the player's ViewModel. */
@Singleton
class PartialFileDetector @Inject constructor(
    contentResolver: ContentResolver,
    private val dispatchers: DispatcherProvider,
) {
    private val probe = PartialFileProbe(contentResolver)

    /** The sizes when [uri] is a truncated MKV, otherwise `null`. Only `content://` and `file://` are read. */
    suspend fun check(uri: String): PartialFile? = withContext(dispatchers.io) { probe.probe(Uri.parse(uri)) }
}
