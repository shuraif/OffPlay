package dev.blackout.player.data.settings

import dev.blackout.player.domain.model.FolderSort
import dev.blackout.player.domain.model.NewVideoPolicy
import dev.blackout.player.domain.model.VideoSort

enum class DecoderMode { HARDWARE_FIRST, SOFTWARE_PREFERRED }
enum class BackgroundPlay { OFF, AUDIO_ONLY, AUDIO_WHEN_SCREEN_OFF }
enum class ResumeBehavior { ASK, AUTO, NEVER }
enum class LibraryViewMode { LIST, GRID }
enum class UnlockMode { TAP, LONG_PRESS }

/** What the player's aspect button cycles through: Fit/Crop/Stretch/100%, or fixed ratios (4:3, 16:9, ...). */
enum class AspectButton { MODES, RATIOS }

/** What the right-hand time on the player's seek bar shows: how long the video is, or how much is left. */
enum class TimeDisplay { TOTAL, REMAINING }
enum class SubtitleColor { WHITE, YELLOW }
enum class SubtitleEdge { OUTLINE, DROP_SHADOW, NONE }

/** Typed snapshot of every DataStore preference listed in CLAUDE.md §5.5. */
data class Settings(
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_FIRST,
    val backgroundPlay: BackgroundPlay = BackgroundPlay.OFF,
    val allowPassthrough: Boolean = false,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.AUTO,
    val seekStepSec: Int = 10,
    val defaultSpeed: Float = 1.0f,
    val rememberSpeed: Boolean = false,
    val rememberBrightness: Boolean = true,
    val lastBrightness: Float = -1f,
    val keepBoost: Boolean = false,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val folderSort: FolderSort = FolderSort(),
    val videoSort: VideoSort = VideoSort(),
    val newBadgeDays: Int = NewVideoPolicy.DEFAULT_WINDOW_DAYS,
    val subtitleSize: Float = 1.0f,
    val subtitleColor: SubtitleColor = SubtitleColor.WHITE,
    val subtitleEdge: SubtitleEdge = SubtitleEdge.OUTLINE,
    /** Subtitle background opacity 0..1 (default 0: pure outline on black). Not in the §5.5 key list; added with the style sheet. */
    val subtitleBackground: Float = 0f,
    val preferredAudioLang: String? = null,
    val preferredSubtitleLang: String? = null,
    val autoPip: Boolean = true,
    val unlockMode: UnlockMode = UnlockMode.TAP,
    val seekWhileDragging: Boolean = true,
    val longPressSpeed: Boolean = false,
    /** Not in the §5.5 key list; added with the aspect-ratio button. */
    val aspectButton: AspectButton = AspectButton.MODES,
    /** Not in the §5.5 key list; added with the seek-bar time option. */
    val timeDisplay: TimeDisplay = TimeDisplay.TOTAL,
    /** Not in the §5.5 key list: true once the first-video gesture tutorial has been shown and dismissed. */
    val gestureTutorialSeen: Boolean = false,
)
