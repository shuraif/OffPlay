package dev.blackout.player.domain.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Resolution badge shown on thumbnails. Deliberately has no HDR variant: HDR is never guessed (§5.1.4). */
enum class ResolutionTag(val label: String) {
    P480("480p"),
    P720("720p"),
    P1080("1080p"),
    P1440("1440p"),
    K4("4K"),
    K8("8K");

    companion object {
        /**
         * Derives the tag from the video's dimensions, orientation-independent.
         *
         * The short side is the primary signal (1080p == 1080 short side). Cinemascope crops such as 1920x800
         * would then read as "720p", so a standard *long-side* width (1280/1920/3840/7680, ±3%) is also
         * considered and the larger of the two tags wins.
         */
        fun from(width: Int, height: Int): ResolutionTag? {
            if (width <= 0 || height <= 0) return null
            val short = min(width, height)
            val long = max(width, height)
            val byShort = fromShortSide(short)
            val byWidth = fromStandardLongSide(long)
            return listOfNotNull(byShort, byWidth).maxByOrNull { it.ordinal }
        }

        private fun fromShortSide(short: Int): ResolutionTag? = when {
            short >= 3600 -> K8
            short >= 1900 -> K4
            short >= 1300 -> P1440
            short >= 960 -> P1080
            short >= 640 -> P720
            short >= 420 -> P480
            else -> null
        }

        private val standardLongSides = listOf(
            7680 to K8,
            3840 to K4,
            1920 to P1080,
            1280 to P720,
        )

        private fun fromStandardLongSide(long: Int): ResolutionTag? =
            standardLongSides.firstOrNull { (px, _) -> abs(long - px) <= px * 0.03 }?.second
    }
}
