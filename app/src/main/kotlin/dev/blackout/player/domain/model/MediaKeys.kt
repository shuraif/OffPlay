package dev.blackout.player.domain.model

import java.security.MessageDigest

/** Stable keys for the `playback_progress` table (§5.1.5 / §5.5). */
object MediaKeys {
    fun forMediaStoreId(id: Long): String = "ms:$id"

    fun forUri(uri: String, sizeBytes: Long, displayName: String): String =
        "uri:${sha256(uri)}:$sizeBytes:$displayName"

    /** Key for an external URI: MediaStore id when the URI resolves to a row, else the hashed fallback. */
    fun forExternal(uri: String, sizeBytes: Long, displayName: String): String =
        mediaStoreVideoId(uri)?.let(::forMediaStoreId) ?: forUri(uri, sizeBytes, displayName)

    private val mediaUri = Regex("""^content://media/[^/]+/video/media/(\d+)(?:[/?#].*)?$""")
    private val documentUri = Regex("""^content://com\.android\.providers\.media\.documents/document/video(?:%3A|:)(\d+)$""")

    /** MediaStore `_ID` of a video URI, or `null` for any other URI. */
    fun mediaStoreVideoId(uri: String): Long? =
        (mediaUri.find(uri) ?: documentUri.find(uri))?.groupValues?.get(1)?.toLongOrNull()

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}
