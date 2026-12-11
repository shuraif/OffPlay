package dev.blackout.player.playback

import androidx.media3.common.C
import androidx.media3.common.Player
import dev.blackout.player.domain.repository.ProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Persists playback progress (CLAUDE.md §5.5): every 5 s while playing, and on pause, transition,
 * end, task removal and before a decoder rebuild. Reads player state synchronously on the main thread,
 * then writes on [writeScope] (single-threaded IO, outlives the service).
 */
class ProgressTicker(
    private val repository: ProgressRepository,
    private val tickScope: CoroutineScope,
    private val writeScope: CoroutineScope,
) : Player.Listener {

    private var player: Player? = null
    private var tickJob: Job? = null
    private val knownDurationsMs = HashMap<String, Long>()
    private val openedKeys = HashSet<String>()

    fun attach(player: Player) {
        this.player = player
        player.addListener(this)
        if (player.isPlaying) startTicking()
    }

    fun detach() {
        tickJob?.cancel()
        tickJob = null
        player?.removeListener(this)
        player = null
    }

    /** Persists the current position immediately. */
    fun flush(ended: Boolean = false) {
        val p = player ?: return
        val item = p.currentMediaItem ?: return
        val duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: knownDurationsMs[item.mediaId] ?: 0L
        record(item.mediaId, p.currentPosition, duration, ended)
    }

    private fun record(key: String, positionMs: Long, durationMs: Long, ended: Boolean) {
        writeScope.launch { repository.record(key, positionMs, durationMs, ended) }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (isPlaying) {
            startTicking()
        } else {
            tickJob?.cancel()
            tickJob = null
            flush()
        }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
        val p = player ?: return
        when (playbackState) {
            Player.STATE_READY -> markOpened(p)
            Player.STATE_ENDED -> flush(ended = true)
        }
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        val leaving = oldPosition.mediaItem ?: return
        val isTransition = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION ||
            (reason == Player.DISCONTINUITY_REASON_REMOVE) ||
            (oldPosition.mediaItemIndex != newPosition.mediaItemIndex)
        if (!isTransition) return
        val duration = knownDurationsMs[leaving.mediaId] ?: 0L
        // Auto-advance reports the item's end as its position; treat as ended so it becomes watched.
        record(leaving.mediaId, oldPosition.positionMs, duration, ended = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION)
    }

    /** First READY of an item records its duration and creates the row that clears its NEW badge. */
    private fun markOpened(p: Player) {
        val item = p.currentMediaItem ?: return
        val duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: return
        knownDurationsMs[item.mediaId] = duration
        if (openedKeys.add(item.mediaId)) {
            writeScope.launch { repository.markOpened(item.mediaId, duration) }
        }
    }

    private fun startTicking() {
        if (tickJob?.isActive == true) return
        tickJob = tickScope.launch {
            while (isActive) {
                delay(TICK_MS)
                flush()
            }
        }
    }

    private companion object {
        const val TICK_MS = 5_000L
    }
}
