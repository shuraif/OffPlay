package dev.blackout.player.playback

import android.content.Context
import android.media.AudioManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** Media stream volume for the right-side swipe (CLAUDE.md §5.2.3, 0–100% part; boost comes later). */
@Singleton
class SystemVolume @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audio = context.getSystemService(AudioManager::class.java)

    fun currentFraction(): Float =
        VolumeMath.fractionFor(audio.getStreamVolume(STREAM), audio.getStreamMinVolume(STREAM), audio.getStreamMaxVolume(STREAM))

    /** One hardware volume step as a fraction of the full range. */
    fun stepFraction(): Float {
        val range = audio.getStreamMaxVolume(STREAM) - audio.getStreamMinVolume(STREAM)
        return if (range <= 0) 1f else 1f / range
    }

    /** Applies [fraction] (0..1) to the media stream without showing the system volume UI; returns the real level in %. */
    fun setFraction(fraction: Float): Int {
        val min = audio.getStreamMinVolume(STREAM)
        val max = audio.getStreamMaxVolume(STREAM)
        val index = VolumeMath.indexFor(fraction, min, max)
        try {
            if (index != audio.getStreamVolume(STREAM)) audio.setStreamVolume(STREAM, index, /* flags = */ 0)
        } catch (_: SecurityException) {
            // Do Not Disturb can refuse volume changes; the returned percent then reports the unchanged level.
        }
        return VolumeMath.percentFor(audio.getStreamVolume(STREAM), min, max)
    }

    private companion object {
        const val STREAM = AudioManager.STREAM_MUSIC
    }
}

/** Pure mapping between a 0..1 level and the stream's discrete volume steps. */
object VolumeMath {
    fun indexFor(fraction: Float, min: Int, max: Int): Int {
        if (max <= min) return min
        return (min + fraction.coerceIn(0f, 1f) * (max - min)).roundToInt().coerceIn(min, max)
    }

    fun fractionFor(index: Int, min: Int, max: Int): Float =
        if (max <= min) 0f else ((index - min).toFloat() / (max - min)).coerceIn(0f, 1f)

    fun percentFor(index: Int, min: Int, max: Int): Int = (fractionFor(index, min, max) * 100).roundToInt()
}
