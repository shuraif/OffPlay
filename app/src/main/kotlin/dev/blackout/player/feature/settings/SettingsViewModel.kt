package dev.blackout.player.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.blackout.player.data.settings.SettingsRepository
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
                newBadgeDays = it.newBadgeDays,
                seekWhileDragging = it.seekWhileDragging,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun onAction(action: SettingsAction) {
        viewModelScope.launch {
            when (action) {
                is SettingsAction.SetDecoder -> settings.setDecoderMode(action.mode)
                is SettingsAction.SetResume -> settings.setResumeBehavior(action.behavior)
                is SettingsAction.SetNewBadgeDays -> settings.setNewBadgeDays(action.days)
                is SettingsAction.SetSeekWhileDragging -> settings.setSeekWhileDragging(action.enabled)
            }
        }
    }
}
