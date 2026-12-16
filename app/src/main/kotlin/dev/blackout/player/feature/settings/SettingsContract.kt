package dev.blackout.player.feature.settings

import androidx.compose.runtime.Immutable
import dev.blackout.player.data.settings.AccentChoice
import dev.blackout.player.data.settings.AspectButton
import dev.blackout.player.data.settings.BackgroundPlay
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.data.settings.ResumeBehavior
import dev.blackout.player.data.settings.ThemeChoice
import dev.blackout.player.data.settings.TimeDisplay
import dev.blackout.player.data.settings.UnlockMode
import dev.blackout.player.domain.model.NewVideoPolicy

/** Only settings the app actually honours are shown; stored-but-unused keys (passthrough, auto-PiP, long-press 2x) are not. */
@Immutable
data class SettingsUiState(
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_FIRST,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.AUTO,
    val backgroundPlay: BackgroundPlay = BackgroundPlay.OFF,
    val rememberSpeed: Boolean = false,
    val keepBoost: Boolean = false,
    val seekWhileDragging: Boolean = true,
    val seekStepSec: Int = 10,
    val rememberBrightness: Boolean = true,
    val unlockMode: UnlockMode = UnlockMode.TAP,
    val aspectButton: AspectButton = AspectButton.MODES,
    val timeDisplay: TimeDisplay = TimeDisplay.TOTAL,
    val newBadgeDays: Int = NewVideoPolicy.DEFAULT_WINDOW_DAYS,
    val themeChoice: ThemeChoice = ThemeChoice.AMOLED,
    val accentChoice: AccentChoice = AccentChoice.DEFAULT,
)

sealed interface SettingsAction {
    data class SetDecoder(val mode: DecoderMode) : SettingsAction
    data class SetResume(val behavior: ResumeBehavior) : SettingsAction
    data class SetBackgroundPlay(val mode: BackgroundPlay) : SettingsAction
    data class SetRememberSpeed(val enabled: Boolean) : SettingsAction
    data class SetKeepBoost(val enabled: Boolean) : SettingsAction
    data class SetSeekWhileDragging(val enabled: Boolean) : SettingsAction
    data class SetSeekStep(val seconds: Int) : SettingsAction
    data class SetRememberBrightness(val enabled: Boolean) : SettingsAction
    data class SetUnlockMode(val mode: UnlockMode) : SettingsAction
    data class SetAspectButton(val mode: AspectButton) : SettingsAction
    data class SetTimeDisplay(val mode: TimeDisplay) : SettingsAction
    data class SetTheme(val choice: ThemeChoice) : SettingsAction
    data class SetAccent(val choice: AccentChoice) : SettingsAction
    /** Clears the "seen" flag so the gesture tutorial shows on the next video. */
    data object ShowTutorialAgain : SettingsAction
    data class SetNewBadgeDays(val days: Int) : SettingsAction
}

/** Seek-step choices from CLAUDE.md §5.2.5. */
val SEEK_STEPS = listOf(5, 10, 15, 30)
