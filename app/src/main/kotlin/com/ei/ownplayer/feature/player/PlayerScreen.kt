package com.ei.ownplayer.feature.player

import android.content.Intent
import android.os.PowerManager
import android.content.pm.ActivityInfo
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.SizeFormat
import com.ei.ownplayer.core.common.TimeFormat
import com.ei.ownplayer.core.common.findActivity
import com.ei.ownplayer.core.permissions.NotificationPermission
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.domain.model.PartialFile
import com.ei.ownplayer.feature.player.controls.DoubleTapFeedback
import com.ei.ownplayer.feature.player.controls.GestureTutorial
import com.ei.ownplayer.feature.player.controls.InfoPill
import com.ei.ownplayer.feature.player.controls.PlayerControls
import com.ei.ownplayer.feature.player.controls.PlayerSnackbarHost
import com.ei.ownplayer.feature.player.controls.ResetZoomChip
import com.ei.ownplayer.feature.player.controls.UnlockButton
import com.ei.ownplayer.feature.player.controls.formatZoom
import com.ei.ownplayer.feature.player.gesture.BrightnessController
import com.ei.ownplayer.feature.player.gesture.GestureEffect
import com.ei.ownplayer.feature.player.gesture.GestureInputs
import com.ei.ownplayer.feature.player.gesture.GestureOverlay
import com.ei.ownplayer.feature.player.gesture.LevelIndicator
import com.ei.ownplayer.feature.player.gesture.LevelKind
import com.ei.ownplayer.feature.player.gesture.PinchDelta
import com.ei.ownplayer.feature.player.gesture.SeekPreview
import com.ei.ownplayer.feature.player.gesture.ZoomMath
import com.ei.ownplayer.feature.player.gesture.ZoomValues
import com.ei.ownplayer.feature.player.pip.PipCommand
import com.ei.ownplayer.feature.player.pip.PipController
import com.ei.ownplayer.feature.player.pip.PipInfo
import com.ei.ownplayer.feature.player.pip.PipPolicy
import com.ei.ownplayer.feature.player.pip.PipSession
import com.ei.ownplayer.feature.player.pip.rememberInPipMode
import com.ei.ownplayer.feature.player.sheets.AudioTrackSheet
import com.ei.ownplayer.feature.player.sheets.DecoderSheet
import com.ei.ownplayer.feature.player.sheets.SpeedSheet
import com.ei.ownplayer.feature.player.sheets.SubtitleSheet
import com.ei.ownplayer.feature.player.surface.AspectMode
import com.ei.ownplayer.feature.player.surface.SubtitleLayer
import com.ei.ownplayer.feature.player.surface.VideoRotation
import com.ei.ownplayer.feature.player.surface.VideoSurface
import com.ei.ownplayer.playback.AudioBoostMath
import com.ei.ownplayer.ui.components.BlackDialog
import com.ei.ownplayer.ui.theme.Accent
import kotlinx.coroutines.launch

@Composable
fun PlayerRoute(
    onExit: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    val activity = context.findActivity()
    val pip = remember(activity) { activity?.let(::PipController) }
    val inPip = rememberInPipMode(activity)
    val scope = rememberCoroutineScope()
    val pipUnavailable = stringResource(R.string.pip_unavailable)

    PlayerEffects(viewModel, snackbar, onExitRequest = onExit, inPip = { activity?.isInPictureInPictureMode == true })

    // The notification permission is asked the first time the user picks "Play as audio", not when a video starts:
    // the media notification only matters once sound plays in the background. The answer does not change what
    // happens next; the app goes to the background either way, once the system dialog has closed.
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.onAction(PlayerAction.PlayAsAudio)
    }
    val onAction: (PlayerAction) -> Unit = remember(viewModel, pip) {
        { action ->
            when {
                // The activity owns picture-in-picture; the system may refuse (the user can switch it off per app).
                action == PlayerAction.EnterPip -> {
                    if (pip == null || !pip.enter()) scope.launch { snackbar.showSnackbar(pipUnavailable) }
                }
                // "Play as audio" keeps only the sound, so leaving the app must not shrink the video into a window.
                action == PlayerAction.PlayAsAudio -> {
                    pip?.suppressAutoEnter()
                    if (NotificationPermission.shouldAsk(context)) {
                        notificationLauncher.launch(NotificationPermission.PERMISSION)
                    } else {
                        viewModel.onAction(action)
                    }
                }
                else -> viewModel.onAction(action)
            }
        }
    }

    val (shownWidth, shownHeight) = VideoRotation.displayed(state.videoWidth, state.videoHeight, state.unappliedRotation)
    PlayerWindowEffects(
        isPlaying = state.isPlaying,
        videoWidth = shownWidth,
        videoHeight = shownHeight,
        forcedLandscape = state.forcedLandscape,
    )
    val lockedToast = stringResource(R.string.player_locked_toast)
    // While locked, system Back only says so (§5.2.7); otherwise it leaves the player.
    BackHandler {
        if (state.locked) {
            Toast.makeText(context, lockedToast, Toast.LENGTH_SHORT).show()
            viewModel.onAction(PlayerAction.LockedTouch)
        } else {
            onExit()
        }
    }

    BackgroundPlayback(onAction = viewModel::onAction)

    val brightness = remember(activity) { activity?.let(::BrightnessController) }
    BrightnessEffects(brightness, state.restoredBrightness, state.brightnessChangedByUser) {
        viewModel.onAction(PlayerAction.PersistBrightness(it))
    }

    val pickSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.onAction(PlayerAction.AddSubtitleFile(it)) }
    }

    // Whether the window is the small picture-in-picture one belongs to the activity, not the view model.
    val shown = remember(state, inPip, pip) { state.copy(inPip = inPip, pipAvailable = pip?.supported == true) }
    PlayerScreen(
        state = shown,
        player = player,
        snackbar = snackbar,
        onAction = onAction,
        onBack = onExit,
        brightness = brightness,
        onPickSubtitle = { pickSubtitle.launch(SUBTITLE_MIME_TYPES) },
        pip = pip,
        onPipCommand = { command ->
            viewModel.onAction(
                when (command) {
                    PipCommand.PREVIOUS -> PlayerAction.Previous
                    PipCommand.PLAY_PAUSE -> PlayerAction.TogglePlay
                    PipCommand.NEXT -> PlayerAction.Next
                },
            )
        },
        onGrantAccess = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )
}

/** File managers often label `.ass` as a generic type, so the picker accepts any file; the extension decides (§4.4). */
private val SUBTITLE_MIME_TYPES = arrayOf("text/*", "application/x-subrip", "application/octet-stream", "*/*")

@Composable
private fun PlayerEffects(viewModel: PlayerViewModel, snackbar: SnackbarHostState, onExitRequest: () -> Unit, inPip: () -> Boolean) {
    val context = LocalContext.current
    val resumedText = stringResource(R.string.player_resumed, "%s")
    val startOver = stringResource(R.string.player_start_over)
    val decoderTemplate = stringResource(R.string.decoder_snackbar, "%s")
    val hwLabel = stringResource(R.string.decoder_hardware)
    val swLabel = stringResource(R.string.decoder_software)
    val boostText = stringResource(R.string.player_boost_unavailable)
    val lockedText = stringResource(R.string.player_locked_toast)
    val subUnsupported = stringResource(R.string.subtitles_unsupported_file)
    val subFailed = stringResource(R.string.subtitles_load_failed)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is PlayerEffect.Resumed -> {
                    val result = snackbar.showSnackbar(
                        message = resumedText.format(TimeFormat.duration(effect.positionMs)),
                        actionLabel = startOver,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) viewModel.onAction(PlayerAction.StartOver)
                }
                is PlayerEffect.DecoderChanged -> snackbar.showSnackbar(
                    decoderTemplate.format(if (effect.mode == DecoderMode.HARDWARE_FIRST) hwLabel else swLabel),
                )
                PlayerEffect.BoostUnavailable -> snackbar.showSnackbar(boostText)
                PlayerEffect.ScreenLocked -> snackbar.showSnackbar(lockedText)
                PlayerEffect.SubtitleUnsupported -> snackbar.showSnackbar(subUnsupported)
                PlayerEffect.SubtitleLoadFailed -> snackbar.showSnackbar(subFailed)
                PlayerEffect.MoveToBackground -> context.findActivity()?.moveTaskToBack(true)
                // In the small window the library must not appear: the video stays on its last frame instead.
                PlayerEffect.LeaveAfterEnd -> if (!inPip()) onExitRequest()
            }
        }
    }
}

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    player: Player?,
    snackbar: SnackbarHostState,
    onAction: (PlayerAction) -> Unit,
    onBack: () -> Unit,
    onGrantAccess: () -> Unit,
    brightness: BrightnessController? = null,
    onPickSubtitle: () -> Unit = {},
    pip: PipController? = null,
    onPipCommand: (PipCommand) -> Unit = {},
) {
    val loadingLabel = stringResource(R.string.player_loading)
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val currentState by rememberUpdatedState(state)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewSize = it }
            // Hardware volume keys continue into the boost range above 100% (§5.2.3).
            .onPreviewKeyEvent { event ->
                val up = event.key == Key.VolumeUp
                if ((up || event.key == Key.VolumeDown) && event.type == KeyEventType.KeyDown && !currentState.locked) {
                    onAction(PlayerAction.VolumeKey(up))
                    true
                } else {
                    false
                }
            }
            .focusRequester(focus)
            .focusable(),
    ) {
        player?.let { p ->
            // Detached while the service swaps its player for a decoder change (see PlayerViewModel.setDecoder), so the new
            // player gets a fresh view and surface instead of a black picture with working audio.
            if (!state.decoderSwitching) {
                VideoSurface(
                    player = p,
                    // The small window already has the video's own shape, so it always shows the plain fit, unzoomed.
                    aspectMode = if (state.inPip) AspectMode.FIT else state.aspectMode,
                    zoom = { if (currentState.inPip) ZoomValues() else currentState.zoom },
                    videoWidthPx = VideoRotation.displayed(state.videoWidth, state.videoHeight, state.unappliedRotation).first,
                    videoHeightPx = VideoRotation.displayed(state.videoWidth, state.videoHeight, state.unappliedRotation).second,
                    unappliedRotation = state.unappliedRotation,
                )
            }
            // Outside the zoom transform: subtitles never scale with pinch-zoom (§5.3.2).
            SubtitleLayer(
                player = p,
                style = state.subtitleStyle,
                bottomLift = if (state.controlsVisible && !state.locked && !state.inPip) CONTROLS_HEIGHT else 0.dp,
            )
        }

        PlayerGestures(state, player, brightness, viewSize, onAction)

        if (!state.inPip) DoubleTapFeedback(state.doubleTap, Modifier.fillMaxSize())

        if (state.isLoading && state.error == null) {
            CircularProgressIndicator(
                color = Accent,
                modifier = Modifier.align(Alignment.Center).semantics { contentDescription = loadingLabel },
            )
        }

        AnimatedVisibility(state.controlsVisible && state.error == null && !state.locked && !state.inPip, enter = fadeIn(), exit = fadeOut()) {
            PlayerControls(state, onAction, onBack)
        }

        if (!state.inPip) Indicators(state, onAction)

        state.error?.let { error ->
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                PlayerErrorView(error, state.audioOnlyAvailable, onAction, onGrantAccess)
            }
        }

        state.tutorial?.takeIf { !state.inPip }?.let { progress ->
            GestureTutorial(
                progress = progress,
                seekStepSec = state.seekStepSec,
                onNext = { onAction(PlayerAction.TutorialNext) },
                onSkip = { onAction(PlayerAction.TutorialSkip) },
            )
        }

        if (state.locked && !state.inPip) LockLayer(state, onAction)

        // Lifted above the bottom controls while they are visible, so the pill never covers the seek bar.
        if (!state.inPip) {
            PlayerSnackbarHost(
                snackbar,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = if (state.controlsVisible && !state.locked) CONTROLS_HEIGHT else 16.dp),
            )
        }
    }

    // Panels and dialogs are separate windows and would not fit the small window, so none is shown there.
    if (!state.inPip) {
        PlayerSheets(state, onAction, onPickSubtitle)
        ResumePrompt(state, onAction)
        state.partialWarning?.let { PartialFileDialog(it, onPlay = { onAction(PlayerAction.PlayPartialAnyway) }, onCancel = onBack) }
    }

    val (shownWidth, shownHeight) = VideoRotation.displayed(state.videoWidth, state.videoHeight, state.unappliedRotation)
    PipSession(
        controller = pip,
        info = PipInfo(
            title = state.title,
            playing = state.isPlaying,
            hasPrevious = state.hasPrevious,
            hasNext = state.hasNext,
            videoWidth = shownWidth,
            videoHeight = shownHeight,
            autoEnter = PipPolicy.autoEnter(
                enabled = state.autoPip,
                playing = state.isPlaying,
                hasError = state.error != null,
                promptShowing = state.resumePromptMs != null || state.partialWarning != null,
                playAsAudio = state.playAsAudio,
            ),
            sourceRect = PipPolicy.sourceRect(
                containerWidth = viewSize.width,
                containerHeight = viewSize.height,
                videoWidth = shownWidth,
                videoHeight = shownHeight,
                fitsScreen = (state.aspectMode == AspectMode.FIT || state.aspectMode == AspectMode.AUTO) && state.zoom.scale <= 1f,
            ),
        ),
        onCommand = onPipCommand,
    )
}

/**
 * Shown before a truncated file starts: it can play from the beginning, but it ends early and cannot seek because its
 * index is missing. Cancel (or Back) leaves the player without opening the file.
 */
@Composable
private fun PartialFileDialog(partial: PartialFile, onPlay: () -> Unit, onCancel: () -> Unit) {
    BlackDialog(
        onDismiss = onCancel,
        title = stringResource(R.string.partial_title),
        text = stringResource(
            R.string.partial_message,
            partial.percentSaved,
            SizeFormat.bytes(partial.actualBytes),
            SizeFormat.bytes(partial.expectedBytes),
        ),
        confirmButton = {
            TextButton(onClick = onPlay) { Text(stringResource(R.string.partial_play_anyway), color = Accent) }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.action_cancel), color = Accent) }
        },
    )
}

/** Gesture layer, disabled while locked, a sheet or dialog is open, or an error shows (§5.2.1). */
@Composable
private fun PlayerGestures(
    state: PlayerUiState,
    player: Player?,
    brightness: BrightnessController?,
    viewSize: IntSize,
    onAction: (PlayerAction) -> Unit,
) {
    val currentState by rememberUpdatedState(state)
    val currentSize by rememberUpdatedState(viewSize)
    val inputs = remember(player, brightness) {
        GestureInputs(
            brightness = { brightness?.current() ?: 0.5f },
            volume = { currentState.volumeLevel },
            position = { player?.currentPosition ?: 0L },
            duration = { player?.duration?.takeIf { it != C.TIME_UNSET && it > 0 } ?: 0L },
            zoomed = { currentState.zoom.scale > 1f },
            volumeMax = { if (currentState.boostAvailable) AudioBoostMath.MAX_LEVEL else 1f },
        )
    }
    GestureOverlay(
        enabled = state.error == null && state.resumePromptMs == null && state.sheet == null && !state.locked && !state.inPip,
        inputs = inputs,
        onEffect = { effect ->
            when (effect) {
                is GestureEffect.Tap -> Unit // resolved into SingleTap / DoubleTap by the overlay
                GestureEffect.SingleTap -> onAction(PlayerAction.ToggleControls)
                is GestureEffect.DoubleTap -> onAction(PlayerAction.DoubleTap(effect.zone, effect.count))
                is GestureEffect.BrightnessChanged -> {
                    brightness?.set(effect.value)
                    onAction(PlayerAction.BrightnessGesture(effect.value))
                }
                is GestureEffect.VolumeChanged -> onAction(PlayerAction.VolumeGesture(effect.value))
                GestureEffect.LevelGestureEnded -> onAction(PlayerAction.LevelGestureEnded)
                is GestureEffect.SeekChanged -> onAction(PlayerAction.ScrubChanged(effect.targetMs, effect.deltaMs))
                is GestureEffect.SeekCommit -> onAction(PlayerAction.ScrubCommit(effect.targetMs))
                GestureEffect.SeekCancelled -> onAction(PlayerAction.ScrubCancelled)
                is GestureEffect.Panned ->
                    onAction(PlayerAction.ZoomChanged(pan(currentState, currentSize, effect.dx, effect.dy)))
                GestureEffect.ZoomStarted -> onAction(PlayerAction.Pinching(true))
                GestureEffect.ZoomEnded -> onAction(PlayerAction.Pinching(false))
            }
        },
        onPinch = { delta -> onAction(PlayerAction.ZoomChanged(pinch(currentState, currentSize, delta))) },
    )
}

/** Content size the zoom clamps against: the video's own pixel size at 100%, otherwise the view. */
private fun contentSize(state: PlayerUiState, view: IntSize): Pair<Float, Float> =
    if (state.aspectMode == AspectMode.ORIGINAL && state.videoWidth > 0) {
        VideoRotation.displayed(state.videoWidth, state.videoHeight, state.unappliedRotation)
            .let { (w, h) -> w.toFloat() to h.toFloat() }
    } else {
        view.width.toFloat() to view.height.toFloat()
    }

private fun pinch(state: PlayerUiState, view: IntSize, d: PinchDelta): ZoomValues {
    val (cw, ch) = contentSize(state, view)
    // Centroid relative to the view centre, which is the graphicsLayer pivot.
    val c = d.centroid - Offset(view.width / 2f, view.height / 2f)
    return ZoomMath.transform(state.zoom, d.zoom, c.x, c.y, d.pan.x, d.pan.y, cw, ch, view.width.toFloat(), view.height.toFloat())
}

private fun pan(state: PlayerUiState, view: IntSize, dx: Float, dy: Float): ZoomValues {
    val (cw, ch) = contentSize(state, view)
    return ZoomMath.pan(state.zoom, dx, dy, cw, ch, view.width.toFloat(), view.height.toFloat())
}

@Composable
private fun BoxScope.Indicators(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    state.levelIndicator?.let { indicator ->
        LevelIndicator(
            visible = true,
            kind = indicator.kind,
            percent = indicator.percent,
            // On the side opposite the swipe: brightness is the left half and volume the right, so a finger dragging there
            // never covers the number it is changing.
            modifier = Modifier.align(if (indicator.kind == LevelKind.BRIGHTNESS) Alignment.CenterEnd else Alignment.CenterStart),
        )
    }
    state.scrub?.let { scrub ->
        SeekPreview(visible = true, targetMs = scrub.targetMs, deltaMs = scrub.deltaMs, modifier = Modifier.align(Alignment.TopCenter))
    }
    InfoPill(formatZoom(state.zoom.scale), visible = state.pinching, modifier = Modifier.align(Alignment.TopCenter).padding(top = 48.dp))
    InfoPill(
        text = state.aspectLabel?.let { stringResource(it) }.orEmpty(),
        visible = state.aspectLabel != null,
        modifier = Modifier.align(Alignment.Center),
    )
    ResetZoomChip(
        visible = state.zoom.scale > 1f && !state.pinching && !state.locked,
        onReset = { onAction(PlayerAction.ResetZoom) },
        modifier = Modifier.align(Alignment.TopEnd).padding(top = 56.dp, end = 16.dp),
    )
}

/** Swallows every touch while locked; any touch reveals the floating Unlock button (§5.2.7). */
@Composable
private fun BoxScope.LockLayer(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false).consume()
                    onAction(PlayerAction.LockedTouch)
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                }
            },
    )
    UnlockButton(
        visible = state.unlockVisible,
        longPress = state.unlockOnLongPress,
        onUnlock = { onAction(PlayerAction.Unlock) },
        modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
    )
}

@Composable
private fun PlayerSheets(state: PlayerUiState, onAction: (PlayerAction) -> Unit, onPickSubtitle: () -> Unit) {
    val close = { onAction(PlayerAction.OpenSheet(null)) }
    when (state.sheet) {
        PlayerSheet.AUDIO -> AudioTrackSheet(
            tracks = state.audioTracks,
            onSelect = {
                onAction(PlayerAction.SelectAudio(it))
                close()
            },
            onDismiss = close,
        )
        PlayerSheet.SUBTITLES -> SubtitleSheet(
            tracks = state.subtitleTracks,
            off = state.subtitlesOff,
            style = state.subtitleStyle,
            delayMs = state.subtitleDelayMs,
            delaySupported = state.subtitleDelaySupported,
            onSelect = { onAction(PlayerAction.SelectSubtitle(it)) },
            onAddFile = onPickSubtitle,
            onDelay = { onAction(PlayerAction.AdjustSubtitleDelay(it)) },
            onResetDelay = { onAction(PlayerAction.ResetSubtitleDelay) },
            onStyle = { onAction(PlayerAction.SetSubtitleStyle(it)) },
            onDismiss = close,
        )
        PlayerSheet.SPEED -> SpeedSheet(state.speed, onSpeed = { onAction(PlayerAction.SetSpeed(it)) }, onDismiss = close)
        PlayerSheet.DECODER -> DecoderSheet(
            selected = state.decoderMode,
            onSelect = {
                onAction(PlayerAction.SetDecoder(it))
                close()
            },
            onDismiss = close,
        )
        null -> Unit
    }
}

@Composable
private fun ResumePrompt(state: PlayerUiState, onAction: (PlayerAction) -> Unit) {
    val at = state.resumePromptMs ?: return
    val time = TimeFormat.duration(at)
    BlackDialog(
        onDismiss = { onAction(PlayerAction.DeclineResumePrompt) },
        title = stringResource(R.string.player_resume_prompt_title),
        text = stringResource(R.string.player_resume_prompt_text, time),
        confirmButton = {
            TextButton(onClick = { onAction(PlayerAction.ResumeFromPrompt) }) {
                Text(stringResource(R.string.player_resume), color = Accent)
            }
        },
        dismissButton = {
            TextButton(onClick = { onAction(PlayerAction.DeclineResumePrompt) }) {
                Text(stringResource(R.string.player_start_over), color = Accent)
            }
        },
    )
}

/** Approximate height of the bottom controls (seek bar + one row), used to lift subtitles above them while visible (§5.3.2). */
private val CONTROLS_HEIGHT = 110.dp

/**
 * Window side effects while the player is on screen: immersive system bars, keep-screen-on while playing,
 * and orientation chosen from the video's aspect ratio (or the rotate button). Everything is restored on exit.
 */
@Composable
private fun PlayerWindowEffects(isPlaying: Boolean, videoWidth: Int, videoHeight: Int, forcedLandscape: Boolean?) {
    val activity = LocalContext.current.findActivity() ?: return

    DisposableEffect(activity) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        val originalOrientation = activity.requestedOrientation
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity.requestedOrientation = originalOrientation
        }
    }

    DisposableEffect(isPlaying) {
        if (isPlaying) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose { }
    }

    DisposableEffect(videoWidth, videoHeight, forcedLandscape) {
        val requested = when (forcedLandscape) {
            true -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            false -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            null -> if (videoWidth > 0 && videoHeight > 0) orientationFor(videoWidth, videoHeight) else null
        }
        requested?.let { activity.requestedOrientation = it }
        onDispose { }
    }
}

private fun orientationFor(width: Int, height: Int): Int = when {
    width > height -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    height > width -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
    else -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
}

/**
 * Applies the remembered brightness when the player opens and, on leaving, remembers the final value and hands
 * brightness back to the system (§5.2.2). Reads the window each time so a fresh process behaves the same.
 */
@Composable
private fun BrightnessEffects(
    controller: BrightnessController?,
    restored: Float?,
    changedByUser: Boolean,
    onPersist: (Float) -> Unit,
) {
    val persist by rememberUpdatedState(onPersist)
    val userChanged by rememberUpdatedState(changedByUser)
    var applied by remember { mutableStateOf(false) }
    var overridden by remember { mutableStateOf(false) }

    LaunchedEffect(restored) {
        if (!applied && restored != null) {
            controller?.set(restored)
            applied = true
            overridden = true
        }
    }
    DisposableEffect(controller) {
        onDispose {
            // Remember only a value that was applied or changed here; never write the system's own level back.
            if (controller != null && (overridden || userChanged)) persist(controller.current())
            controller?.restoreSystem()
        }
    }
}

/**
 * Tells the player when the screen goes to the background and comes back (§5.3.5). On stop, it reports whether the
 * screen turned off (so "Audio when screen is off" can tell that apart from switching apps).
 */
@Composable
private fun BackgroundPlayback(onAction: (PlayerAction) -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnAction by rememberUpdatedState(onAction)
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> currentOnAction(PlayerAction.AppForegrounded)
                Lifecycle.Event.ON_STOP -> {
                    val power = context.getSystemService(PowerManager::class.java)
                    currentOnAction(PlayerAction.AppBackgrounded(screenOff = power?.isInteractive == false))
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
}
