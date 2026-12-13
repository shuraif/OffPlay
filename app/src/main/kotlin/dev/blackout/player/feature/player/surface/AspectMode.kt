package dev.blackout.player.feature.player.surface

import androidx.annotation.StringRes
import dev.blackout.player.R

/** Aspect-ratio cycle `Fit → Crop → Stretch → 100%` (CLAUDE.md §5.2.6). */
enum class AspectMode(@StringRes val labelRes: Int) {
    FIT(R.string.aspect_fit),
    CROP(R.string.aspect_crop),
    STRETCH(R.string.aspect_stretch),
    ORIGINAL(R.string.aspect_original);

    fun next(): AspectMode = entries[(ordinal + 1) % entries.size]
}
