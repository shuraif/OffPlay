package dev.blackout.player.playback

import java.util.Locale

/** Human-readable track descriptions (CLAUDE.md §5.3.1): `English · E-AC-3 · 5.1 · 640 kbps`. Pure strings in, text out. */
object TrackLabels {
    fun codecName(mime: String?): String? = when (mime?.lowercase()) {
        "audio/mp4a-latm" -> "AAC"
        "audio/ac3" -> "AC-3"
        "audio/eac3", "audio/eac3-joc" -> "E-AC-3"
        "audio/vnd.dts" -> "DTS"
        "audio/vnd.dts.hd" -> "DTS-HD"
        "audio/vnd.dts.hd;profile=lbr" -> "DTS Express"
        "audio/true-hd" -> "TrueHD"
        "audio/opus" -> "Opus"
        "audio/flac" -> "FLAC"
        "audio/mpeg" -> "MP3"
        "audio/mpeg-l2" -> "MP2"
        "audio/vorbis" -> "Vorbis"
        "audio/alac" -> "ALAC"
        "audio/raw" -> "PCM"
        "video/avc" -> "H.264"
        "video/hevc" -> "HEVC"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        "video/x-vnd.on2.vp8" -> "VP8"
        "video/mpeg2" -> "MPEG-2"
        "video/mp4v-es" -> "MPEG-4"
        "video/dolby-vision" -> "Dolby Vision"
        "application/x-subrip" -> "SRT"
        "text/vtt" -> "WebVTT"
        "text/x-ssa" -> "ASS"
        "application/pgs" -> "PGS"
        "application/vobsub" -> "VobSub"
        "application/dvbsubs" -> "DVB"
        "application/ttml+xml" -> "TTML"
        "application/cea-608", "application/cea-708" -> "CEA"
        else -> null
    }

    fun channels(count: Int): String? = when {
        count <= 0 -> null
        count == 1 -> "Mono"
        count == 2 -> "Stereo"
        count == 6 -> "5.1"
        count == 8 -> "7.1"
        else -> "${count}ch"
    }

    fun bitrate(bitsPerSecond: Int): String? =
        if (bitsPerSecond <= 0) null else "${(bitsPerSecond / 1000.0).let { Math.round(it) }} kbps"

    /** `English`, or `null` for unknown (`und`) / blank tags. */
    fun language(tag: String?, locale: Locale = Locale.getDefault()): String? {
        if (tag.isNullOrBlank() || tag.equals("und", ignoreCase = true)) return null
        val name = Locale.forLanguageTag(tag).getDisplayLanguage(locale)
        return name.takeIf { it.isNotBlank() && !it.equals(tag, ignoreCase = true) } ?: tag.uppercase(Locale.ROOT)
    }

    fun audio(language: String?, mime: String?, channelCount: Int, bitsPerSecond: Int, locale: Locale = Locale.getDefault()): String =
        listOfNotNull(language(language, locale) ?: "Unknown", codecName(mime), channels(channelCount), bitrate(bitsPerSecond))
            .joinToString(" · ")

    fun subtitle(language: String?, label: String?, mime: String?, locale: Locale = Locale.getDefault()): String =
        listOfNotNull(language(language, locale) ?: label?.takeIf { it.isNotBlank() } ?: "Unknown", codecName(mime))
            .joinToString(" · ")
}

/**
 * Persistable identity of a track: `<language>#<n>`, where `n` counts earlier tracks with the same language
 * (CLAUDE.md §5.5: "language+index"). Stable across sessions, unlike group indices.
 */
object TrackIds {
    const val OFF = "off"
    private const val UNKNOWN = "und"

    fun of(languages: List<String?>, index: Int): String {
        val lang = languages[index].normalized()
        val ordinal = languages.take(index).count { it.normalized() == lang }
        return "$lang#$ordinal"
    }

    /** Index in [languages] matching [id], or `null` when it no longer exists. */
    fun find(languages: List<String?>, id: String): Int? {
        val lang = id.substringBeforeLast('#', "")
        val ordinal = id.substringAfterLast('#', "").toIntOrNull() ?: return null
        if (lang.isEmpty()) return null
        return languages.indices.filter { languages[it].normalized() == lang }.getOrNull(ordinal)
    }

    private fun String?.normalized(): String = this?.takeIf { it.isNotBlank() }?.lowercase() ?: UNKNOWN
}
