package com.ei.ownplayer.feature.player

import android.net.Uri
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import com.ei.ownplayer.feature.player.gesture.TutorialPolicy
import com.ei.ownplayer.feature.player.gesture.TutorialSteps
import com.ei.ownplayer.feature.player.gesture.TutorialStep
import com.ei.ownplayer.feature.player.gesture.TutorialProgress
import com.ei.ownplayer.feature.player.gesture.TutorialEvent
import com.ei.ownplayer.feature.player.surface.AspectMode
import com.ei.ownplayer.feature.player.surface.VideoRotation
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import com.ei.ownplayer.core.common.DispatcherProvider
import com.ei.ownplayer.core.di.ApplicationScope
import com.ei.ownplayer.data.media.ExternalMediaResolver
import com.ei.ownplayer.data.media.SubtitleSidecarFinder
import com.ei.ownplayer.R
import com.ei.ownplayer.data.settings.AspectButton
import com.ei.ownplayer.data.settings.AfterVideoEnds
import com.ei.ownplayer.data.settings.BackgroundPlay
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.data.settings.ResumeBehavior
import com.ei.ownplayer.data.settings.Settings
import com.ei.ownplayer.data.settings.SettingsRepository
import com.ei.ownplayer.data.settings.UnlockMode
import com.ei.ownplayer.domain.model.ExternalLaunch
import com.ei.ownplayer.domain.model.MediaKeys
import com.ei.ownplayer.domain.model.PlaybackRequest
import com.ei.ownplayer.domain.model.PlaybackRequests
import com.ei.ownplayer.domain.model.QueueEntry
import com.ei.ownplayer.domain.model.ResumePolicy
import com.ei.ownplayer.domain.model.TrackChoices
import com.ei.ownplayer.domain.model.TrackOption
import com.ei.ownplayer.domain.model.VideoSort
import com.ei.ownplayer.domain.repository.LibraryRepository
import com.ei.ownplayer.domain.repository.ProgressRepository
import com.ei.ownplayer.domain.usecase.GetVideosInFolderUseCase
import com.ei.ownplayer.feature.player.gesture.BrightnessMath
import com.ei.ownplayer.feature.player.gesture.LevelKind
import com.ei.ownplayer.feature.player.gesture.SeekThrottle
import com.ei.ownplayer.feature.player.gesture.TapZone
import com.ei.ownplayer.feature.player.gesture.ZoomValues
import com.ei.ownplayer.navigation.PlayerRoute
import com.ei.ownplayer.playback.AudioBoostMath
import com.ei.ownplayer.playback.BackgroundPolicy
import com.ei.ownplayer.playback.PartialFileDetector
import com.ei.ownplayer.playback.PlayerConnection
import com.ei.ownplayer.playback.PlayerError
import com.ei.ownplayer.playback.PlayerErrors
import com.ei.ownplayer.playback.SeekMode
import com.ei.ownplayer.playback.SubtitleExtras
import com.ei.ownplayer.playback.SystemVolume
import com.ei.ownplayer.playback.TrackIds
import com.ei.ownplayer.playback.TrackMapper
import com.ei.ownplayer.playback.subtitle.ExternalSubtitleRepository
import com.ei.ownplayer.playback.subtitle.LoadedSubtitle
import com.ei.ownplayer.playback.subtitle.SubtitleLoadResult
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
import kotlin.math.roundToInt

@HiltViewModel
class PlayerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val connection: PlayerConnection,
    private val library: LibraryRepository,
    private val progress: ProgressRepository,
    private val settings: SettingsRepository,
    private val resolver: ExternalMediaResolver,
    private val getVideos: GetVideosInFolderUseCase,
    private val volume: SystemVolume,
    private val subtitleFiles: ExternalSubtitleRepository,
    private val sidecars: SubtitleSidecarFinder,
    private val partialFiles: PartialFileDetector,
    @ApplicationScope private val appScope: CoroutineScope,
    private val dispatchers: DispatcherProvider,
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
    private var pendingResumeMs: Long? = null
    private var indicatorHideJob: Job? = null
    private var scrubHideJob: Job? = null
    private var seekModeResetJob: Job? = null
    private var doubleTapHideJob: Job? = null
    private var aspectLabelJob: Job? = null
    private var unlockHideJob: Job? = null
    private var subtitleDelayJob: Job? = null
    private var scrubbing = false
    private var seekWhileDragging = true
    private val seekThrottle = SeekThrottle(LIVE_SEEK_INTERVAL_MS)
    private var scrubStartMs = 0L
    private var liveSeeked = false
    private var resumeAfterScrub = false
    private var rememberBrightness = true
    private var rememberSpeed = false
    private var defaultSpeed = 1f
    private var keepBoost = false
    /** What happens when a video ends (see [AfterVideoEnds]). */
    private var afterVideoEnds = AfterVideoEnds.PLAY_NEXT
    /** The video is paused on its last frame because of the "When a video ends" choice (the player is still READY). */
    private var pausedAtItemEnd = false
    /** "Back to list" has already asked the screen to leave; the last video can raise both end signals. */
    private var leaveRequested = false

    /** True when the current video has played to its end, whether the player reports ENDED or only paused there. */
    private fun atEnd(p: Player) = p.playbackState == Player.STATE_ENDED || pausedAtItemEnd

    /** "Back to list": once a video ends, ask the screen to leave the player (at most once). Not for "Play as audio". */
    private fun leaveIfAsked() {
        if (afterVideoEnds != AfterVideoEnds.BACK_TO_LIST || playAsAudioRequested || leaveRequested) return
        leaveRequested = true
        viewModelScope.launch { _effects.send(PlayerEffect.LeaveAfterEnd) }
    }
    private var boostWarned = false
    private var doubleTapToken = 0L
    private var backgroundPlay = BackgroundPlay.OFF
    /** "Play as audio" was chosen: keep playing in the background whatever the setting says. */
    private var playAsAudioRequested = false
    /** Video was turned off because the app went to the background; turn it back on when it returns. */
    private var videoDisabledForBackground = false

    /** Sideloaded subtitle files for the current media item, by external id (`ext:N`). */
    private val loadedSubtitles = LinkedHashMap<String, LoadedSubtitle>()
    private var nextSubtitleId = 0
    private var subtitleAttachCount = 0
    /** The item whose saved choices were applied, so they are applied once per item. */
    private var choicesAppliedFor: String? = null
    private var currentKey: String? = null
    private var currentDurationMs = 0L
    /** Mirrors the saved flag; the tutorial is offered at most once per session even before the save lands. */
    private var tutorialSeen = true
    /** Was the video playing when the tutorial paused it, and where; restored when the tutorial ends. */
    private var tutorialResumePlayback = false
    private var tutorialStartPositionMs = 0L

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = syncFrom(player)

        override fun onTracksChanged(tracks: Tracks) = onTracks(tracks)

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = onNewItem(mediaItem)

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) leaveIfAsked()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (playWhenReady) {
                pausedAtItemEnd = false
            } else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                // With Stop or Back to list the service pauses at the end of every video, and the player then stays in
                // READY (not ENDED) unless it was the last one, so this is the one signal that covers all of them.
                pausedAtItemEnd = true
                leaveIfAsked()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val p = _player.value ?: return
            val videoMime = p.currentTracks.groups
                .firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }
                ?.getTrackFormat(0)?.sampleMimeType
            val hasAudio = p.currentTracks.groups.any { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
            _state.update {
                it.copy(
                    error = PlayerErrors.fromErrorCode(error.errorCode, it.decoderMode, videoMime),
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
        viewModelScope.launch { settings.settings.collect(::applySettings) }
    }

    private fun applySettings(prefs: Settings) {
        rememberBrightness = prefs.rememberBrightness
        seekWhileDragging = prefs.seekWhileDragging
        rememberSpeed = prefs.rememberSpeed
        defaultSpeed = prefs.defaultSpeed
        keepBoost = prefs.keepBoost
        afterVideoEnds = prefs.afterVideoEnds
        backgroundPlay = prefs.backgroundPlay
        tutorialSeen = prefs.gestureTutorialSeen
        _state.update {
            // A mode from the other set (e.g. Fit while the button now cycles ratios) starts the chosen set over.
            val aspectMode = if (it.aspectMode in AspectMode.setOf(prefs.aspectButton)) it.aspectMode else AspectMode.startOf(prefs.aspectButton)
            it.copy(
                seekStepSec = prefs.seekStepSec,
                aspectButton = prefs.aspectButton,
                timeDisplay = prefs.timeDisplay,
                autoPip = prefs.autoPip,
                aspectMode = aspectMode,
                zoom = if (aspectMode == it.aspectMode) it.zoom else ZoomValues(),
                unlockOnLongPress = prefs.unlockMode == UnlockMode.LONG_PRESS,
                subtitleStyle = SubtitleStyle(prefs.subtitleSize, prefs.subtitleColor, prefs.subtitleEdge, prefs.subtitleBackground),
            )
        }
    }

    private suspend fun start() {
        try {
            val prefs = settings.settings.first()
            applySettings(prefs)
            _state.update {
                it.copy(
                    decoderMode = prefs.decoderMode,
                    // lastBrightness is -1 until the user has set one; then there is nothing to restore.
                    restoredBrightness = prefs.lastBrightness.takeIf { v -> prefs.rememberBrightness && v >= 0f },
                    volumeLevel = volume.currentFraction(),
                )
            }
            subtitleFiles.clear()

            val request = buildRequest(prefs.videoSort) ?: return fail(PlayerError.FileUnreadable)

            // A file cut short plays but cannot seek: ask first, before anything is opened (no audio, no resume).
            partialFiles.check(request.start.uri)?.let { partial ->
                _state.update { it.copy(isLoading = false, partialWarning = partial, title = request.start.title) }
                pendingRequest = request to prefs
                return
            }
            open(request, prefs)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            fail(PlayerError.Generic)
        }
    }

    /** The request waiting behind the partial-file warning. */
    private var pendingRequest: Pair<PlaybackRequest, Settings>? = null

    private fun playPartialAnyway() {
        val (request, prefs) = pendingRequest ?: return
        pendingRequest = null
        _state.update { it.copy(partialWarning = null, isLoading = true) }
        viewModelScope.launch {
            try {
                open(request, prefs)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                fail(PlayerError.Generic)
            }
        }
    }

    private suspend fun open(request: PlaybackRequest, prefs: Settings) {
        val controller = connection.connect()
        _player.value = controller
        controller.addListener(listener)
        // Track selection lives in the service player and survives screens: undo "audio only" from a prior video.
        controller.trackSelectionParameters = controller.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverrides()
            .build()
        // Speed resets on each new video unless "Remember speed" is on (§5.3.3).
        val speed = if (prefs.rememberSpeed) prefs.defaultSpeed else 1f
        controller.playbackParameters = PlaybackParameters(speed, 1f)
        _state.update { it.copy(speed = speed) }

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
        onNewItem(controller.currentMediaItem)
        attachSidecars(request.start)
        syncFrom(controller)
        scheduleHide()
    }

    private fun fail(error: PlayerError) = _state.update { it.copy(isLoading = false, error = error) }

    private suspend fun buildRequest(videoSort: VideoSort): PlaybackRequest? {
        val all = library.observeVideos().first()
        val externalUri = route.externalUri
        if (externalUri == null) {
            return PlaybackRequests.fromLibrary(getVideos(all, route.folderId, videoSort), route.videoId)
        }
        val info = resolver.resolve(externalUri)
        // Siblings need MediaStore access; without the media permission the list is simply empty (single item).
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

    private fun toMediaItem(entry: QueueEntry): MediaItem {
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
        currentDurationMs = duration
        _state.update {
            it.copy(
                isLoading = p.playbackState == Player.STATE_BUFFERING && it.error == null,
                isPlaying = p.isPlaying,
                isEnded = atEnd(p),
                title = p.mediaMetadata.title?.toString() ?: it.title,
                durationMs = duration,
                positionMs = if (dragging || scrubbing) it.positionMs else p.currentPosition,
                bufferedMs = p.bufferedPosition,
                hasPrevious = p.hasPreviousMediaItem(),
                hasNext = p.hasNextMediaItem(),
                videoWidth = p.videoSize.width,
                videoHeight = p.videoSize.height,
                unappliedRotation = unappliedRotation(p),
                speed = p.playbackParameters.speed,
                // A successful state clears a previous error (e.g. after switching decoder).
                error = if (p.playerError == null && p.playbackState != Player.STATE_IDLE) null else it.error,
                controlsVisible = if (atEnd(p) && !it.locked) true else it.controlsVisible,
            )
        }
        if (p.isPlaying) scheduleHide()
        maybeShowTutorial()
    }

    private fun maybeShowTutorial() {
        val s = _state.value
        if (s.tutorial != null) return
        val show = TutorialPolicy.shouldShow(
            seen = tutorialSeen,
            isPlaying = s.isPlaying,
            hasError = s.error != null,
            resumePromptOpen = s.resumePromptMs != null,
            partialWarningOpen = s.partialWarning != null,
            sheetOpen = s.sheet != null,
            locked = s.locked,
        )
        if (!show) return
        tutorialSeen = true // once per session, even if the save at the end is slow
        hideJob?.cancel()
        // Paused for the whole tutorial, so practising scrubs and double-taps does not lose the viewer's place.
        val p = _player.value
        tutorialResumePlayback = p?.isPlaying == true
        tutorialStartPositionMs = p?.currentPosition ?: 0L
        p?.pause()
        _state.update { it.copy(tutorial = TutorialSteps.start(it.unlockOnLongPress), controlsVisible = false) }
    }

    /** A real gesture while the tutorial runs: completes the current step if it is that step's gesture. */
    private fun onTutorialEvent(event: TutorialEvent) {
        val progress = _state.value.tutorial ?: return
        updateTutorial(TutorialSteps.onEvent(progress, event))
    }

    private fun updateTutorial(next: TutorialProgress) {
        if (next.finished) {
            finishTutorial()
            return
        }
        // The aspect step needs the aspect button on screen; every other step teaches on the bare video.
        val showControls = next.current == TutorialStep.ASPECT_LONG_PRESS
        hideJob?.cancel()
        _state.update { it.copy(tutorial = next, controlsVisible = showControls) }
    }

    /** End of the tutorial (last step or Skip): back to where the viewer was, zoom reset, saved as seen. */
    private fun finishTutorial() {
        val p = _player.value
        _state.update { it.copy(tutorial = null, zoom = ZoomValues(), controlsVisible = false) }
        p?.seekTo(tutorialStartPositionMs)
        if (tutorialResumePlayback) p?.play()
        tutorialResumePlayback = false
        viewModelScope.launch { settings.setGestureTutorialSeen(true) }
    }

    // ---------------- new media item: reset per-video state, restore saved choices ----------------

    private fun onNewItem(item: MediaItem?) {
        val key = item?.mediaId ?: return
        if (key == currentKey) return
        currentKey = key
        pausedAtItemEnd = false
        choicesAppliedFor = null
        loadedSubtitles.clear()
        subtitleDelayJob?.cancel()
        _state.update { it.copy(subtitleDelayMs = 0L, subtitleDelaySupported = false, zoom = ZoomValues()) }
        if (!rememberSpeed) _player.value?.let { it.playbackParameters = PlaybackParameters(1f, 1f) }
    }

    /** Looks up the video track's container rotation and asks [VideoRotation] whether the decoder skipped it. */
    private fun unappliedRotation(p: Player): Int {
        val track = p.currentTracks.groups
            .firstOrNull { it.type == C.TRACK_TYPE_VIDEO && it.isSelected }
            ?.let { g -> (0 until g.length).firstOrNull { g.isTrackSelected(it) }?.let { g.getTrackFormat(it) } }
            ?: return 0
        return VideoRotation.unapplied(
            trackWidth = track.width,
            trackHeight = track.height,
            rotationDegrees = track.rotationDegrees,
            renderedWidth = p.videoSize.width,
            renderedHeight = p.videoSize.height,
        )
    }

    private fun onTracks(tracks: Tracks) {
        flagUnplayableVideo(tracks)
        val audio = TrackMapper.audio(tracks)
        val subs = TrackMapper.subtitles(tracks)
        val selectedSub = subs.firstOrNull { it.selected }
        _state.update {
            it.copy(
                audioTracks = audio,
                subtitleTracks = subs,
                subtitlesOff = selectedSub == null,
                subtitleDelaySupported = selectedSub?.external == true,
            )
        }
        val key = currentKey ?: return
        if (choicesAppliedFor != key && tracks.groups.isNotEmpty()) {
            choicesAppliedFor = key
            viewModelScope.launch { restoreChoices(key, tracks) }
        }
    }

    /**
     * With a mandatory decoder the chosen one may be unable to take a video track. Media3 then skips the track without an
     * error, which would leave sound and a black picture. That is reported like any decoder failure, so the user can try
     * the other decoder (or play the audio only).
     */
    private fun flagUnplayableVideo(tracks: Tracks) {
        val video = tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO && it.length > 0 }
        if (video.isEmpty() || video.any { it.isSupported }) return
        val mime = video.first().getTrackFormat(0).sampleMimeType
        val hasAudio = tracks.groups.any { it.type == C.TRACK_TYPE_AUDIO && it.isSupported }
        _state.update {
            if (it.error != null) {
                it
            } else {
                it.copy(
                    error = PlayerError.DecoderFailed(PlayerErrors.codecLabel(mime), it.decoderMode),
                    audioOnlyAvailable = hasAudio,
                    controlsVisible = true,
                )
            }
        }
    }

    /** Re-applies the audio/subtitle choice saved for this video (§5.3.1, §5.5). Embedded tracks only. */
    private suspend fun restoreChoices(key: String, tracks: Tracks) {
        val choices = progress.getChoices(key) ?: return
        val p = _player.value ?: return
        var params = p.trackSelectionParameters
        choices.audioTrackId?.let { id ->
            val audio = TrackMapper.audio(tracks)
            val embedded = audio.filterNot { it.external }
            TrackIds.find(embedded.map { it.language }, id)?.let { i ->
                params = TrackMapper.select(params, tracks, C.TRACK_TYPE_AUDIO, embedded[i])
            }
        }
        when (val id = choices.subtitleTrackId) {
            null -> Unit
            TrackIds.OFF -> params = TrackMapper.select(params, tracks, C.TRACK_TYPE_TEXT, null)
            else -> {
                val embedded = TrackMapper.subtitles(tracks).filterNot { it.external }
                TrackIds.find(embedded.map { it.language }, id)?.let { i ->
                    params = TrackMapper.select(params, tracks, C.TRACK_TYPE_TEXT, embedded[i])
                }
            }
        }
        if (params != p.trackSelectionParameters) p.trackSelectionParameters = params
    }

    private fun saveChoices(transform: (TrackChoices) -> TrackChoices) {
        val key = currentKey ?: return
        val duration = currentDurationMs
        appScope.launch { progress.updateChoices(key, duration, transform) }
    }

    // ---------------- actions ----------------

    fun onAction(action: PlayerAction) {
        val p = _player.value
        when (action) {
            PlayerAction.TogglePlay -> p?.let {
                if (atEnd(it)) it.seekTo(0)
                if (it.isPlaying) it.pause() else it.play()
                showControls()
            }
            PlayerAction.ToggleControls ->
                // During the tutorial a single tap is counted; the steps decide whether the controls show.
                if (_state.value.tutorial != null) onTutorialEvent(TutorialEvent.TAP)
                else if (_state.value.controlsVisible) hideControls() else showControls()
            PlayerAction.Next -> p?.seekToNextMediaItem().also { showControls() }
            PlayerAction.Previous -> p?.let { prev ->
                // Standard player behaviour: restart the item first, go back only near the start.
                if (prev.currentPosition > RESTART_THRESHOLD_MS || !prev.hasPreviousMediaItem()) prev.seekTo(0)
                else prev.seekToPreviousMediaItem()
                showControls()
            }
            is PlayerAction.SeekBy -> p?.let {
                seekBy(it, action.deltaMs)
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
            is PlayerAction.SetDecoder -> setDecoder(action.mode, persist = true)
            // From the error screen: try the other decoder for this video only; the saved choice is not changed.
            is PlayerAction.TryDecoder -> setDecoder(action.mode, persist = false)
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
            is PlayerAction.BrightnessGesture -> {
                showLevel(LevelKind.BRIGHTNESS, BrightnessMath.percent(action.fraction))
                onTutorialEvent(TutorialEvent.BRIGHTNESS)
            }
            is PlayerAction.VolumeGesture -> {
                setVolumeLevel(action.level)
                onTutorialEvent(TutorialEvent.VOLUME)
            }
            PlayerAction.LevelGestureEnded -> scheduleIndicatorHide()
            is PlayerAction.ScrubChanged -> onScrubChanged(action.targetMs, action.deltaMs)
            is PlayerAction.ScrubCommit -> {
                onScrubEnd(commitTo = action.targetMs)
                onTutorialEvent(TutorialEvent.SCRUB)
            }
            PlayerAction.ScrubCancelled -> onScrubEnd(commitTo = null)
            // Fired while the screen is closing, when viewModelScope is about to be cancelled: write from the app scope.
            is PlayerAction.PersistBrightness -> if (rememberBrightness) {
                appScope.launch { settings.setLastBrightness(action.fraction) }
            }
            is PlayerAction.DoubleTap -> {
                // While the tutorial runs the video stays paused: a double-tap in the middle is counted, not acted on.
                if (_state.value.tutorial == null || action.zone != TapZone.CENTER) onDoubleTap(action.zone, action.count)
                onTutorialEvent(if (action.zone == TapZone.CENTER) TutorialEvent.DOUBLE_TAP_CENTER else TutorialEvent.DOUBLE_TAP_SIDE)
            }
            is PlayerAction.ZoomChanged -> _state.update { it.copy(zoom = action.zoom) }
            is PlayerAction.Pinching -> {
                _state.update { it.copy(pinching = action.active) }
                if (!action.active) onTutorialEvent(TutorialEvent.PINCH)
            }
            PlayerAction.ResetZoom -> _state.update { it.copy(zoom = ZoomValues()) }
            PlayerAction.CycleAspect -> cycleAspect()
            PlayerAction.SwitchAspectSet -> {
                switchAspectSet()
                onTutorialEvent(TutorialEvent.ASPECT_LONG_PRESS)
            }
            PlayerAction.Lock -> {
                hideJob?.cancel()
                _state.update { it.copy(locked = true, controlsVisible = false, sheet = null) }
                showUnlock()
            }
            PlayerAction.Unlock -> {
                unlockHideJob?.cancel()
                _state.update { it.copy(locked = false, unlockVisible = false) }
                showControls()
            }
            PlayerAction.LockedTouch -> showUnlock()
            PlayerAction.ToggleRotation -> _state.update {
                // First press flips away from the video's natural orientation; the next one returns to automatic.
                val (w, h) = VideoRotation.displayed(it.videoWidth, it.videoHeight, it.unappliedRotation)
                it.copy(forcedLandscape = VideoRotation.nextForcedLandscape(it.forcedLandscape, w, h))
            }
            PlayerAction.TutorialNext -> _state.value.tutorial?.let { updateTutorial(TutorialSteps.next(it)) }
            PlayerAction.TutorialSkip -> _state.value.tutorial?.let { updateTutorial(TutorialSteps.skipAll(it)) }
            is PlayerAction.OpenSheet -> {
                _state.update { it.copy(sheet = action.sheet) }
                if (action.sheet == null) scheduleHide() else hideJob?.cancel()
            }
            is PlayerAction.SetSpeed -> setSpeed(action.speed)
            is PlayerAction.SelectAudio -> selectTrack(C.TRACK_TYPE_AUDIO, action.option)
            is PlayerAction.SelectSubtitle -> selectTrack(C.TRACK_TYPE_TEXT, action.option)
            is PlayerAction.AddSubtitleFile -> viewModelScope.launch { addSubtitle(action.uri) }
            is PlayerAction.AdjustSubtitleDelay -> setSubtitleDelay(_state.value.subtitleDelayMs + action.deltaMs)
            PlayerAction.ResetSubtitleDelay -> setSubtitleDelay(0L)
            is PlayerAction.SetSubtitleStyle -> setSubtitleStyle(action.style)
            PlayerAction.PlayPartialAnyway -> playPartialAnyway()
            PlayerAction.PlayAsAudio -> playAsAudio()
            PlayerAction.EnterPip -> Unit // needs the activity; the screen handles it
            is PlayerAction.AppBackgrounded -> onBackgrounded(action.screenOff)
            PlayerAction.AppForegrounded -> onForegrounded()
            is PlayerAction.VolumeKey -> {
                val step = volume.stepFraction()
                setVolumeLevel(_state.value.volumeLevel + if (action.up) step else -step)
                scheduleIndicatorHide()
            }
        }
    }

    // ---------------- background audio (§5.3.5) ----------------

    private fun playAsAudio() {
        val p = _player.value ?: return
        playAsAudioRequested = true
        _state.update { it.copy(playAsAudio = true) }
        if (atEnd(p)) p.seekTo(0)
        p.play()
        viewModelScope.launch { _effects.send(PlayerEffect.MoveToBackground) }
    }

    /**
     * The player left the screen. Off pauses; Audio only keeps the sound; Audio when screen is off keeps it only when
     * the screen turned off (not when the user went to another app). While sound continues, the video track is turned
     * off to save battery and GPU, and the system media notification gives play/pause from outside the app.
     */
    private fun onBackgrounded(screenOff: Boolean) {
        val p = _player.value ?: return
        if (pendingRequest != null || _state.value.error != null) return // nothing is playing yet
        val keepPlaying = BackgroundPolicy.keepPlaying(backgroundPlay, playAsAudioRequested, screenOff)
        if (!keepPlaying) {
            p.pause()
            return
        }
        val params = p.trackSelectionParameters
        // "Play audio only" after a decoder error already turned video off: leave that alone and do not undo it later.
        if (C.TRACK_TYPE_VIDEO !in params.disabledTrackTypes) {
            p.trackSelectionParameters = params.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true).build()
            videoDisabledForBackground = true
        }
    }

    private fun onForegrounded() {
        playAsAudioRequested = false
        _state.update { if (it.playAsAudio) it.copy(playAsAudio = false) else it }
        if (!videoDisabledForBackground) return
        videoDisabledForBackground = false
        val p = _player.value ?: return
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon().setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, false).build()
    }

    private fun seekBy(p: Player, deltaMs: Long) {
        val duration = _state.value.durationMs.takeIf { d -> d > 0 } ?: Long.MAX_VALUE
        val target = (p.currentPosition + deltaMs).coerceIn(0L, duration)
        p.seekTo(target)
        _state.update { s -> s.copy(positionMs = target) }
    }

    /** Left/right zone seeks by the step, accumulating while taps keep coming (§5.2.5); the centre toggles play. */
    private fun onDoubleTap(zone: TapZone, count: Int) {
        val p = _player.value ?: return
        val step = _state.value.seekStepSec
        when (zone) {
            TapZone.CENTER -> {
                if (atEnd(p)) p.seekTo(0)
                if (p.isPlaying) p.pause() else p.play()
                return
            }
            TapZone.LEFT -> seekBy(p, -step * 1000L)
            TapZone.RIGHT -> seekBy(p, step * 1000L)
        }
        doubleTapHideJob?.cancel()
        val sign = if (zone == TapZone.LEFT) -1 else 1
        _state.update { it.copy(doubleTap = DoubleTapState(zone, sign * step * count, ++doubleTapToken)) }
        doubleTapHideJob = viewModelScope.launch {
            delay(DOUBLE_TAP_HIDE_MS)
            _state.update { it.copy(doubleTap = null) }
        }
    }

    private fun cycleAspect() {
        val next = _state.value.aspectMode.next(_state.value.aspectButton)
        // Changing the aspect mode resets zoom to 1.0 (§5.2.6).
        _state.update { it.copy(aspectMode = next, zoom = ZoomValues()) }
        flashAspectLabel(next.labelRes)
        showControls()
    }

    /**
     * Long-press on the aspect button: flips the *saved* setting between modes and ratios (the same one as in Settings)
     * and starts the new set at the video's own shape (`Fit` / `Auto`), so the picture does not jump.
     */
    private fun switchAspectSet() {
        val button = if (_state.value.aspectButton == AspectButton.MODES) AspectButton.RATIOS else AspectButton.MODES
        _state.update { it.copy(aspectButton = button, aspectMode = AspectMode.startOf(button), zoom = ZoomValues()) }
        viewModelScope.launch { settings.setAspectButton(button) }
        flashAspectLabel(if (button == AspectButton.RATIOS) R.string.aspect_set_ratios else R.string.aspect_set_modes)
        showControls()
    }

    private fun flashAspectLabel(@StringRes label: Int) {
        _state.update { it.copy(aspectLabel = label) }
        aspectLabelJob?.cancel()
        aspectLabelJob = viewModelScope.launch {
            delay(ASPECT_LABEL_MS)
            _state.update { it.copy(aspectLabel = null) }
        }
    }

    private fun showUnlock() {
        unlockHideJob?.cancel()
        _state.update { it.copy(unlockVisible = true) }
        unlockHideJob = viewModelScope.launch {
            delay(UNLOCK_HIDE_MS)
            _state.update { it.copy(unlockVisible = false) }
        }
    }

    // ---------------- volume + boost ----------------

    /** One continuous level 0..2: up to 1 drives the media stream, above it the `LoudnessEnhancer` (§5.2.3). */
    private fun setVolumeLevel(requested: Float) {
        val max = if (_state.value.boostAvailable) AudioBoostMath.MAX_LEVEL else 1f
        val level = requested.coerceIn(0f, max)
        val reached = volume.setFraction(AudioBoostMath.streamFraction(level)) / 100f
        // Boost only once the stream really is at max; the device may refuse volume changes (Do Not Disturb).
        val effective = if (level > 1f && reached >= 1f) level else reached
        _state.update { it.copy(volumeLevel = effective) }
        showLevel(LevelKind.VOLUME, AudioBoostMath.percent(effective))
        viewModelScope.launch {
            val ok = connection.setAudioBoost(AudioBoostMath.gainMb(effective))
            if (!ok && effective > 1f) {
                // The OEM refused the effect: clamp at 100% and say so once (§5.2.3).
                _state.update { it.copy(boostAvailable = false, volumeLevel = 1f) }
                showLevel(LevelKind.VOLUME, 100)
                if (!boostWarned) {
                    boostWarned = true
                    _effects.send(PlayerEffect.BoostUnavailable)
                }
            }
        }
    }

    // ---------------- speed ----------------

    private fun setSpeed(speed: Float) {
        val s = (speed * 20).roundToInt() / 20f // 0.05 steps
        val clamped = s.coerceIn(MIN_SPEED, MAX_SPEED)
        _player.value?.playbackParameters = PlaybackParameters(clamped, 1f) // pitch kept (Sonic time-stretch)
        _state.update { it.copy(speed = clamped) }
        if (rememberSpeed) viewModelScope.launch { settings.setDefaultSpeed(clamped) }
    }

    // ---------------- tracks ----------------

    private fun selectTrack(type: Int, option: TrackOption?) {
        val p = _player.value ?: return
        p.trackSelectionParameters = TrackMapper.select(p.trackSelectionParameters, p.currentTracks, type, option)
        if (type == C.TRACK_TYPE_AUDIO && option != null) {
            option.language?.let { lang -> viewModelScope.launch { settings.setPreferredAudioLang(lang) } }
            if (!option.external) saveChoices { it.copy(audioTrackId = option.id) }
        }
        if (type == C.TRACK_TYPE_TEXT) {
            // External files are session-only (their URI grant does not survive), so only embedded ids or "off" persist.
            when {
                option == null -> saveChoices { it.copy(subtitleTrackId = TrackIds.OFF) }
                !option.external -> saveChoices { it.copy(subtitleTrackId = option.id) }
            }
            _state.update {
                it.copy(subtitlesOff = option == null, subtitleDelaySupported = option?.external == true)
            }
        }
    }

    // ---------------- external subtitles ----------------

    private suspend fun addSubtitle(uri: Uri) {
        val id = "${TrackMapper.EXTERNAL_ID_PREFIX}${nextSubtitleId++}"
        when (val result = subtitleFiles.load(uri, id)) {
            SubtitleLoadResult.Unsupported -> _effects.send(PlayerEffect.SubtitleUnsupported)
            SubtitleLoadResult.Failed -> _effects.send(PlayerEffect.SubtitleLoadFailed)
            is SubtitleLoadResult.Ok -> {
                loadedSubtitles[result.subtitle.id] = result.subtitle
                reattachSubtitles(selectId = result.subtitle.id, delayMs = 0L)
                _state.update { it.copy(subtitleDelayMs = 0L, subtitleDelaySupported = true) }
            }
        }
    }

    /** Same-name `.srt/.vtt/.ass` next to the video, when MediaStore exposes it (often it does not). */
    private suspend fun attachSidecars(entry: QueueEntry) {
        val found = sidecars.find(entry.relativePath, entry.fileName)
        if (found.isEmpty()) return
        for (sidecar in found) {
            val id = "${TrackMapper.EXTERNAL_ID_PREFIX}${nextSubtitleId++}"
            (subtitleFiles.load(sidecar.uri, id) as? SubtitleLoadResult.Ok)?.let { loadedSubtitles[id] = it.subtitle }
        }
        if (loadedSubtitles.isNotEmpty()) reattachSubtitles(selectId = null, delayMs = 0L)
    }

    /**
     * Re-attaches every sideloaded file to the current item, the selected one shifted by [delayMs], preserving position
     * and play state (§5.3.2). Media3 needs the item replaced to pick up new subtitle configurations.
     */
    private suspend fun reattachSubtitles(selectId: String?, delayMs: Long) {
        val p = _player.value ?: return
        val item = p.currentMediaItem ?: return
        val configs = loadedSubtitles.values.map { sub ->
            val file = if (sub.id == selectId) subtitleFiles.shifted(sub, delayMs) else sub.baseFile
            MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(file))
                .setMimeType(sub.format.mimeType)
                .setId(sub.id)
                .setLabel(sub.displayName)
                .setSelectionFlags(if (sub.id == selectId) C.SELECTION_FLAG_DEFAULT else 0)
                .build()
        }
        val extras = Bundle(item.requestMetadata.extras ?: Bundle.EMPTY).also { SubtitleExtras.write(it, configs) }
        // On device, re-attaching with an unchanged item left the added subtitle track missing from the player (tracks=[]).
        // A unique custom cache key per attach made the track appear and render; the key is not used for caching here.
        val updated = item.buildUpon()
            .setSubtitleConfigurations(configs)
            .setCustomCacheKey("subs-${++subtitleAttachCount}")
            .setRequestMetadata(item.requestMetadata.buildUpon().setExtras(extras).build())
            .build()
        val position = p.currentPosition
        val playWhenReady = p.playWhenReady
        val index = p.currentMediaItemIndex
        p.replaceMediaItem(index, updated)
        p.seekTo(index, position)
        p.playWhenReady = playWhenReady
        if (selectId != null) {
            // Select the file once the new tracks arrive.
            pendingSubtitleSelection = selectId
        }
    }

    private var pendingSubtitleSelection: String? = null
        set(value) {
            field = value
            if (value != null) viewModelScope.launch { awaitAndSelect(value) }
        }

    private suspend fun awaitAndSelect(id: String) {
        repeat(SELECT_RETRIES) {
            val p = _player.value ?: return
            val option = TrackMapper.subtitles(p.currentTracks).firstOrNull { it.id == id }
            if (option != null) {
                selectTrack(C.TRACK_TYPE_TEXT, option)
                if (pendingSubtitleSelection == id) pendingSubtitleSelection = null
                return
            }
            delay(SELECT_RETRY_MS)
        }
    }

    /** Delay in 0.1 s steps within ±30 s, applied to the selected external file only (§5.3.2). Debounced 300 ms. */
    private fun setSubtitleDelay(requestedMs: Long) {
        val selected = _state.value.subtitleTracks.firstOrNull { it.selected && it.external } ?: return
        val delayMs = (requestedMs / DELAY_STEP_MS * DELAY_STEP_MS).coerceIn(-MAX_DELAY_MS, MAX_DELAY_MS)
        _state.update { it.copy(subtitleDelayMs = delayMs) }
        subtitleDelayJob?.cancel()
        subtitleDelayJob = viewModelScope.launch {
            delay(DELAY_DEBOUNCE_MS)
            reattachSubtitles(selectId = selected.id, delayMs = delayMs)
            saveChoices { it.copy(subtitleDelayMs = delayMs) }
        }
    }

    private fun setSubtitleStyle(style: SubtitleStyle) {
        val clamped = style.copy(scale = style.scale.coerceIn(MIN_SUB_SCALE, MAX_SUB_SCALE), background = style.background.coerceIn(0f, 1f))
        _state.update { it.copy(subtitleStyle = clamped) }
        viewModelScope.launch {
            settings.setSubtitleSize(clamped.scale)
            settings.setSubtitleColor(clamped.color)
            settings.setSubtitleEdge(clamped.edge)
            settings.setSubtitleBackground(clamped.background)
        }
    }

    // ---------------- scrub ----------------

    /** Preview pill follows the finger; with "Preview while scrubbing" the picture follows too (100 ms throttle). */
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
        if (seekWhileDragging && p != null && seekThrottle.shouldSeek(System.nanoTime() / NANOS_PER_MS)) {
            p.seekTo(targetMs)
            liveSeeked = true
        }
        _state.update { it.copy(scrub = ScrubState(targetMs, deltaMs), positionMs = targetMs) }
    }

    /** On release: exact seek for frame accuracy, then back to DEFAULT; the pill lingers 600 ms (§5.2.4). */
    private fun onScrubEnd(commitTo: Long?) {
        val p = _player.value
        scrubbing = false
        if (commitTo != null && p != null) {
            viewModelScope.launch {
                connection.setSeekMode(SeekMode.EXACT)
                p.seekTo(commitTo)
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

    // ---------------- indicators, prompt, decoder, controls ----------------

    private fun showLevel(kind: LevelKind, percent: Int) {
        indicatorHideJob?.cancel()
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
    /**
     * The service replaces its player to change decoder, but the session does not hand the video surface to the new
     * player, so a view left attached stays black (audio plays). The steps are therefore ordered: detach the view (the old
     * player releases its surface), rebuild the player with no surface, then attach a fresh view to the new player.
     */
    private fun setDecoder(mode: DecoderMode, persist: Boolean) {
        if (_state.value.decoderSwitching) return
        viewModelScope.launch {
            if (persist) settings.setDecoderMode(mode)
            _state.update { it.copy(decoderSwitching = true) }
            try {
                delay(SURFACE_DETACH_MS) // lets the screen drop the old video view before the swap
                if (connection.setDecoderMode(mode)) {
                    _state.update { it.copy(decoderMode = mode, error = null) }
                    _effects.send(PlayerEffect.DecoderChanged(mode))
                }
            } finally {
                delay(SURFACE_ATTACH_MS) // the new player has taken its position before a surface is offered
                _state.update { it.copy(decoderSwitching = false) }
            }
        }
    }

    private fun showControls() {
        if (_state.value.locked) return
        _state.update { it.copy(controlsVisible = true) }
        scheduleHide()
    }

    private fun hideControls() {
        hideJob?.cancel()
        _state.update { it.copy(controlsVisible = false) }
    }

    /** Auto-hide after 3.5 s; never while dragging, with a sheet/prompt open, paused, or on error (§5.2.8). */
    private fun scheduleHide() {
        hideJob?.cancel()
        hideJob = viewModelScope.launch {
            delay(AUTO_HIDE_MS)
            val s = _state.value
            if (!dragging && s.sheet == null && s.isPlaying && s.error == null && s.resumePromptMs == null) {
                _state.update { it.copy(controlsVisible = false) }
            }
        }
    }

    override fun onCleared() {
        // Boost resets when leaving the player unless "Keep boost" is on (§5.2.3); the volume level itself stays.
        val resetBoost = !keepBoost && _state.value.volumeLevel > 1f
        _player.value?.removeListener(listener)
        _player.value = null
        // viewModelScope is gone now. MediaController calls must stay on the main thread, so use the app scope there,
        // and disconnect only after the boost reset has been answered.
        appScope.launch(dispatchers.main) {
            if (resetBoost) connection.setAudioBoost(0)
            connection.release()
        }
        super.onCleared()
    }

    private companion object {
        const val POSITION_POLL_MS = 250L
        const val AUTO_HIDE_MS = 3_500L
        const val RESTART_THRESHOLD_MS = 3_000L
        const val INDICATOR_HIDE_MS = 800L
        const val SCRUB_HIDE_MS = 600L
        const val SURFACE_DETACH_MS = 150L
        const val SURFACE_ATTACH_MS = 250L
        const val LIVE_SEEK_INTERVAL_MS = 100L
        const val NANOS_PER_MS = 1_000_000L
        const val SEEK_MODE_RESET_MS = 1_000L
        const val DOUBLE_TAP_HIDE_MS = 700L
        const val ASPECT_LABEL_MS = 1_000L
        const val UNLOCK_HIDE_MS = 3_000L
        const val MIN_SPEED = 0.5f
        const val MAX_SPEED = 3f
        const val DELAY_STEP_MS = 100L
        const val MAX_DELAY_MS = 30_000L
        const val DELAY_DEBOUNCE_MS = 300L
        const val MIN_SUB_SCALE = 0.5f
        const val MAX_SUB_SCALE = 3f
        const val SELECT_RETRIES = 20
        const val SELECT_RETRY_MS = 150L
    }
}
