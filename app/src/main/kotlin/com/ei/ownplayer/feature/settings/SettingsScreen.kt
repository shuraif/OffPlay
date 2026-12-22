package com.ei.ownplayer.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FiberNew
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ei.ownplayer.R
import com.ei.ownplayer.core.permissions.NotificationPermission
import com.ei.ownplayer.data.settings.AccentChoice
import com.ei.ownplayer.data.settings.AfterVideoEnds
import com.ei.ownplayer.data.settings.AspectButton
import com.ei.ownplayer.data.settings.BackgroundPlay
import com.ei.ownplayer.data.settings.DecoderMode
import com.ei.ownplayer.data.settings.ResumeBehavior
import com.ei.ownplayer.data.settings.ThemeChoice
import com.ei.ownplayer.data.settings.TimeDisplay
import com.ei.ownplayer.data.settings.UnlockMode
import com.ei.ownplayer.domain.model.NewVideoPolicy
import com.ei.ownplayer.feature.player.sheets.labelRes
import com.ei.ownplayer.feature.player.sheets.pickerLabelRes
import com.ei.ownplayer.ui.components.BlackScaffold
import com.ei.ownplayer.ui.components.BlackTopBar
import com.ei.ownplayer.ui.components.SettingsChoiceDialog
import com.ei.ownplayer.ui.components.SettingsChoiceRow
import com.ei.ownplayer.ui.components.SettingsGroup
import com.ei.ownplayer.ui.components.SettingsRowDivider
import com.ei.ownplayer.ui.components.SettingsSwitchRow
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(onBack: () -> Unit, onOpenLicences: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Turning background play on is the first point where the media notification matters, so the notification
    // permission is asked here (and from "Play as audio" in the player), never when a video starts. The setting is
    // saved whatever the answer: sound still continues without the notification, only its controls are missing.
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val onAction: (SettingsAction) -> Unit = remember(viewModel) {
        { action ->
            viewModel.onAction(action)
            if (action is SettingsAction.SetBackgroundPlay && action.mode != BackgroundPlay.OFF &&
                NotificationPermission.shouldAsk(context)
            ) {
                notificationLauncher.launch(NotificationPermission.PERMISSION)
            }
        }
    }
    SettingsScreen(state, onAction, onBack, onOpenLicences)
}

/** Which choice dialog is open. Ephemeral UI state, so it lives here, not in the ViewModel (§1.1). */
private enum class Picker { THEME, ACCENT, DECODER, RESUME, AFTER_ENDS, BACKGROUND, SEEK_STEP, UNLOCK, ASPECT, NEW_BADGE }

/** Settings grouped by what they affect: Playback, Audio, Gestures & controls, Library (CLAUDE.md §5.5). */
@Composable
fun SettingsScreen(state: SettingsUiState, onAction: (SettingsAction) -> Unit, onBack: () -> Unit, onOpenLicences: () -> Unit) {
    var picker by rememberSaveable { mutableStateOf<Picker?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val tutorialReset = stringResource(R.string.settings_tutorial_reset)

    BlackScaffold(
        topBar = { BlackTopBar(stringResource(R.string.settings_title), onBack = onBack) },
        snackbarHostState = snackbar,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            SettingsGroup(stringResource(R.string.settings_group_appearance)) {
                SettingsChoiceRow(Icons.Filled.Palette, stringResource(R.string.settings_theme), stringResource(state.themeChoice.labelRes())) {
                    picker = Picker.THEME
                }
                SettingsRowDivider()
                SettingsChoiceRow(Icons.Filled.ColorLens, stringResource(R.string.settings_accent), stringResource(state.accentChoice.labelRes())) {
                    picker = Picker.ACCENT
                }
            }

            SettingsGroup(stringResource(R.string.settings_group_playback)) {
                SettingsChoiceRow(Icons.Filled.Memory, stringResource(R.string.settings_decoder), stringResource(state.decoderMode.labelRes())) {
                    picker = Picker.DECODER
                }
                SettingsRowDivider()
                SettingsChoiceRow(Icons.Filled.History, stringResource(R.string.settings_resume), stringResource(state.resumeBehavior.labelRes())) {
                    picker = Picker.RESUME
                }
                SettingsRowDivider()
                SettingsChoiceRow(Icons.Filled.SkipNext, stringResource(R.string.settings_after_ends), stringResource(state.afterVideoEnds.labelRes())) {
                    picker = Picker.AFTER_ENDS
                }
                SettingsRowDivider()
                SettingsSwitchRow(
                    icon = Icons.Filled.Speed,
                    title = stringResource(R.string.settings_remember_speed),
                    summary = stringResource(R.string.settings_remember_speed_desc),
                    checked = state.rememberSpeed,
                    onCheckedChange = { onAction(SettingsAction.SetRememberSpeed(it)) },
                )
                SettingsRowDivider()
                SettingsSwitchRow(
                    icon = Icons.Filled.PictureInPictureAlt,
                    title = stringResource(R.string.settings_auto_pip),
                    summary = stringResource(R.string.settings_auto_pip_desc),
                    checked = state.autoPip,
                    onCheckedChange = { onAction(SettingsAction.SetAutoPip(it)) },
                )
            }

            SettingsGroup(stringResource(R.string.settings_group_audio)) {
                SettingsChoiceRow(Icons.Filled.Headphones, stringResource(R.string.settings_background_play), stringResource(state.backgroundPlay.labelRes())) {
                    picker = Picker.BACKGROUND
                }
                SettingsRowDivider()
                SettingsSwitchRow(
                    icon = Icons.AutoMirrored.Filled.VolumeUp,
                    title = stringResource(R.string.settings_keep_boost),
                    summary = stringResource(R.string.settings_keep_boost_desc),
                    checked = state.keepBoost,
                    onCheckedChange = { onAction(SettingsAction.SetKeepBoost(it)) },
                )
            }

            SettingsGroup(stringResource(R.string.settings_group_gestures)) {
                SettingsSwitchRow(
                    icon = Icons.Filled.SwipeRight,
                    title = stringResource(R.string.settings_seek_while_dragging),
                    summary = stringResource(R.string.settings_seek_while_dragging_desc),
                    checked = state.seekWhileDragging,
                    onCheckedChange = { onAction(SettingsAction.SetSeekWhileDragging(it)) },
                )
                SettingsRowDivider()
                SettingsChoiceRow(Icons.Filled.FastForward, stringResource(R.string.settings_seek_step), stringResource(R.string.settings_seconds, state.seekStepSec)) {
                    picker = Picker.SEEK_STEP
                }
                SettingsRowDivider()
                SettingsSwitchRow(
                    icon = Icons.Filled.BrightnessMedium,
                    title = stringResource(R.string.settings_remember_brightness),
                    summary = stringResource(R.string.settings_remember_brightness_desc),
                    checked = state.rememberBrightness,
                    onCheckedChange = { onAction(SettingsAction.SetRememberBrightness(it)) },
                )
                SettingsRowDivider()
                SettingsChoiceRow(Icons.Filled.LockOpen, stringResource(R.string.settings_unlock), stringResource(state.unlockMode.labelRes())) {
                    picker = Picker.UNLOCK
                }
                SettingsRowDivider()
                SettingsChoiceRow(Icons.Filled.AspectRatio, stringResource(R.string.settings_aspect_button), stringResource(state.aspectButton.labelRes())) {
                    picker = Picker.ASPECT
                }
                SettingsRowDivider()
                // On: the seek bar counts down the time left. Off (the default): it shows the video's length. The
                // subtext says which of the two the player is showing now.
                val showRemaining = state.timeDisplay == TimeDisplay.REMAINING
                SettingsSwitchRow(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.settings_show_remaining),
                    summary = stringResource(if (showRemaining) R.string.settings_show_remaining_on else R.string.settings_show_remaining_off),
                    checked = showRemaining,
                    onCheckedChange = { on ->
                        onAction(SettingsAction.SetTimeDisplay(if (on) TimeDisplay.REMAINING else TimeDisplay.TOTAL))
                    },
                )
                SettingsRowDivider()
                SettingsChoiceRow(
                    Icons.Filled.School,
                    stringResource(R.string.settings_show_tutorial),
                    stringResource(R.string.settings_show_tutorial_desc),
                ) {
                    onAction(SettingsAction.ShowTutorialAgain)
                    scope.launch { snackbar.showSnackbar(tutorialReset) }
                }
            }

            SettingsGroup(stringResource(R.string.settings_group_library)) {
                SettingsChoiceRow(Icons.Filled.FiberNew, stringResource(R.string.settings_new_badge), newBadgeLabel(state.newBadgeDays)) {
                    picker = Picker.NEW_BADGE
                }
            }

            SettingsGroup(stringResource(R.string.settings_group_about)) {
                SettingsChoiceRow(
                    Icons.Filled.Description,
                    stringResource(R.string.settings_licences),
                    stringResource(R.string.settings_licences_desc),
                    onOpenLicences,
                )
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    Pickers(picker, state, onAction) { picker = null }
}

@Composable
private fun Pickers(picker: Picker?, state: SettingsUiState, onAction: (SettingsAction) -> Unit, close: () -> Unit) {
    val cancel = stringResource(R.string.action_cancel)
    fun <T> pick(action: (T) -> SettingsAction): (T) -> Unit = {
        onAction(action(it))
        close()
    }
    when (picker) {
        Picker.DECODER -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_decoder),
            options = DecoderMode.entries.map {
                Triple(it, stringResource(it.pickerLabelRes()), stringResource(if (it == DecoderMode.HARDWARE_FIRST) R.string.decoder_hardware_desc else R.string.decoder_software_desc))
            },
            selected = state.decoderMode,
            onSelect = pick { SettingsAction.SetDecoder(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.RESUME -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_resume),
            options = ResumeBehavior.entries.map { Triple(it, stringResource(it.labelRes()), null) },
            selected = state.resumeBehavior,
            onSelect = pick { SettingsAction.SetResume(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.AFTER_ENDS -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_after_ends),
            options = AfterVideoEnds.entries.map { Triple(it, stringResource(it.labelRes()), stringResource(it.descriptionRes())) },
            selected = state.afterVideoEnds,
            onSelect = pick { SettingsAction.SetAfterVideoEnds(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.THEME -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_theme),
            options = ThemeChoice.entries.map { Triple(it, stringResource(it.labelRes()), stringResource(it.descriptionRes())) },
            selected = state.themeChoice,
            onSelect = pick { SettingsAction.SetTheme(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.ACCENT -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_accent),
            options = AccentChoice.entries.map { Triple(it, stringResource(it.labelRes()), null) },
            selected = state.accentChoice,
            onSelect = pick { SettingsAction.SetAccent(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.BACKGROUND -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_background_play),
            options = BackgroundPlay.entries.map { Triple(it, stringResource(it.labelRes()), stringResource(it.descriptionRes())) },
            selected = state.backgroundPlay,
            onSelect = pick { SettingsAction.SetBackgroundPlay(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.SEEK_STEP -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_seek_step),
            options = SEEK_STEPS.map { Triple(it, stringResource(R.string.settings_seconds, it), null) },
            selected = state.seekStepSec,
            onSelect = pick { SettingsAction.SetSeekStep(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.UNLOCK -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_unlock),
            options = UnlockMode.entries.map { Triple(it, stringResource(it.labelRes()), null) },
            selected = state.unlockMode,
            onSelect = pick { SettingsAction.SetUnlockMode(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.ASPECT -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_aspect_button),
            options = AspectButton.entries.map { Triple(it, stringResource(it.labelRes()), stringResource(it.descriptionRes())) },
            selected = state.aspectButton,
            onSelect = pick { SettingsAction.SetAspectButton(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        Picker.NEW_BADGE -> SettingsChoiceDialog(
            title = stringResource(R.string.settings_new_badge),
            options = NewVideoPolicy.ALLOWED_WINDOWS_DAYS.map { Triple(it, newBadgeLabel(it), null) },
            selected = state.newBadgeDays,
            onSelect = pick { SettingsAction.SetNewBadgeDays(it) },
            onDismiss = close,
            dismissLabel = cancel,
        )
        null -> Unit
    }
}

@Composable
private fun newBadgeLabel(days: Int): String =
    stringResource(if (days == 1) R.string.settings_new_badge_day else R.string.settings_new_badge_days, days)

private fun AfterVideoEnds.labelRes(): Int = when (this) {
    AfterVideoEnds.PLAY_NEXT -> R.string.after_ends_next
    AfterVideoEnds.STOP -> R.string.after_ends_stop
    AfterVideoEnds.BACK_TO_LIST -> R.string.after_ends_list
}

private fun AfterVideoEnds.descriptionRes(): Int = when (this) {
    AfterVideoEnds.PLAY_NEXT -> R.string.after_ends_next_desc
    AfterVideoEnds.STOP -> R.string.after_ends_stop_desc
    AfterVideoEnds.BACK_TO_LIST -> R.string.after_ends_list_desc
}

private fun ResumeBehavior.labelRes(): Int = when (this) {
    ResumeBehavior.ASK -> R.string.resume_ask
    ResumeBehavior.AUTO -> R.string.resume_auto
    ResumeBehavior.NEVER -> R.string.resume_never
}

private fun BackgroundPlay.labelRes(): Int = when (this) {
    BackgroundPlay.OFF -> R.string.background_off
    BackgroundPlay.AUDIO_ONLY -> R.string.background_audio
    BackgroundPlay.AUDIO_WHEN_SCREEN_OFF -> R.string.background_screen_off
}

private fun BackgroundPlay.descriptionRes(): Int = when (this) {
    BackgroundPlay.OFF -> R.string.background_off_desc
    BackgroundPlay.AUDIO_ONLY -> R.string.background_audio_desc
    BackgroundPlay.AUDIO_WHEN_SCREEN_OFF -> R.string.background_screen_off_desc
}

private fun AspectButton.labelRes(): Int = when (this) {
    AspectButton.MODES -> R.string.aspect_button_modes
    AspectButton.RATIOS -> R.string.aspect_button_ratios
}

private fun AspectButton.descriptionRes(): Int = when (this) {
    AspectButton.MODES -> R.string.aspect_button_modes_desc
    AspectButton.RATIOS -> R.string.aspect_button_ratios_desc
}

private fun UnlockMode.labelRes(): Int = when (this) {
    UnlockMode.TAP -> R.string.unlock_tap
    UnlockMode.LONG_PRESS -> R.string.unlock_long_press
}

private fun ThemeChoice.labelRes(): Int = when (this) {
    ThemeChoice.AMOLED -> R.string.theme_amoled
    ThemeChoice.MIDNIGHT -> R.string.theme_midnight
    ThemeChoice.MATERIAL_YOU_DARK -> R.string.theme_material_you_dark
    ThemeChoice.MATERIAL_YOU_LIGHT -> R.string.theme_material_you_light
    ThemeChoice.MATERIAL_YOU_SYSTEM -> R.string.theme_material_you_system
}

private fun ThemeChoice.descriptionRes(): Int = when (this) {
    ThemeChoice.AMOLED -> R.string.theme_amoled_desc
    ThemeChoice.MIDNIGHT -> R.string.theme_midnight_desc
    ThemeChoice.MATERIAL_YOU_DARK -> R.string.theme_material_you_dark_desc
    ThemeChoice.MATERIAL_YOU_LIGHT -> R.string.theme_material_you_light_desc
    ThemeChoice.MATERIAL_YOU_SYSTEM -> R.string.theme_material_you_system_desc
}

private fun AccentChoice.labelRes(): Int = when (this) {
    AccentChoice.DEFAULT -> R.string.accent_default
    AccentChoice.GREEN -> R.string.accent_green
    AccentChoice.PURPLE -> R.string.accent_purple
    AccentChoice.ORANGE -> R.string.accent_orange
    AccentChoice.PINK -> R.string.accent_pink
    AccentChoice.TEAL -> R.string.accent_teal
}
