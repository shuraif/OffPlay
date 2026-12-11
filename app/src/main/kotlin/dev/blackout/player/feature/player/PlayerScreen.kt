package dev.blackout.player.feature.player

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import androidx.compose.ui.layout.ContentScale
import dev.blackout.player.R
import dev.blackout.player.core.common.TimeFormat
import dev.blackout.player.core.common.findActivity
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.feature.player.controls.PlayerControls
import dev.blackout.player.feature.player.gesture.BrightnessController
import dev.blackout.player.feature.player.gesture.GestureEffect
import dev.blackout.player.feature.player.gesture.GestureOverlay
import dev.blackout.player.feature.player.gesture.LevelIndicator
import dev.blackout.player.feature.player.gesture.LevelKind
import dev.blackout.player.feature.player.gesture.SeekPreview
import dev.blackout.player.playback.SystemVolume
import dev.blackout.player.feature.player.sheets.DecoderSheet
import dev.blackout.player.ui.components.BlackDialog
import dev.blackout.player.ui.components.BlackSnackbarHost
import dev.blackout.player.ui.theme.Accent

@Composable
fun PlayerRoute(
    onExit: () -> Unit,
    viewModel: PlayerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val player by viewModel.player.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    val resumedText = stringResource(R.string.player_resumed, "%s")
    val startOver = stringResource(R.string.player_start_over)
    val decoderTemplate = stringResource(R.string.decoder_snackbar, "%s")
    val hwLabel = stringResource(R.string.decoder_hardware)
    val swLabel = stringResource(R.string.decoder_software)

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
            }
        }
    }

    val notificationLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(Unit) {
        if (dev.blackout.player.core.permissions.NotificationPermission.shouldAsk(context)) {
            notificationLauncher.launch(dev.blackout.player.core.permissions.NotificationPermission.PERMISSION)
        }
    }

    PlayerWindowEffects(isPlaying = state.isPlaying, videoWidth = state.videoWidth, videoHeight = state.videoHeight)
    BackHandler(onBack = onExit)

    val activity = context.findActivity()
    val brightness = remember(activity) { activity?.let(::BrightnessController) }
    val volume = remember { SystemVolume(context.applicationContext) }
    BrightnessEffects(brightness, state.restoredBrightness, state.brightnessChangedByUser, onPersist = { viewModel.onAction(PlayerAction.PersistBrightness(it)) })

    PlayerScreen(
        state = state,
        player = player,
        snackbar = snackbar,
        onAction = viewModel::onAction,
        onBack = onExit,
        brightness = brightness,
        volume = volume,
        onGrantAccess = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )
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
    volume: SystemVolume? = null,
) {
    var showDecoderSheet by rememberSaveable { mutableStateOf(false) }
    val loadingLabel = stringResource(R.string.player_loading)

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        player?.let { VideoSurface(it) }

        // Gestures: tap toggles controls, left vertical drag = brightness, right = volume (§5.2). Disabled while a
        // sheet, dialog or error is up so it never fights them.
        GestureOverlay(
            enabled = state.error == null && state.resumePromptMs == null && !showDecoderSheet,
            readBrightness = { brightness?.current() ?: 0.5f },
            readVolume = { volume?.currentFraction() ?: 0.5f },
            readPosition = { player?.currentPosition ?: 0L },
            readDuration = { player?.duration?.takeIf { it != androidx.media3.common.C.TIME_UNSET && it > 0 } ?: 0L },
            onEffect = { effect ->
                when (effect) {
                    GestureEffect.Tap -> onAction(PlayerAction.ToggleControls)
                    is GestureEffect.BrightnessChanged -> {
                        brightness?.set(effect.value)
                        onAction(PlayerAction.BrightnessGesture(effect.value))
                    }
                    is GestureEffect.VolumeChanged -> {
                        // Show the level the device really reached (volume is stepped and can be refused).
                        val reached = volume?.setFraction(effect.value) ?: (effect.value * 100).toInt()
                        onAction(PlayerAction.VolumeGesture(reached / 100f))
                    }
                    GestureEffect.LevelGestureEnded -> onAction(PlayerAction.LevelGestureEnded)
                    is GestureEffect.SeekChanged -> onAction(PlayerAction.ScrubChanged(effect.targetMs, effect.deltaMs))
                    is GestureEffect.SeekCommit -> onAction(PlayerAction.ScrubCommit(effect.targetMs))
                    GestureEffect.SeekCancelled -> onAction(PlayerAction.ScrubCancelled)
                }
            },
        )

        if (state.isLoading && state.error == null) {
            CircularProgressIndicator(
                color = Accent,
                modifier = Modifier.align(Alignment.Center).semantics { contentDescription = loadingLabel },
            )
        }

        AnimatedVisibility(state.controlsVisible && state.error == null, enter = fadeIn(), exit = fadeOut()) {
            PlayerControls(state, onAction, onBack, onOpenMenu = {
                showDecoderSheet = true
                onAction(PlayerAction.SheetOpen(true))
            })
        }

        state.error?.let { error ->
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                PlayerErrorView(error, state.audioOnlyAvailable, onAction, onGrantAccess)
            }
        }

        state.levelIndicator?.let { indicator ->
            val isBrightness = indicator.kind == LevelKind.BRIGHTNESS
            LevelIndicator(
                visible = true,
                kind = indicator.kind,
                percent = indicator.percent,
                modifier = Modifier.align(if (isBrightness) Alignment.CenterStart else Alignment.CenterEnd),
            )
        }

        state.scrub?.let { scrub ->
            SeekPreview(
                visible = true,
                targetMs = scrub.targetMs,
                deltaMs = scrub.deltaMs,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        BlackSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
    }

    if (showDecoderSheet) {
        DecoderSheet(
            selected = state.decoderMode,
            onSelect = {
                onAction(PlayerAction.SetDecoder(it))
                showDecoderSheet = false
                onAction(PlayerAction.SheetOpen(false))
            },
            onDismiss = {
                showDecoderSheet = false
                onAction(PlayerAction.SheetOpen(false))
            },
        )
    }

    state.resumePromptMs?.let { at ->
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
}

/** `PlayerSurface` letterboxed to the video's aspect ratio; shutter stays black until the first frame. */
@Composable
private fun VideoSurface(player: Player) {
    val presentation = rememberPresentationState(player)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        PlayerSurface(
            player = player,
            surfaceType = SURFACE_TYPE_SURFACE_VIEW,
            modifier = Modifier.resizeWithContentScale(ContentScale.Fit, presentation.videoSizeDp),
        )
        if (presentation.coverSurface) {
            Box(Modifier.fillMaxSize().background(Color.Black))
        }
    }
}

/**
 * Window side effects while the player is on screen: immersive system bars, keep-screen-on while playing,
 * and orientation chosen from the video's aspect ratio. Everything is restored on exit.
 */
@Composable
private fun PlayerWindowEffects(isPlaying: Boolean, videoWidth: Int, videoHeight: Int) {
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

    DisposableEffect(videoWidth, videoHeight) {
        if (videoWidth > 0 && videoHeight > 0) {
            activity.requestedOrientation = orientationFor(videoWidth, videoHeight)
        }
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
