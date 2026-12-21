package com.ei.ownplayer.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.NewVideoPolicy
import com.ei.ownplayer.domain.model.VideoSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** The only reader/writer of DataStore. Composables must never touch DataStore directly. */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<Settings> = dataStore.data.map { it.toSettings() }.distinctUntilChanged()

    suspend fun setLibraryViewMode(mode: LibraryViewMode) = edit { it[SettingsKeys.libraryViewMode] = mode.name }
    suspend fun setFolderViewMode(mode: LibraryViewMode) = edit { it[SettingsKeys.folderViewMode] = mode.name }
    suspend fun setFolderSort(sort: FolderSort) = edit { it[SettingsKeys.folderSort] = sort.encode() }
    suspend fun setVideoSort(sort: VideoSort) = edit { it[SettingsKeys.videoSort] = sort.encode() }

    suspend fun setNewBadgeDays(days: Int) {
        require(days in NewVideoPolicy.ALLOWED_WINDOWS_DAYS) { "Unsupported NEW window: $days" }
        edit { it[SettingsKeys.newBadgeDays] = days }
    }

    suspend fun setDecoderMode(mode: DecoderMode) = edit { it[SettingsKeys.decoderMode] = mode.name }
    suspend fun setBackgroundPlay(mode: BackgroundPlay) = edit { it[SettingsKeys.backgroundPlay] = mode.name }
    suspend fun setAllowPassthrough(value: Boolean) = edit { it[SettingsKeys.allowPassthrough] = value }
    suspend fun setResumeBehavior(value: ResumeBehavior) = edit { it[SettingsKeys.resumeBehavior] = value.name }
    suspend fun setAfterVideoEnds(value: AfterVideoEnds) = edit { it[SettingsKeys.afterVideoEnds] = value.name }
    suspend fun setSeekStepSec(value: Int) = edit { it[SettingsKeys.seekStepSec] = value }
    suspend fun setDefaultSpeed(value: Float) = edit { it[SettingsKeys.defaultSpeed] = value }
    suspend fun setRememberSpeed(value: Boolean) = edit { it[SettingsKeys.rememberSpeed] = value }
    suspend fun setRememberBrightness(value: Boolean) = edit { it[SettingsKeys.rememberBrightness] = value }
    suspend fun setLastBrightness(value: Float) = edit { it[SettingsKeys.lastBrightness] = value }
    suspend fun setKeepBoost(value: Boolean) = edit { it[SettingsKeys.keepBoost] = value }
    suspend fun setSubtitleSize(value: Float) = edit { it[SettingsKeys.subtitleSize] = value }
    suspend fun setSubtitleColor(value: SubtitleColor) = edit { it[SettingsKeys.subtitleColor] = value.name }
    suspend fun setSubtitleEdge(value: SubtitleEdge) = edit { it[SettingsKeys.subtitleEdge] = value.name }
    suspend fun setSubtitleBackground(value: Float) = edit { it[SettingsKeys.subtitleBackground] = value.coerceIn(0f, 1f) }
    suspend fun setAutoPip(value: Boolean) = edit { it[SettingsKeys.autoPip] = value }
    suspend fun setUnlockMode(value: UnlockMode) = edit { it[SettingsKeys.unlockMode] = value.name }
    suspend fun setSeekWhileDragging(value: Boolean) = edit { it[SettingsKeys.seekWhileDragging] = value }
    suspend fun setLongPressSpeed(value: Boolean) = edit { it[SettingsKeys.longPressSpeed] = value }
    suspend fun setAspectButton(value: AspectButton) = edit { it[SettingsKeys.aspectButton] = value.name }
    suspend fun setTimeDisplay(value: TimeDisplay) = edit { it[SettingsKeys.timeDisplay] = value.name }
    suspend fun setGestureTutorialSeen(value: Boolean) = edit { it[SettingsKeys.gestureTutorialSeen] = value }
    suspend fun setSelectionBarHintSeen(value: Boolean) = edit { it[SettingsKeys.selectionBarHintSeen] = value }
    suspend fun setThemeChoice(value: ThemeChoice) = edit { it[SettingsKeys.themeChoice] = value.name }
    suspend fun setAccentChoice(value: AccentChoice) = edit { it[SettingsKeys.accentChoice] = value.name }

    /** Counts one more watched video. Atomic, so the service and the UI can never lose an increment. */
    suspend fun addCompletedPlayback() = edit {
        it[SettingsKeys.completedPlaybacks] = (it[SettingsKeys.completedPlaybacks] ?: 0) + 1
    }

    /** Records that the milestones up to [handled] have been dealt with, so they are never asked again. */
    suspend fun setReviewPromptsHandled(handled: Int) = edit { it[SettingsKeys.reviewPromptsHandled] = handled }

    suspend fun setPreferredAudioLang(value: String?) = edit {
        if (value == null) it.remove(SettingsKeys.preferredAudioLang) else it[SettingsKeys.preferredAudioLang] = value
    }

    suspend fun setPreferredSubtitleLang(value: String?) = edit {
        if (value == null) it.remove(SettingsKeys.preferredSubtitleLang) else it[SettingsKeys.preferredSubtitleLang] = value
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit { block(it) }
    }
}

private inline fun <reified E : Enum<E>> Preferences.enum(
    key: Preferences.Key<String>,
    default: E,
): E = this[key]?.let { raw -> enumValues<E>().firstOrNull { it.name == raw } } ?: default

internal fun Preferences.toSettings(): Settings {
    val d = Settings()
    return Settings(
        decoderMode = enum(SettingsKeys.decoderMode, d.decoderMode),
        backgroundPlay = enum(SettingsKeys.backgroundPlay, d.backgroundPlay),
        allowPassthrough = this[SettingsKeys.allowPassthrough] ?: d.allowPassthrough,
        resumeBehavior = enum(SettingsKeys.resumeBehavior, d.resumeBehavior),
        afterVideoEnds = enum(SettingsKeys.afterVideoEnds, d.afterVideoEnds),
        seekStepSec = this[SettingsKeys.seekStepSec] ?: d.seekStepSec,
        defaultSpeed = this[SettingsKeys.defaultSpeed] ?: d.defaultSpeed,
        rememberSpeed = this[SettingsKeys.rememberSpeed] ?: d.rememberSpeed,
        rememberBrightness = this[SettingsKeys.rememberBrightness] ?: d.rememberBrightness,
        lastBrightness = this[SettingsKeys.lastBrightness] ?: d.lastBrightness,
        keepBoost = this[SettingsKeys.keepBoost] ?: d.keepBoost,
        libraryViewMode = enum(SettingsKeys.libraryViewMode, d.libraryViewMode),
        folderViewMode = enum(SettingsKeys.folderViewMode, d.folderViewMode),
        folderSort = FolderSort.decode(this[SettingsKeys.folderSort]),
        videoSort = VideoSort.decode(this[SettingsKeys.videoSort]),
        newBadgeDays = (this[SettingsKeys.newBadgeDays] ?: d.newBadgeDays)
            .takeIf { it in NewVideoPolicy.ALLOWED_WINDOWS_DAYS } ?: d.newBadgeDays,
        subtitleSize = this[SettingsKeys.subtitleSize] ?: d.subtitleSize,
        subtitleColor = enum(SettingsKeys.subtitleColor, d.subtitleColor),
        subtitleEdge = enum(SettingsKeys.subtitleEdge, d.subtitleEdge),
        subtitleBackground = this[SettingsKeys.subtitleBackground] ?: d.subtitleBackground,
        preferredAudioLang = this[SettingsKeys.preferredAudioLang],
        preferredSubtitleLang = this[SettingsKeys.preferredSubtitleLang],
        autoPip = this[SettingsKeys.autoPip] ?: d.autoPip,
        unlockMode = enum(SettingsKeys.unlockMode, d.unlockMode),
        seekWhileDragging = this[SettingsKeys.seekWhileDragging] ?: d.seekWhileDragging,
        longPressSpeed = this[SettingsKeys.longPressSpeed] ?: d.longPressSpeed,
        aspectButton = enum(SettingsKeys.aspectButton, d.aspectButton),
        timeDisplay = enum(SettingsKeys.timeDisplay, d.timeDisplay),
        gestureTutorialSeen = this[SettingsKeys.gestureTutorialSeen] ?: d.gestureTutorialSeen,
        selectionBarHintSeen = this[SettingsKeys.selectionBarHintSeen] ?: d.selectionBarHintSeen,
        themeChoice = enum(SettingsKeys.themeChoice, d.themeChoice),
        accentChoice = enum(SettingsKeys.accentChoice, d.accentChoice),
        completedPlaybacks = (this[SettingsKeys.completedPlaybacks] ?: d.completedPlaybacks).coerceAtLeast(0),
        reviewPromptsHandled = (this[SettingsKeys.reviewPromptsHandled] ?: d.reviewPromptsHandled).coerceAtLeast(0),
    )
}
