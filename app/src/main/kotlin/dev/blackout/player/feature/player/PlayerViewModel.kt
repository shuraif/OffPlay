package dev.blackout.player.feature.player

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.blackout.player.core.di.ApplicationScope
import dev.blackout.player.data.media.ExternalMediaResolver
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.data.settings.ResumeBehavior
import dev.blackout.player.data.settings.SettingsRepository
import dev.blackout.player.domain.model.ExternalLaunch
import dev.blackout.player.domain.model.MediaKeys
import dev.blackout.player.domain.model.PlaybackRequest
import dev.blackout.player.domain.model.PlaybackRequests
import dev.blackout.player.domain.model.ResumePolicy
import dev.blackout.player.domain.repository.LibraryRepository
import dev.blackout.player.domain.repository.ProgressRepository
import dev.blackout.player.domain.usecase.GetVideosInFolderUseCase
import dev.blackout.player.feature.player.gesture.BrightnessMath
import dev.blackout.player.feature.player.gesture.LevelKind
import dev.blackout.player.feature.player.gesture.SeekThrottle
import dev.blackout.player.navigation.PlayerRoute
import dev.blackout.player.playback.PlayerConnection
import dev.blackout.player.playback.PlayerError
import dev.blackout.player.playback.PlayerErrors
import dev.blackout.player.playback.SeekMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val connection: PlayerConnection,
    private val library: LibraryRepository,
    private val progress: ProgressRepository,
    private val settings: SettingsRepository,
    private val resolver: ExternalMediaResolver,
    private val getVideos: GetVideosInFolderUseCase,
    @ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<PlayerRoute>()

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    /** The controller the surface renders. Exposed as a media3 `Player`; the service owns playback truth. */
    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    private val _effects = Channel<PlayerEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var hideJob: Job? = null
    private var dragging = false
    private var sheetOpen = false
    private var pendingResumeMs: Long? = null
    private var indicatorHideJob: Job? = null
    private var scrubHideJob: Job? = null
    private var seekModeResetJob: Job? = null
    private var scrubbing = false
    private var seekWhileDragging = true
    private val seekThrottle = SeekThrottle(LIVE_SEEK_INTERVAL_MS)
    private var scrubStartMs = 0L
    private var liveSeeked = false
    private var resumeAfterScrub = false
    private var rememberBrightness = true

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = syncFrom(player)

        override fun onPlayerError(error: PlaybackException) {
            val p = _player.value ?: return
            val videoMime = p.currentTracks.groups
                .firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }
                ?.getTrackFormat(0)?.sampleMimeType
            val hardware = _state.value.decoderMode == DecoderMode.HARDWARE_FIRST
            val hasAudio = p.currentTracks.groups.any { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
            _state.update {
                it.copy(
                    error = PlayerErrors.fromErrorCode(error.errorCode, hardware, videoMime),
                    audioOnlyAvailable = hasAudio,
                    controlsVisible = true,
                )
            }
        }
    }

    init {
        viewModelScope.launch { start() }
        viewModelScope.launch {
            while (isActive) {
                delay(POSITION_POLL_MS)
                val p = _player.value ?: continue
                if (!dragging && !scrubbing && p.playbackState != Player.STATE_IDLE) {
                    _state.update { it.copy(positionMs = p.currentPosition, bufferedMs = p.bufferedPosition) }
                }
            }
        }
    }

    private suspend fun start() {
        try {
            val prefs = settings.settings.first()
            rememberBrightness = prefs.rememberBrightness
            seekWhileDragging = prefs.seekWhileDragging
            _state.update {
                it.copy(
                    decoderMode = prefs.decoderMode,
                    // lastBrightness is -1 until the user has set one; then there is nothing to restore.
                    restoredBrightness = prefs.lastBrightness.takeIf { v -> prefs.rememberBrightness && v >= 0f },
                )
            }

            val request = buildRequest(prefs.videoSort) ?: return fail(PlayerError.FileUnreadable)
            val controller = connection.connect()
            _player.value = controller
            controller.addListener(listener)
            // Track selection lives in the service player and survives screens: undo "audio only" from a prior video.
            controller.trackSelectionParameters = controller.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
                .build()

            val startPosition = decideStartPosition(request, prefs.resumeBehavior)
            controller.setMediaItems(request.queue.map(::toMediaItem), request.startIndex, startPosition.positionMs)
            controller.prepare()
            if (startPosition.promptMs != null) {
                pendingResumeMs = startPosition.promptMs
                controller.pause()
                _state.update { it.copy(resumePromptMs = startPosition.promptMs) }
            } else {
                controller.play()
                startPosition.resumedFromMs?.let { _effects.send(PlayerEffect.Resumed(it)) }
            }
            syncFrom(controller)
            scheduleHide()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            fail(PlayerError.Generic)
        }
    }

    private fun fail(error: PlayerError) = _state.update { it.copy(isLoading = false, error = error) }

    private suspend fun buildRequest(videoSort: dev.blackout.player.domain.model.VideoSort): PlaybackRequest? {
        val all = library.observeVideos().first()
        val externalUri = route.externalUri
        if (externalUri == null) {
            return PlaybackRequests.fromLibrary(getVideos(all, route.folderId, videoSort), route.videoId)
        }
        val info = resolver.resolve(externalUri)
        // Siblings need MediaStore access; without READ_MEDIA_VIDEO the list is simply empty (single item).
        val folderId = MediaKeys.mediaStoreVideoId(externalUri)?.let { id -> all.firstOrNull { it.id == id }?.folderId }
        val siblings = folderId?.let { getVideos(all, it, videoSort) }.orEmpty()
        val launch = ExternalLaunch(externalUri, route.title, route.startPositionMs.takeIf { it > 0 })
        return PlaybackRequests.fromExternal(launch, info.displayName, info.sizeBytes, siblings)
    }

    private data class StartPosition(val positionMs: Long, val promptMs: Long?, val resumedFromMs: Long?)

    private suspend fun decideStartPosition(request: PlaybackRequest, behavior: ResumeBehavior): StartPosition {
        // A caller-supplied position (file managers) always wins over saved progress.
        if (route.startPositionMs > 0) return StartPosition(route.startPositionMs, null, null)
        val saved = progress.get(request.start.mediaKey) ?: return StartPosition(C.TIME_UNSET, null, null)
        val duration = saved.durationMs.takeIf { it > 0 } ?: request.start.durationMs
        val resume = ResumePolicy.resumePosition(saved.positionMs, duration) ?: return StartPosition(C.TIME_UNSET, null, null)
        return when (behavior) {
            ResumeBehavior.NEVER -> StartPosition(C.TIME_UNSET, null, null)
            ResumeBehavior.AUTO -> StartPosition(resume, null, resume)
            ResumeBehavior.ASK -> StartPosition(C.TIME_UNSET, resume, null)
        }
    }

    private fun toMediaItem(entry: dev.blackout.player.domain.model.QueueEntry): MediaItem {
        val uri = Uri.parse(entry.uri)
        return MediaItem.Builder()
            .setMediaId(entry.mediaKey)
            .setUri(uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.title).build())
            .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
            .build()
    }

    private fun syncFrom(p: Player) {
        val duration = p.duration.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L
        _state.update {
            it.copy(
                isLoading = p.playbackState == Player.STATE_BUFFERING && it.error == null,
                isPlaying = p.isPlaying,
                isEnded = p.playbackState == Player.STATE_ENDED,
                title = p.mediaMetadata.title?.toString() ?: it.title,
                durationMs = duration,
                positionMs = if (dragging || scrubbing) it.positionMs else p.currentPosition,
                bufferedMs = p.bufferedPosition,
                hasPrevious = p.hasPreviousMediaItem(),
                hasNext = p.hasNextMediaItem(),
                videoWidth = p.videoSize.width,
                videoHeight = p.videoSize.height,
                // A successful state clears a previous error (e.g. after switching decoder).
                error = if (p.playerError == null && p.playbackState != Player.STATE_IDLE) null else it.error,
                controlsVisible = if (p.playbackState == Player.STATE_ENDED) true else it.controlsVisible,
            )
        }
        if (p.isPlaying) scheduleHide()
    }

    fun onAction(action: PlayerAction) {
        val p = _player.value
        when (action) {
            PlayerAction.TogglePlay -> p?.let {
                if (it.playbackState == Player.STATE_ENDED) it.seekTo(0)
                if (it.isPlaying) it.pause() else it.play()
                showControls()
            }
            PlayerAction.ToggleControls ->
                if (_state.value.controlsVisible) hideControls() else showControls()
            PlayerAction.Next -> p?.seekToNextMediaItem().also { showControls() }
            PlayerAction.Previous -> p?.let { prev ->
                // Standard player behaviour: restart the item first, go back only near the start.
                if (prev.currentPosition > RESTART_THRESHOLD_MS || !prev.hasPreviousMediaItem()) prev.seekTo(0)
                else prev.seekToPreviousMediaItem()
                showControls()
            }
            is PlayerAction.SeekBy -> p?.let {
                val target = (it.currentPosition + action.deltaMs).coerceIn(0L, _state.value.durationMs.takeIf { d -> d > 0 } ?: Long.MAX_VALUE)
                it.seekTo(target)
                _state.update { s -> s.copy(positionMs = target) }
                showControls()
            }
            is PlayerAction.SeekTo -> p?.let {
                it.seekTo(action.positionMs)
                _state.update { s -> s.copy(positionMs = action.positionMs) }
                showControls()
            }
            is PlayerAction.Dragging -> {
                dragging = action.active
                if (action.active) hideJob?.cancel() else scheduleHide()
            }
            is PlayerAction.SheetOpen -> {
                sheetOpen = action.open
                if (action.open) hideJob?.cancel() else scheduleHide()
            }
            is PlayerAction.SetDecoder -> setDecoder(action.mode, persist = true)
            PlayerAction.TrySoftwareDecoder -> setDecoder(DecoderMode.SOFTWARE_PREFERRED, persist = false)
            PlayerAction.PlayAudioOnly -> p?.let {
                it.trackSelectionParameters = it.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
                _state.update { s -> s.copy(error = null) }
                it.prepare()
                it.play()
            }
            PlayerAction.StartOver -> p?.seekTo(0)
            PlayerAction.ResumeFromPrompt -> resolvePrompt(resume = true)
            PlayerAction.DeclineResumePrompt -> resolvePrompt(resume = false)
            is PlayerAction.BrightnessGesture -> showLevel(LevelKind.BRIGHTNESS, action.fraction)
            is PlayerAction.VolumeGesture -> showLevel(LevelKind.VOLUME, action.fraction)
            PlayerAction.LevelGestureEnded -> scheduleIndicatorHide()
            is PlayerAction.ScrubChanged -> onScrubChanged(action.targetMs, action.deltaMs)
            is PlayerAction.ScrubCommit -> onScrubCommit(action.targetMs)
            PlayerAction.ScrubCancelled -> onScrubEnd(commitTo = null)
            // Fired while the screen is closing, when viewModelScope is about to be cancelled: write from the app scope.
            is PlayerAction.PersistBrightness -> if (rememberBrightness) {
                appScope.launch { settings.setLastBrightness(action.fraction) }
            }
        }
    }

    /** Preview pill follows the finger; nothing is seeked until release (the "seek while dragging" setting is off). */
    private fun onScrubChanged(targetMs: Long, deltaMs: Long) {
        scrubHideJob?.cancel()
        seekModeResetJob?.cancel()
        val p = _player.value
        if (!scrubbing) {
            scrubbing = true
            scrubStartMs = targetMs - deltaMs
            liveSeeked = false
            seekThrottle.reset()
            hideJob?.cancel() // never auto-hide the controls mid-gesture
            viewModelScope.launch { connection.setSeekMode(SeekMode.CLOSEST_SYNC) }
            // Hold playback while the picture is being scrubbed so audio does not stutter between seeks.
            if (seekWhileDragging && p != null && p.isPlaying) {
                resumeAfterScrub = true
                p.pause()
            }
        }
        // Live preview: the frame follows the finger, at most one seek per 100 ms.
        if (seekWhileDragging && p != null && seekThrottle.shouldSeek(System.nanoTime() / NANOS_PER_MS)) {
            p.seekTo(targetMs)
            liveSeeked = true
        }
        _state.update { it.copy(scrub = ScrubState(targetMs, deltaMs), positionMs = targetMs) }
    }

    private fun onScrubCommit(targetMs: Long) = onScrubEnd(commitTo = targetMs)

    /** On release: exact seek for frame accuracy, then back to DEFAULT; the pill lingers 600 ms (§5.2.4). */
    private fun onScrubEnd(commitTo: Long?) {
        val p = _player.value
        scrubbing = false
        if (commitTo != null && p != null) {
            viewModelScope.launch {
                connection.setSeekMode(SeekMode.EXACT)
                p.seekTo(commitTo)
                // Restore DEFAULT once the seek has been issued; the next scrub switches it again anyway.
                seekModeResetJob = launch {
                    delay(SEEK_MODE_RESET_MS)
                    connection.setSeekMode(SeekMode.DEFAULT)
                }
            }
        } else {
            // Cancelled: a live preview may have moved the picture, so return to where the drag began.
            if (liveSeeked && p != null) p.seekTo(scrubStartMs)
            viewModelScope.launch { connection.setSeekMode(SeekMode.DEFAULT) }
        }
        if (resumeAfterScrub) {
            resumeAfterScrub = false
            p?.play()
        }
        liveSeeked = false
        scrubHideJob?.cancel()
        scrubHideJob = viewModelScope.launch {
            delay(SCRUB_HIDE_MS)
            _state.update { it.copy(scrub = null) }
        }
        scheduleHide()
    }

    private fun showLevel(kind: LevelKind, fraction: Float) {
        indicatorHideJob?.cancel()
        val percent = BrightnessMath.percent(fraction)
        _state.update {
            it.copy(
                levelIndicator = LevelIndicatorState(kind, percent),
                brightnessChangedByUser = it.brightnessChangedByUser || kind == LevelKind.BRIGHTNESS,
            )
        }
    }

    /** Indicator fades 800 ms after the finger lifts (§5.2.2). */
    private fun scheduleIndicatorHide() {
        indicatorHideJob?.cancel()
        indicatorHideJob = viewModelScope.launch {
            delay(INDICATOR_HIDE_MS)
            _state.update { it.copy(levelIndicator = null) }
        }
    }

    private fun resolvePrompt(resume: Boolean) {
        val p = _player.value ?: return
        val at = pendingResumeMs
        pendingResumeMs = null
        _state.update { it.copy(resumePromptMs = null) }
        if (resume && at != null) p.seekTo(at)
        p.play()
    }

    /** Rebuilds the service player in [mode], keeping position/tracks/speed/play state (§5.4). */
    private fun setDecoder(mode: DecoderMode, persist: Boolean) {
        viewModelScope.launch {
            if (persist) settings.setDecoderMode(mode)
            if (connection.setDecoderMode(mode)) {
                _state.update { it.copy(decoderMode = mode, error = null) }
                _effects.send(PlayerEffect.DecoderChanged(mode))
            }
        }
    }

    private fun showControls() {
        _state.update { it.copy(controlsVisible = true) }
        scheduleHide()
    }

    private fun hideControls() {
        hideJob?.cancel()
        _state.update { it.copy(controlsVisible = false) }
    }

    /** Auto-hide after 3.5 s; never while dragging, with a sheet/prompt open, paused, or on error. */
    private fun scheduleHide() {
        hideJob?.cancel()
        hideJob = viewModelScope.launch {
            delay(AUTO_HIDE_MS)
            val s = _state.value
            if (!dragging && !sheetOpen && s.isPlaying && s.error == null && s.resumePromptMs == null) {
                _state.update { it.copy(controlsVisible = false) }
            }
        }
    }

    override fun onCleared() {
        _player.value?.removeListener(listener)
        _player.value = null
        connection.release()
        super.onCleared()
    }

    private companion object {
        const val POSITION_POLL_MS = 250L
        const val AUTO_HIDE_MS = 3_500L
        const val RESTART_THRESHOLD_MS = 3_000L
        const val INDICATOR_HIDE_MS = 800L
        const val SCRUB_HIDE_MS = 600L
        const val LIVE_SEEK_INTERVAL_MS = 100L
        const val NANOS_PER_MS = 1_000_000L
        const val SEEK_MODE_RESET_MS = 1_000L
    }
}
