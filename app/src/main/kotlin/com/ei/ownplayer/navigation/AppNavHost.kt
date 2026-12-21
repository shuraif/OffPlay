package com.ei.ownplayer.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import com.ei.ownplayer.core.common.findActivity
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.ei.ownplayer.data.review.ReviewPrompter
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

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavHost(
    externalRequest: ExternalPlayRequest?,
    onExternalHandled: () -> Unit,
    onExitExternal: () -> Unit,
    modifier: Modifier = Modifier,
    reviewPrompter: ReviewPrompter? = null,
) {
    val navController = rememberNavController()
    ReviewPromptEffect(navController, reviewPrompter)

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

    // One shared-transition layout around the whole host, so an element can travel from one screen to the next
    // (a folder's name into its video list's title). Screens get the scope through [ProvideNavScope].
    SharedTransitionLayout(modifier) {
    val sharedLayout = this
    NavHost(navController = navController, startDestination = FoldersRoute) {
        composable<FoldersRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            ProvideNavScope(sharedLayout, this) {
            FoldersScreenRoute(
                onOpenFolder = { id, name -> navController.navigate(FolderVideosRoute(id, name)) },
                onOpenSearch = { navController.navigate(SearchRoute) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
            }
        }
        composable<FolderVideosRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            ProvideNavScope(sharedLayout, this) {
            FolderVideosScreenRoute(
                onBack = { navController.popBackStack() },
                onPlay = { video -> navController.navigate(PlayerRoute(folderId = video.folderId, videoId = video.id)) },
            )
            }
        }
        composable<SearchRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            ProvideNavScope(sharedLayout, this) {
            SearchScreenRoute(
                onBack = { navController.popBackStack() },
                onPlay = { video -> navController.navigate(PlayerRoute(folderId = video.folderId, videoId = video.id)) },
            )
            }
        }
        composable<SettingsRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            ProvideNavScope(sharedLayout, this) {
            SettingsScreenRoute(
                onBack = { navController.popBackStack() },
                onOpenLicences = { navController.navigate(LicencesRoute) },
            )
            }
        }
        composable<LicencesRoute>(
            enterTransition = { enter },
            exitTransition = { exit },
            popEnterTransition = { popEnter },
            popExitTransition = { popExit },
        ) {
            ProvideNavScope(sharedLayout, this) {
            LicencesScreen(onBack = { navController.popBackStack() })
            }
        }
        composable<PlayerRoute> { entry ->
            val external = entry.arguments?.getString("externalUri") != null
            ProvideNavScope(sharedLayout, this) {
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
    }
}

/**
 * Asks for a Play rating when a milestone is due, but only while a library screen is showing: never over a video,
 * and never in the middle of Settings. Re-checked on every screen change and when a new video is counted.
 */
@Composable
private fun ReviewPromptEffect(navController: androidx.navigation.NavController, prompter: ReviewPrompter?) {
    prompter ?: return
    val activity = androidx.compose.ui.platform.LocalContext.current.findActivity() ?: return
    val entry by navController.currentBackStackEntryAsState()
    val onLibrary = entry?.destination?.let {
        it.hasRoute(FoldersRoute::class) || it.hasRoute(FolderVideosRoute::class)
    } == true
    androidx.compose.runtime.LaunchedEffect(onLibrary) {
        if (!onLibrary) return@LaunchedEffect
        // A short pause so the dialog never lands on top of the screen's own entrance animation.
        kotlinx.coroutines.delay(1_500)
        prompter.promptIfDue(activity)
    }
}
