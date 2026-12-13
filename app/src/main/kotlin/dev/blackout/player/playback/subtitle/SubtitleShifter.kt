package dev.blackout.player.playback.subtitle

import kotlin.math.roundToLong

/**
 * Shifts every cue of an external text subtitle by [offsetMs] (positive = later). Cues that would end at or before
 * 0 are dropped; cues that would start before 0 are clamped to 0. Output uses `\n` line endings.
 */
object SubtitleShifter {
    fun shift(text: String, format: SubtitleFormat, offsetMs: Long): String {
        if (offsetMs == 0L) return text
        val normalized = text.replace("\r\n", "\n").replace('\r', '\n')
        return when (format) {
            SubtitleFormat.SRT -> shiftBlocks(normalized, offsetMs, SRT_TIMING, ::formatSrt)
            SubtitleFormat.VTT -> shiftBlocks(normalized, offsetMs, VTT_TIMING, ::formatVtt)
            SubtitleFormat.ASS -> shiftAss(normalized, offsetMs)
        }
    }

    // ---------- SRT / VTT: cue blocks separated by blank lines ----------

    private val SRT_TIMING = Regex("""^\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})(.*)$""")
    private val VTT_TIMING = Regex("""^\s*(?:(\d+):)?(\d{2}):(\d{2})\.(\d{1,3})\s*-->\s*(?:(\d+):)?(\d{2}):(\d{2})\.(\d{1,3})(.*)$""")
    private val BLANK_LINE = Regex("""\n[ \t]*\n""")

    private fun shiftBlocks(text: String, offsetMs: Long, timing: Regex, format: (Long) -> String): String {
        val out = ArrayList<String>()
        for (block in text.split(BLANK_LINE)) {
            if (block.isBlank()) continue
            val lines = block.split('\n').toMutableList()
            val idx = lines.indexOfFirst { "-->" in it }
            val match = if (idx >= 0) timing.matchEntire(lines[idx]) else null
            if (match == null) {
                out += block // header, NOTE or STYLE block, or a cue we cannot parse: keep untouched
                continue
            }
            val g = match.groupValues
            val start = clockMs(g[1], g[2], g[3], g[4]) + offsetMs
            val end = clockMs(g[5], g[6], g[7], g[8]) + offsetMs
            if (end <= 0L) continue
            lines[idx] = "${format(start.coerceAtLeast(0L))} --> ${format(end)}${g[9]}"
            out += lines.joinToString("\n")
        }
        return out.joinToString("\n\n") + "\n"
    }

    private fun clockMs(h: String, m: String, s: String, frac: String): Long =
        (h.ifEmpty { "0" }.toLong() * 3600 + m.toLong() * 60 + s.toLong()) * 1000 + frac.padEnd(3, '0').take(3).toLong()

    private fun formatSrt(ms: Long) = clock(ms, ',')
    private fun formatVtt(ms: Long) = clock(ms, '.')

    private fun clock(ms: Long, sep: Char): String {
        val h = ms / 3_600_000
        val m = ms / 60_000 % 60
        val s = ms / 1000 % 60
        val milli = ms % 1000
        return "%02d:%02d:%02d%c%03d".format(h, m, s, sep, milli)
    }

    // ---------- ASS / SSA: "Dialogue:" lines with centisecond times ----------

    private val ASS_TIME = Regex("""^\s*(\d+):(\d{2}):(\d{2})[.:](\d{1,2})\s*$""")

    private fun shiftAss(text: String, offsetMs: Long): String {
        var startIdx = 1
        var endIdx = 2
        var fieldCount = 10
        val out = ArrayList<String>()
        for (line in text.split('\n')) {
            when {
                line.startsWith("Format:", ignoreCase = true) && "Start" in line && "End" in line -> {
                    val names = line.substringAfter(':').split(',').map { it.trim() }
                    names.indexOf("Start").takeIf { it >= 0 }?.let { startIdx = it }
                    names.indexOf("End").takeIf { it >= 0 }?.let { endIdx = it }
                    fieldCount = names.size
                    out += line
                }
                line.startsWith("Dialogue:", ignoreCase = true) -> {
                    val shifted = shiftDialogue(line, offsetMs, startIdx, endIdx, fieldCount)
                    if (shifted != null) out += shifted
                }
                else -> out += line
            }
        }
        return out.joinToString("\n")
    }

    private fun shiftDialogue(line: String, offsetMs: Long, startIdx: Int, endIdx: Int, fieldCount: Int): String? {
        val prefix = line.substringBefore(':') + ":"
        val fields = line.substringAfter(':').trimStart().split(',', limit = fieldCount).toMutableList()
        if (fields.size <= maxOf(startIdx, endIdx)) return line
        val start = assMs(fields[startIdx]) ?: return line
        val end = assMs(fields[endIdx]) ?: return line
        val newEnd = end + offsetMs
        if (newEnd <= 0L) return null
        fields[startIdx] = formatAss((start + offsetMs).coerceAtLeast(0L))
        fields[endIdx] = formatAss(newEnd)
        return "$prefix ${fields.joinToString(",")}"
    }

    private fun assMs(raw: String): Long? {
        val m = ASS_TIME.matchEntire(raw) ?: return null
        val (h, mm, s, cs) = m.destructured
        val centis = cs.padEnd(2, '0').toLong()
        return (h.toLong() * 3600 + mm.toLong() * 60 + s.toLong()) * 1000 + centis * 10
    }

    private fun formatAss(ms: Long): String {
        val totalCs = (ms / 10.0).roundToLong()
        val h = totalCs / 360_000
        val m = totalCs / 6000 % 60
        val s = totalCs / 100 % 60
        val cs = totalCs % 100
        return "%d:%02d:%02d.%02d".format(h, m, s, cs)
    }
}
