package dev.blackout.player.feature.settings

import androidx.compose.runtime.Immutable
import dev.blackout.player.data.settings.DecoderMode
import dev.blackout.player.data.settings.ResumeBehavior
import dev.blackout.player.domain.model.NewVideoPolicy

@Immutable
data class SettingsUiState(
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_FIRST,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.AUTO,
    val newBadgeDays: Int = NewVideoPolicy.DEFAULT_WINDOW_DAYS,
    val seekWhileDragging: Boolean = true,
)

sealed interface SettingsAction {
    data class SetDecoder(val mode: DecoderMode) : SettingsAction
    data class SetResume(val behavior: ResumeBehavior) : SettingsAction
    data class SetNewBadgeDays(val days: Int) : SettingsAction
    data class SetSeekWhileDragging(val enabled: Boolean) : SettingsAction
}
