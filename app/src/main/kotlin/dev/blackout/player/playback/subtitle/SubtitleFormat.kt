package dev.blackout.player.playback.subtitle

/** External subtitle formats we can attach and shift (CLAUDE.md §4.4, §5.3.2). */
enum class SubtitleFormat(val mimeType: String, val extensions: List<String>) {
    SRT("application/x-subrip", listOf("srt")),
    VTT("text/vtt", listOf("vtt")),
    ASS("text/x-ssa", listOf("ass", "ssa"));

    companion object {
        fun fromFileName(name: String?): SubtitleFormat? {
            val ext = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
            return entries.firstOrNull { ext in it.extensions }
        }

        val allExtensions: List<String> = entries.flatMap { it.extensions }
    }
}
