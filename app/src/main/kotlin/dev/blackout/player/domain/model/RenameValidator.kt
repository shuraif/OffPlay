package dev.blackout.player.domain.model

sealed interface RenameResult {
    data class Ok(val fullName: String) : RenameResult
    data object Blank : RenameResult
    data object InvalidCharacters : RenameResult
    data object TooLong : RenameResult
    data object Unchanged : RenameResult
}

/** Validates a new file name typed without its extension; the original extension is always kept. */
object RenameValidator {
    private const val MAX_NAME_LENGTH = 255
    private val FORBIDDEN = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

    fun validate(input: String, originalName: String): RenameResult {
        val ext = originalName.substringAfterLast('.', "")
        var base = input.trim()
        // Typing the extension again must not double it.
        if (ext.isNotEmpty() && base.endsWith(".$ext", ignoreCase = true)) base = base.dropLast(ext.length + 1).trimEnd()
        if (base.isEmpty()) return RenameResult.Blank
        if (base.any { it in FORBIDDEN || it.isISOControl() } || base.startsWith('.') || base.endsWith('.')) {
            return RenameResult.InvalidCharacters
        }
        val full = if (ext.isEmpty()) base else "$base.$ext"
        if (full.length > MAX_NAME_LENGTH) return RenameResult.TooLong
        if (full == originalName) return RenameResult.Unchanged
        return RenameResult.Ok(full)
    }

    /** The editable part of a file name: everything before the extension. */
    fun baseName(fileName: String): String =
        if ('.' in fileName && fileName.substringBeforeLast('.').isNotEmpty()) fileName.substringBeforeLast('.') else fileName
}
