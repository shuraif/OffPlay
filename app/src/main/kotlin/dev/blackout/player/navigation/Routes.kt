package dev.blackout.player.navigation

import kotlinx.serialization.Serializable

@Serializable data object FoldersRoute
@Serializable data class FolderVideosRoute(val folderId: Long, val folderName: String)
@Serializable data object SearchRoute

/** Either a library item (`folderId` + `videoId`) or an external URI (`externalUri`). */
@Serializable
data class PlayerRoute(
    val folderId: Long = -1L,
    val videoId: Long = -1L,
    val externalUri: String? = null,
    val title: String? = null,
    val startPositionMs: Long = 0L,
)

@Serializable data object SettingsRoute
@Serializable data object LicencesRoute
