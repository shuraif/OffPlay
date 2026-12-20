package com.ei.ownplayer.playback

import android.app.PendingIntent
import android.content.Intent
import com.ei.ownplayer.MainActivity
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.util.EventLogger
import android.content.pm.ApplicationInfo
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import com.ei.ownplayer.core.di.ApplicationScope
import com.ei.ownplayer.data.settings.AfterVideoEnds
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.data.settings.SettingsRepository
import com.ei.ownplayer.domain.repository.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/** Owns the one ExoPlayer and its MediaSession. The UI talks to it through a `MediaController`. */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var progressRepository: ProgressRepository
    @Inject @ApplicationScope lateinit var writeScope: CoroutineScope

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var session: MediaSession? = null
    private var ticker: ProgressTicker? = null
    private var decoderMode = DecoderMode.HARDWARE_FIRST
    private val boost = AudioBoostController()
    @Volatile private var keepBoost = false

    /** Boost resets to 0 when playback ends or the player empties, unless "Keep boost" is on (§5.2.3). */
    private val resetBoost = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && !keepBoost) boost.setGain(0)
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            if (timeline.isEmpty && !keepBoost) boost.setGain(0)
        }
    }

    private val stopWhenEmpty = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = session?.player ?: return
            if (playbackState == Player.STATE_IDLE && p.mediaItemCount == 0) stopSelf()
        }
    }

    override fun onCreate() {
        super.onCreate()
        // One tiny DataStore read so the very first player is already built in the user's decoder mode.
        val prefs = runBlocking { settings.settings.first() }
        decoderMode = prefs.decoderMode
        val player = PlayerFactory.build(this, decoderMode, prefs.preferredAudioLang).also(::attachDebugLogger)
        ticker = ProgressTicker(progressRepository, serviceScope, writeScope) {
            writeScope.launch { settings.addCompletedPlayback() }
        }.also { it.attach(player) }
        player.addListener(stopWhenEmpty)
        player.addListener(resetBoost)
        boost.attach(player)
        keepBoost = prefs.keepBoost
        afterVideoEnds = prefs.afterVideoEnds
        serviceScope.launch {
            settings.settings.collect {
                keepBoost = it.keepBoost
                applyAfterVideoEnds(it.afterVideoEnds)
            }
        }
        session = MediaSession.Builder(this, player)
            .setCallback(SessionCallback())
            .setSessionActivity(openAppIntent()) // tapping the media notification returns to the player
            .build()
        applyAfterVideoEnds(afterVideoEnds) // now that the player is reachable through the session
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /** What the player does at the end of a video (Settings → Playback → When a video ends). */
    @Volatile private var afterVideoEnds = AfterVideoEnds.PLAY_NEXT

    /**
     * "Play the next video" lets the queue move on by itself; "Stop" and "Back to list" pause on the last frame of
     * every video instead, so the screen can show Replay (Stop) or leave (Back to list) rather than the next video
     * starting. It is set on the service's player because a controller cannot, and it is carried over when the player
     * is rebuilt for a decoder change.
     */
    private fun applyAfterVideoEnds(choice: AfterVideoEnds) {
        afterVideoEnds = choice
        (session?.player as? ExoPlayer)?.pauseAtEndOfMediaItems = choice != AfterVideoEnds.PLAY_NEXT
    }

    /** Brings the existing task (with the player screen) to the front; MainActivity is `singleTask`. */
    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Swiping OwnPlay away from Recents ends playback, background audio included: persist, then stop.
        ticker?.flush()
        pauseAllPlayersAndStopSelf()
    }

    override fun onDestroy() {
        ticker?.flush()
        ticker?.detach()
        ticker = null
        boost.detach()
        session?.run {
            player.removeListener(stopWhenEmpty)
            player.removeListener(resetBoost)
            player.release()
            release()
        }
        session = null
        serviceScope.cancel()
        super.onDestroy()
    }

    /** Swaps in a freshly built player, preserving queue, position, tracks, speed and play state (§5.4). */
    private fun rebuildPlayer(mode: DecoderMode) {
        val current = session ?: return
        if (mode == decoderMode) return
        val old = current.player as ExoPlayer
        ticker?.flush()

        val items = List(old.mediaItemCount) { old.getMediaItemAt(it) }
        val index = old.currentMediaItemIndex
        val position = old.currentPosition
        val playWhenReady = old.playWhenReady
        val speed = old.playbackParameters
        val tracks = old.trackSelectionParameters
        val repeat = old.repeatMode
        val seekParameters = old.seekParameters

        val replacement = PlayerFactory.build(this, mode).also(::attachDebugLogger)
        replacement.trackSelectionParameters = tracks
        replacement.repeatMode = repeat
        replacement.pauseAtEndOfMediaItems = afterVideoEnds != AfterVideoEnds.PLAY_NEXT
        replacement.setSeekParameters(seekParameters)
        if (items.isNotEmpty()) {
            replacement.setMediaItems(items, index, position)
            replacement.playbackParameters = speed
            replacement.prepare()
        }
        replacement.playWhenReady = playWhenReady

        ticker?.detach()
        old.removeListener(stopWhenEmpty)
        old.removeListener(resetBoost)
        current.player = replacement
        replacement.addListener(stopWhenEmpty)
        replacement.addListener(resetBoost)
        boost.attach(replacement)
        ticker?.attach(replacement)
        old.release()
        decoderMode = mode
    }

    /** Debug builds only: logs decoder choice and dropped frames (CLAUDE.md §8: logging only in debug). */
    private fun attachDebugLogger(player: ExoPlayer) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) player.addAnalyticsListener(EventLogger())
    }

    private inner class SessionCallback : MediaSession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            // Only our own UI and the system media UI may control playback.
            val trusted = controller.packageName == packageName ||
                session.isMediaNotificationController(controller) ||
                controller.isTrusted
            if (!trusted) return MediaSession.ConnectionResult.reject()
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommands.SET_DECODER_MODE)
                .add(SessionCommands.SET_SEEK_MODE)
                .add(SessionCommands.SET_AUDIO_BOOST)
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: android.os.Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == SessionCommands.SET_DECODER_MODE.customAction &&
                controller.packageName == packageName
            ) {
                val mode = SessionCommands.readDecoderMode(args)
                    ?: return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE))
                rebuildPlayer(mode)
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            if (customCommand.customAction == SessionCommands.SET_SEEK_MODE.customAction &&
                controller.packageName == packageName
            ) {
                val mode = SessionCommands.readSeekMode(args)
                    ?: return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE))
                (session.player as? ExoPlayer)?.setSeekParameters(
                    when (mode) {
                        SeekMode.DEFAULT -> SeekParameters.DEFAULT
                        SeekMode.CLOSEST_SYNC -> SeekParameters.CLOSEST_SYNC
                        SeekMode.EXACT -> SeekParameters.EXACT
                    },
                )
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            if (customCommand.customAction == SessionCommands.SET_AUDIO_BOOST.customAction &&
                controller.packageName == packageName
            ) {
                val gain = SessionCommands.readGainMb(args)
                    ?: return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_BAD_VALUE))
                val ok = boost.setGain(gain)
                return Futures.immediateFuture(
                    SessionResult(if (ok) SessionResult.RESULT_SUCCESS else SessionResult.RESULT_ERROR_NOT_SUPPORTED),
                )
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
        }

        /** Controller items arrive without a playable URI; restore it from request metadata, `content`/`file` only. */
        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.mapNotNull { item ->
                val uri: Uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri ?: return@mapNotNull null
                if (uri.scheme?.lowercase() !in ALLOWED_SCHEMES) return@mapNotNull null
                // Subtitle files are attached by the UI; only accept readable schemes, like the media URI itself.
                val subtitles = (
                    item.localConfiguration?.subtitleConfigurations?.takeIf { it.isNotEmpty() }
                        ?: SubtitleExtras.read(item.requestMetadata.extras)
                    ).filter { it.uri.scheme?.lowercase() in ALLOWED_SCHEMES }
                item.buildUpon().setUri(uri).setSubtitleConfigurations(subtitles).build()
            }
            return Futures.immediateFuture(ImmutableList.copyOf(resolved))
        }
    }

    private companion object {
        val ALLOWED_SCHEMES = setOf("content", "file")
    }
}
