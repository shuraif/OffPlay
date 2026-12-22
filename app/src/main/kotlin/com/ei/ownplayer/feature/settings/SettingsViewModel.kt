package com.ei.ownplayer.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.ei.ownplayer.data.settings.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = settings.settings
        .map {
            SettingsUiState(
                decoderMode = it.decoderMode,
                resumeBehavior = it.resumeBehavior,
                afterVideoEnds = it.afterVideoEnds,
                backgroundPlay = it.backgroundPlay,
                rememberSpeed = it.rememberSpeed,
                autoPip = it.autoPip,
                keepBoost = it.keepBoost,
                seekWhileDragging = it.seekWhileDragging,
                seekStepSec = it.seekStepSec,
                rememberBrightness = it.rememberBrightness,
                unlockMode = it.unlockMode,
                aspectButton = it.aspectButton,
                timeDisplay = it.timeDisplay,
                newBadgeDays = it.newBadgeDays,
                themeChoice = it.themeChoice,
                accentChoice = it.accentChoice,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onAction(action: SettingsAction) {
        viewModelScope.launch {
            when (action) {
                is SettingsAction.SetDecoder -> settings.setDecoderMode(action.mode)
                is SettingsAction.SetResume -> settings.setResumeBehavior(action.behavior)
                is SettingsAction.SetAfterVideoEnds -> settings.setAfterVideoEnds(action.choice)
                is SettingsAction.SetBackgroundPlay -> settings.setBackgroundPlay(action.mode)
                is SettingsAction.SetRememberSpeed -> settings.setRememberSpeed(action.enabled)
                is SettingsAction.SetAutoPip -> settings.setAutoPip(action.enabled)
                is SettingsAction.SetKeepBoost -> settings.setKeepBoost(action.enabled)
                is SettingsAction.SetSeekWhileDragging -> settings.setSeekWhileDragging(action.enabled)
                is SettingsAction.SetSeekStep -> if (action.seconds in SEEK_STEPS) settings.setSeekStepSec(action.seconds)
                is SettingsAction.SetRememberBrightness -> settings.setRememberBrightness(action.enabled)
                is SettingsAction.SetUnlockMode -> settings.setUnlockMode(action.mode)
                is SettingsAction.SetAspectButton -> settings.setAspectButton(action.mode)
                is SettingsAction.SetTimeDisplay -> settings.setTimeDisplay(action.mode)
                is SettingsAction.SetTheme -> settings.setThemeChoice(action.choice)
                is SettingsAction.SetAccent -> settings.setAccentChoice(action.choice)
                SettingsAction.ShowTutorialAgain -> settings.setGestureTutorialSeen(false)
                is SettingsAction.SetNewBadgeDays -> settings.setNewBadgeDays(action.days)
            }
        }
    }
}
