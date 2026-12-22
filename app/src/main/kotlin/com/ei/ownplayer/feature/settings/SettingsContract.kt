package com.ei.ownplayer.feature.settings

import androidx.compose.runtime.Immutable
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

/** Only settings the app actually honours are shown; stored-but-unused keys (passthrough, long-press 2x) are not. */
@Immutable
data class SettingsUiState(
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_FIRST,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.AUTO,
    val afterVideoEnds: AfterVideoEnds = AfterVideoEnds.PLAY_NEXT,
    val backgroundPlay: BackgroundPlay = BackgroundPlay.OFF,
    val rememberSpeed: Boolean = false,
    val autoPip: Boolean = true,
    val keepBoost: Boolean = false,
    val seekWhileDragging: Boolean = true,
    val seekStepSec: Int = 10,
    val rememberBrightness: Boolean = true,
    val unlockMode: UnlockMode = UnlockMode.TAP,
    val aspectButton: AspectButton = AspectButton.MODES,
    val timeDisplay: TimeDisplay = TimeDisplay.TOTAL,
    val newBadgeDays: Int = NewVideoPolicy.DEFAULT_WINDOW_DAYS,
    val themeChoice: ThemeChoice = ThemeChoice.MIDNIGHT,
    val accentChoice: AccentChoice = AccentChoice.GREEN,
)

sealed interface SettingsAction {
    data class SetDecoder(val mode: DecoderMode) : SettingsAction
    data class SetResume(val behavior: ResumeBehavior) : SettingsAction
    data class SetAfterVideoEnds(val choice: AfterVideoEnds) : SettingsAction
    data class SetBackgroundPlay(val mode: BackgroundPlay) : SettingsAction
    data class SetRememberSpeed(val enabled: Boolean) : SettingsAction
    data class SetAutoPip(val enabled: Boolean) : SettingsAction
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
