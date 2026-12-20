package com.ei.ownplayer.domain.model

import com.ei.ownplayer.domain.usecase.nameCollator

/** Copy duplicates the file in another folder; Move changes the folder of the same file. */
enum class TransferKind { COPY, MOVE }

/** Live state of a running transfer; [bytesTotal] is 0 for a move, which has no bytes to count. */
data class TransferProgress(
    val kind: TransferKind,
    /** 1-based number of the file being handled, of [fileCount]. */
    val fileIndex: Int,
    val fileCount: Int,
    val currentName: String,
    val bytesDone: Long = 0L,
    val bytesTotal: Long = 0L,
    /** Files finished so far; what a cancel leaves behind. */
    val completed: Int = 0,
) {
    /** 0..1 over all files, or `null` when there are no bytes to count. */
    val fraction: Float? get() = if (bytesTotal > 0) (bytesDone.toFloat() / bytesTotal).coerceIn(0f, 1f) else null
}

/** A folder a selection can be sent to. [path] is MediaStore's `RELATIVE_PATH`, normalised (`Movies/Trips/`). */
data class DestinationFolder(val path: String, val name: String, val videoCount: Int)

/**
 * Where copy and move may put videos. MediaStore only accepts some top-level folders for videos, and only Copy can
 * reach Downloads (a copy is a new file written through the Downloads collection; a move would change a video's
 * collection). Pure; no Android imports.
 */
object DestinationPolicy {
    private val VIDEO_ROOTS = setOf("Movies", "DCIM", "Pictures")
    private val COPY_ROOTS = VIDEO_ROOTS + "Download"

    /** The folder new folders are created in. */
    const val NEW_FOLDER_ROOT = "Movies"

    /** `Movies/Trips`, `/Movies//Trips/` and `Movies\Trips` all become `Movies/Trips/`; blank, `/` and `..` give `null`. */
    fun normalize(path: String): String? {
        val parts = path.replace('\\', '/').split('/').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty() || parts.any { it == "." || it == ".." }) return null
        return parts.joinToString("/", postfix = "/")
    }

    fun isAllowed(kind: TransferKind, path: String): Boolean {
        val normal = normalize(path) ?: return false
        val root = normal.substringBefore('/')
        return root in if (kind == TransferKind.COPY) COPY_ROOTS else VIDEO_ROOTS
    }

    /**
     * Turns the document id of a folder picked in the system file manager (`primary:Movies/Trips`) into a MediaStore
     * path (`Movies/Trips/`). Only phone storage (`primary`) maps; an SD card or other volume (`1A2B-3C4D:...`) and the
     * storage root give `null`. Such a folder is written through the picker's own grant instead.
     */
    fun pathFromDocumentId(documentId: String): String? {
        if (documentId.substringBefore(':', "") != "primary") return null
        return normalize(documentId.substringAfter(':', ""))
    }

    /** The path of a new folder called [name] under [NEW_FOLDER_ROOT]. [name] must already be validated. */
    fun newFolderPath(name: String): String = "$NEW_FOLDER_ROOT/${name.trim()}/"

    /**
     * The folders [selected] can be sent to, from every folder in [library]: only allowed ones, and never the
     * folder all the selected videos already sit in. Sorted by name, ignoring case.
     */
    fun folders(library: List<VideoItem>, selected: List<VideoItem>, kind: TransferKind): List<DestinationFolder> {
        val collator = nameCollator()
        val selectedPaths = selected.map { normalize(it.folderPath) }
        return library
            .mapNotNull { v -> normalize(v.folderPath)?.let { it to v } }
            .groupBy({ it.first }, { it.second })
            // A folder is pointless as a destination when every selected video is already in it.
            .filterKeys { path -> isAllowed(kind, path) && !(selectedPaths.isNotEmpty() && selectedPaths.all { it == path }) }
            .map { (path, items) ->
                DestinationFolder(path, items.first().folderName.ifBlank { path.trimEnd('/').substringAfterLast('/') }, items.size)
            }
            .sortedWith { a, b -> collator.compare(a.name, b.name).takeIf { it != 0 } ?: a.path.compareTo(b.path) }
    }
}

sealed interface FolderNameResult {
    data class Ok(val name: String) : FolderNameResult
    data object Blank : FolderNameResult
    data object InvalidCharacters : FolderNameResult
    data object TooLong : FolderNameResult
}

/** Checks the name of a new folder: one path segment, no characters Android file systems reject. */
object FolderNameValidator {
    private const val MAX_LENGTH = 100
    private val FORBIDDEN = setOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

    fun validate(raw: String): FolderNameResult {
        val name = raw.trim()
        return when {
            name.isEmpty() -> FolderNameResult.Blank
            name.length > MAX_LENGTH -> FolderNameResult.TooLong
            name.any { it in FORBIDDEN || it.isISOControl() } || name.all { it == '.' } || name.endsWith('.') ->
                FolderNameResult.InvalidCharacters
            else -> FolderNameResult.Ok(name)
        }
    }
}

/** Picks a file name that is free in the destination: `clip.mp4` -> `clip (1).mp4` -> `clip (2).mp4`. */
object UniqueName {
    /** [taken] holds the names already in the folder, lower-cased; the caller adds the chosen name afterwards. */
    fun pick(name: String, taken: Set<String>): String {
        if (name.lowercase() !in taken) return name
        val dot = name.lastIndexOf('.')
        val (base, ext) = if (dot > 0) name.substring(0, dot) to name.substring(dot) else name to ""
        var n = 1
        while ("$base ($n)$ext".lowercase() in taken) n++
        return "$base ($n)$ext"
    }
}
