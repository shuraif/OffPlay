package com.ei.ownplayer.data.settings

import com.ei.ownplayer.domain.model.FolderSort
import com.ei.ownplayer.domain.model.NewVideoPolicy
import com.ei.ownplayer.domain.model.VideoSort

enum class DecoderMode { HARDWARE_FIRST, SOFTWARE_PREFERRED }
enum class BackgroundPlay { OFF, AUDIO_ONLY, AUDIO_WHEN_SCREEN_OFF }
enum class ResumeBehavior { ASK, AUTO, NEVER }

/** What the player does when a video ends: move on to the next in the folder, stay on the last frame, or leave. */
enum class AfterVideoEnds { PLAY_NEXT, STOP, BACK_TO_LIST }
enum class LibraryViewMode { LIST, GRID }
enum class UnlockMode { TAP, LONG_PRESS }

/** What the player's aspect button cycles through: Fit/Crop/Stretch/100%, or fixed ratios (4:3, 16:9, ...). */
enum class AspectButton { MODES, RATIOS }

/** What the right-hand time on the player's seek bar shows: how long the video is, or how much is left. */
enum class TimeDisplay { TOTAL, REMAINING }
/**
 * The app's colour theme. [AMOLED] is the original pure-black look and the default; [MIDNIGHT] is deep navy. The three
 * Material You choices take their colours from the wallpaper: always dark, always light, or dark or light to match the
 * phone. The player screen stays on the AMOLED palette whatever is chosen. Saved names from earlier test builds that no
 * longer exist (`DARK`, `LIGHT`, `SYSTEM`, `MATERIAL_YOU`) fall back to [AMOLED].
 */
enum class ThemeChoice { AMOLED, MIDNIGHT, MATERIAL_YOU_DARK, MATERIAL_YOU_LIGHT, MATERIAL_YOU_SYSTEM }

/** An accent colour that replaces the theme's own on every screen. [DEFAULT] keeps the theme's accent. */
enum class AccentChoice { DEFAULT, GREEN, PURPLE, ORANGE, PINK, TEAL }
enum class SubtitleColor { WHITE, YELLOW }
enum class SubtitleEdge { OUTLINE, DROP_SHADOW, NONE }

/** Typed snapshot of every DataStore preference listed in CLAUDE.md §5.5. */
data class Settings(
    val decoderMode: DecoderMode = DecoderMode.HARDWARE_FIRST,
    val backgroundPlay: BackgroundPlay = BackgroundPlay.OFF,
    val allowPassthrough: Boolean = false,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.AUTO,
    /** Not in the §5.5 key list; added with the "When a video ends" choice. */
    val afterVideoEnds: AfterVideoEnds = AfterVideoEnds.PLAY_NEXT,
    val seekStepSec: Int = 10,
    val defaultSpeed: Float = 1.0f,
    val rememberSpeed: Boolean = false,
    val rememberBrightness: Boolean = true,
    val lastBrightness: Float = -1f,
    val keepBoost: Boolean = false,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    /** Not in the §5.5 key list; list or grid for the folders screen, kept apart from the videos' [libraryViewMode]. */
    val folderViewMode: LibraryViewMode = LibraryViewMode.LIST,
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
    /** Not in the §5.5 key list: true once the user has scrolled the selection action bar, so its scroll hint stops. */
    val selectionBarHintSeen: Boolean = false,
    /** Not in the §5.5 key list; added with colour themes. */
    val themeChoice: ThemeChoice = ThemeChoice.MIDNIGHT,
    /** Not in the §5.5 key list; added with colour themes. */
    val accentChoice: AccentChoice = AccentChoice.GREEN,
    /** Not in the §5.5 key list; how many videos the user has really watched (see `PlayCountPolicy`). */
    val completedPlaybacks: Int = 0,
    /** Not in the §5.5 key list; how many of the `ReviewPolicy` milestones have already been handled. */
    val reviewPromptsHandled: Int = 0,
)
