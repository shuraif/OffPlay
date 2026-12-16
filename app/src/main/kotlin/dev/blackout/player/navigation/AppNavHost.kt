package dev.blackout.player.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.blackout.player.domain.model.ExternalLaunch
import dev.blackout.player.feature.library.folders.FoldersRoute as FoldersScreenRoute
import dev.blackout.player.feature.library.search.SearchRoute as SearchScreenRoute
import dev.blackout.player.feature.library.videos.FolderVideosRoute as FolderVideosScreenRoute
import dev.blackout.player.feature.player.PlayerRoute as PlayerScreenRoute
import dev.blackout.player.feature.settings.SettingsRoute as SettingsScreenRoute
import dev.blackout.player.ui.theme.AmoledPalette
import dev.blackout.player.ui.theme.BlackoutTheme
import dev.blackout.player.ui.theme.LocalAccentChoice
import dev.blackout.player.ui.theme.withAccent

/** A request from another app, delivered by `MainActivity` (`onCreate` and `onNewIntent`). */
data class ExternalPlayRequest(val launch: ExternalLaunch, val token: Long)

@Composable
fun AppNavHost(
    externalRequest: ExternalPlayRequest?,
    onExternalHandled: () -> Unit,
    onExitExternal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()

    androidx.compose.runtime.LaunchedEffect(externalRequest?.token) {
        val request = externalRequest ?: return@LaunchedEffect
        navController.navigate(
            PlayerRoute(
                externalUri = request.launch.uri,
                title = request.launch.title,
                startPositionMs = request.launch.startPositionMs ?: 0L,
            ),
        ) { launchSingleTop = false }
        onExternalHandled()
    }

    NavHost(navController = navController, startDestination = FoldersRoute, modifier = modifier) {
        composable<FoldersRoute> {
            FoldersScreenRoute(
                onOpenFolder = { id, name -> navController.navigate(FolderVideosRoute(id, name)) },
                onOpenSearch = { navController.navigate(SearchRoute) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }
        composable<FolderVideosRoute> {
            FolderVideosScreenRoute(
                onBack = { navController.popBackStack() },
                onPlay = { video -> navController.navigate(PlayerRoute(folderId = video.folderId, videoId = video.id)) },
            )
        }
        composable<SearchRoute> {
            SearchScreenRoute(
                onBack = { navController.popBackStack() },
                onPlay = { video -> navController.navigate(PlayerRoute(folderId = video.folderId, videoId = video.id)) },
            )
        }
        composable<SettingsRoute> {
            SettingsScreenRoute(onBack = { navController.popBackStack() })
        }
        composable<PlayerRoute> { entry ->
            val external = entry.arguments?.getString("externalUri") != null
            // The player is always the black palette, whatever theme the rest of the app uses: video sits on black.
            BlackoutTheme(AmoledPalette.withAccent(LocalAccentChoice.current)) {
                PlayerScreenRoute(
                    onExit = {
                        // Opened by another app: Back returns to the caller, not the library (§5.1.5).
                        if (external && navController.previousBackStackEntry?.destination?.route == null) {
                            onExitExternal()
                        } else if (!navController.popBackStack()) {
                            onExitExternal()
                        }
                    },
                )
            }
        }
    }
}
