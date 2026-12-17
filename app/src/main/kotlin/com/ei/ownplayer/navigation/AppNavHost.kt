package com.ei.ownplayer.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ei.ownplayer.domain.model.ExternalLaunch
import com.ei.ownplayer.feature.library.folders.FoldersRoute as FoldersScreenRoute
import com.ei.ownplayer.feature.library.search.SearchRoute as SearchScreenRoute
import com.ei.ownplayer.feature.library.videos.FolderVideosRoute as FolderVideosScreenRoute
import com.ei.ownplayer.feature.licences.LicencesScreen
import com.ei.ownplayer.feature.player.PlayerRoute as PlayerScreenRoute
import com.ei.ownplayer.feature.settings.SettingsRoute as SettingsScreenRoute
import com.ei.ownplayer.ui.theme.AmoledPalette
import com.ei.ownplayer.ui.theme.OwnPlayTheme
import com.ei.ownplayer.ui.theme.LocalAccentChoice
import com.ei.ownplayer.ui.theme.withAccent

/** Material's shared-axis (horizontal) motion for moving deeper into the app and back out of it. */
private const val MOTION_MS = 300
private val enter: EnterTransition = slideInHorizontally(tween(MOTION_MS)) { it / 8 } + fadeIn(tween(MOTION_MS))
private val exit: ExitTransition = slideOutHorizontally(tween(MOTION_MS)) { -it / 8 } + fadeOut(tween(MOTION_MS))
private val popEnter: EnterTransition = slideInHorizontally(tween(MOTION_MS)) { -it / 8 } + fadeIn(tween(MOTION_MS))
private val popExit: ExitTransition = slideOutHorizontally(tween(MOTION_MS)) { it / 8 } + fadeOut(tween(MOTION_MS))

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
        composable<FoldersRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            FoldersScreenRoute(
                onOpenFolder = { id, name -> navController.navigate(FolderVideosRoute(id, name)) },
                onOpenSearch = { navController.navigate(SearchRoute) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }
        composable<FolderVideosRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            FolderVideosScreenRoute(
                onBack = { navController.popBackStack() },
                onPlay = { video -> navController.navigate(PlayerRoute(folderId = video.folderId, videoId = video.id)) },
            )
        }
        composable<SearchRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            SearchScreenRoute(
                onBack = { navController.popBackStack() },
                onPlay = { video -> navController.navigate(PlayerRoute(folderId = video.folderId, videoId = video.id)) },
            )
        }
        composable<SettingsRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            SettingsScreenRoute(
                onBack = { navController.popBackStack() },
                onOpenLicences = { navController.navigate(LicencesRoute) },
            )
        }
        composable<LicencesRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            LicencesScreen(onBack = { navController.popBackStack() })
        }
        composable<PlayerRoute> { entry ->
            val external = entry.arguments?.getString("externalUri") != null
            // The player is always the black palette, whatever theme the rest of the app uses: video sits on black.
            OwnPlayTheme(AmoledPalette.withAccent(LocalAccentChoice.current)) {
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
