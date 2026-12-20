package com.ei.ownplayer.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

/**
 * The scope that lets one element travel between two screens: a folder's name on the folders screen glides into the
 * title of that folder's video list when it opens, and back when you leave. [shared] is the layout around the whole
 * navigation host; [visibility] is the screen's own enter/exit animation. Both are `null` outside the host (previews,
 * tests), and then [sharedAcrossScreens] does nothing, so screens never depend on it being there.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
class NavSharedScope(val shared: SharedTransitionScope, val visibility: AnimatedVisibilityScope)

val LocalNavSharedScope = compositionLocalOf<NavSharedScope?> { null }

/** Gives the screen inside a `composable<…>` route the navigation scope, so its elements can be shared. */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun ProvideNavScope(shared: SharedTransitionScope, visibility: AnimatedVisibilityScope, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNavSharedScope provides NavSharedScope(shared, visibility), content = content)
}

/**
 * Marks this element as the same thing on two screens, by [key]. When the route changes it glides and resizes from its
 * place on one screen to its place on the other, on a damped spring, while the rest of each screen keeps the normal
 * slide. Like every Compose animation it follows the system animation scale, so it is skipped when animations are off.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.sharedAcrossScreens(key: Any): Modifier {
    val scope = LocalNavSharedScope.current ?: return this
    return with(scope.shared) {
        this@sharedAcrossScreens.sharedBounds(
            sharedContentState = rememberSharedContentState(key = key),
            animatedVisibilityScope = scope.visibility,
            boundsTransform = { _, _ -> spring(dampingRatio = 0.9f, stiffness = 420f) },
            resizeMode = SharedTransitionScope.ResizeMode.ScaleToBounds(),
        )
    }
}

/** The key that ties a folder's name on the folders screen to the title of its video list. */
fun folderNameKey(folderId: Long): String = "nav-folder-name-$folderId"
