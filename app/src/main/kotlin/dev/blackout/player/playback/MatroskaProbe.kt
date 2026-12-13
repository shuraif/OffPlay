package dev.blackout.player.playback

import dev.blackout.player.domain.model.PartialFile

/**
 * Reads the start of a Matroska (MKV/WebM) file and tells whether it is truncated: its Segment declares more bytes
 * than the file holds. A truncated file still plays from the start, but Media3 normally jumps to the end to read the
 * seek index (Cues), which is missing, and the whole playback then fails with `IO_READ_POSITION_OUT_OF_RANGE`.
 * Pure so it can be unit-tested; the container is recognised by its EBML magic, never by the file extension.
 */
object MatroskaProbe {
    /** Bytes to read from the start of a file: enough for the EBML header and the Segment header. */
    const val HEAD_BYTES = 64

    private const val EBML_MAGIC = 0x1A45DFA3L
    private const val SEGMENT_ID = 0x18538067L

    /** The file's real and declared sizes when it is a Matroska file whose Segment ends after [fileSize], else `null`. */
    fun partialFile(head: ByteArray, fileSize: Long): PartialFile? {
        if (fileSize <= 0) return null
        val segmentEnd = segmentEnd(head) ?: return null
        return if (segmentEnd > fileSize) PartialFile(actualBytes = fileSize, expectedBytes = segmentEnd) else null
    }

    /** True only for a Matroska file whose Segment ends after [fileSize]. Anything unparsable is "not truncated". */
    fun isTruncated(head: ByteArray, fileSize: Long): Boolean = partialFile(head, fileSize) != null

    /** Byte offset where the Segment ends, or `null` when [head] is not Matroska or the size is unknown. */
    fun segmentEnd(head: ByteArray): Long? {
        val ebml = readElement(head, 0) ?: return null
        if (ebml.id != EBML_MAGIC || ebml.size == null) return null
        val segmentAt = ebml.dataStart + ebml.size
        if (segmentAt > Int.MAX_VALUE) return null
        val segment = readElement(head, segmentAt.toInt()) ?: return null
        if (segment.id != SEGMENT_ID) return null
        // An "unknown size" Segment (live-streamed MKV) cannot be checked.
        return segment.size?.let { segment.dataStart + it }
    }

    private class Element(val id: Long, val size: Long?, val dataStart: Long)

    private fun readElement(b: ByteArray, at: Int): Element? {
        val id = readVint(b, at, keepMarker = true) ?: return null
        val size = readVint(b, at + id.second, keepMarker = false) ?: return null
        return Element(id.first, size.first.takeUnless { size.third }, (at + id.second + size.second).toLong())
    }

    /** EBML variable-length integer: (value, length in bytes, isUnknownSize). */
    private fun readVint(b: ByteArray, at: Int, keepMarker: Boolean): Triple<Long, Int, Boolean>? {
        if (at >= b.size) return null
        val first = b[at].toInt() and 0xFF
        if (first == 0) return null
        var length = 1
        while (first and (0x80 shr (length - 1)) == 0) length++
        if (length > 8 || at + length > b.size) return null
        var value = (if (keepMarker) first else first and (0xFF shr length)).toLong()
        var allOnes = value == (0xFFL shr length)
        for (k in 1 until length) {
            val byte = b[at + k].toInt() and 0xFF
            if (byte != 0xFF) allOnes = false
            value = (value shl 8) or byte.toLong()
        }
        return Triple(value, length, !keepMarker && allOnes)
    }
}
