package dev.blackout.player.feature.player.surface

import androidx.annotation.StringRes
import dev.blackout.player.R
import dev.blackout.player.data.settings.AspectButton

/**
 * How the picture is fitted to the screen. The player's aspect button cycles one of two sets, chosen by the
 * [AspectButton] setting: the modes `Fit → Crop → Stretch → 100%` (CLAUDE.md §5.2.6), or fixed ratios
 * `Auto → 4:3 → 5:4 → 16:9 → 16:10 → 1:1 → 2.21:1 → 2.35:1 → 2.39:1`.
 *
 * A fixed [ratio] draws the picture at that shape, letterboxed inside the screen; it is meant for files stored with the
 * wrong shape (an old 4:3 rip flagged 16:9). `AUTO` is the video's own shape, drawn exactly like `FIT`.
 */
enum class AspectMode(@StringRes val labelRes: Int, val ratio: Float? = null) {
    FIT(R.string.aspect_fit),
    CROP(R.string.aspect_crop),
    STRETCH(R.string.aspect_stretch),
    ORIGINAL(R.string.aspect_original),

    AUTO(R.string.aspect_auto),
    RATIO_4_3(R.string.aspect_4_3, 4f / 3f),
    RATIO_5_4(R.string.aspect_5_4, 5f / 4f),
    RATIO_16_9(R.string.aspect_16_9, 16f / 9f),
    RATIO_16_10(R.string.aspect_16_10, 16f / 10f),
    RATIO_1_1(R.string.aspect_1_1, 1f),
    RATIO_221(R.string.aspect_2_21, 2.21f),
    RATIO_235(R.string.aspect_2_35, 2.35f),
    RATIO_239(R.string.aspect_2_39, 2.39f);

    /** The next entry of [button]'s set; a mode from the other set (or none) starts that set over. */
    fun next(button: AspectButton): AspectMode {
        val set = setOf(button)
        return set[(set.indexOf(this) + 1) % set.size]
    }

    companion object {
        private val MODES = listOf(FIT, CROP, STRETCH, ORIGINAL)
        private val RATIOS = listOf(AUTO, RATIO_4_3, RATIO_5_4, RATIO_16_9, RATIO_16_10, RATIO_1_1, RATIO_221, RATIO_235, RATIO_239)

        fun setOf(button: AspectButton): List<AspectMode> = if (button == AspectButton.RATIOS) RATIOS else MODES

        /** Where each set starts: the video's own shape either way (`Fit` / `Auto`). */
        fun startOf(button: AspectButton): AspectMode = setOf(button).first()
    }
}
