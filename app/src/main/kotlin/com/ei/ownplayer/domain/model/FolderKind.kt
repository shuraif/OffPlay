package com.ei.ownplayer.domain.model

/**
 * What kind of place a folder is, guessed from its path, so the folder list can show a fitting icon instead of the
 * same one for every folder. Pure; no Android imports.
 */
enum class FolderKind { CAMERA, SCREEN_RECORDING, DOWNLOADS, WHATSAPP, TELEGRAM, MESSAGING, MOVIES, OTHER }

object FolderKindPolicy {
    /** Other apps' folder names for received or shared videos; they share one chat icon. Whole words, ignoring case. */
    private val MESSAGING = listOf("signal", "messenger", "viber", "line", "wechat", "snapchat", "instagram", "sharechit", "shareit")

    /**
     * [path] is MediaStore's `RELATIVE_PATH` (`DCIM/Camera/`) and [name] the folder's own name. The more specific
     * kinds are tried first, so `Movies/Screen recordings/` is a screen recording and not "Movies". A folder the user
     * happens to name like an app gets that app's icon; there is no way to tell, and it only changes a picture.
     */
    fun of(path: String, name: String): FolderKind {
        val parts = path.replace('\\', '/').split('/').map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        val own = name.trim().lowercase()
        val words = (parts + own).flatMap { it.split(' ', '_', '-', '.') }.filter { it.isNotEmpty() }.toSet()
        val joined = (parts + own).joinToString("/")
        return when {
            // "Screen recordings", "Screen_Recorder", "ScreenRecord", ...
            "screen record" in joined.replace('_', ' ').replace('-', ' ') || "screenrecord" in joined -> FolderKind.SCREEN_RECORDING
            "whatsapp" in words || "com.whatsapp" in joined -> FolderKind.WHATSAPP
            "telegram" in words || "org.telegram.messenger" in joined -> FolderKind.TELEGRAM
            MESSAGING.any { it in words } -> FolderKind.MESSAGING
            own == "camera" || parts.firstOrNull() == "dcim" -> FolderKind.CAMERA
            parts.firstOrNull() in setOf("download", "downloads") || own in setOf("download", "downloads") -> FolderKind.DOWNLOADS
            parts.firstOrNull() == "movies" || own == "movies" -> FolderKind.MOVIES
            else -> FolderKind.OTHER
        }
    }
}
