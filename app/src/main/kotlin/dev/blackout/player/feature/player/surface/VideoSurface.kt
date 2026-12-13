package dev.blackout.player.feature.player.surface

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.media3.common.Player
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_SURFACE_VIEW
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import androidx.media3.ui.compose.modifiers.resizeWithContentScale
import androidx.media3.ui.compose.state.rememberPresentationState
import dev.blackout.player.feature.player.gesture.ZoomValues

/**
 * `PlayerSurface` with the aspect modes and pinch-zoom of CLAUDE.md §5.2.6. The zoom transform is read inside
 * `graphicsLayer { }` so a pinch never recomposes the surface (§8 performance rule).
 *
 * 100% (Original) sizes the surface to the video's pixel size (1 video px = 1 device px) with `requiredSize`, so a video
 * larger than the screen overflows and can be panned with the zoom translation.
 */
@Composable
fun VideoSurface(
    player: Player,
    aspectMode: AspectMode,
    zoom: () -> ZoomValues,
    videoWidthPx: Int,
    videoHeightPx: Int,
    unappliedRotation: Int = 0,
) {
    val presentation = rememberPresentationState(player)
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val transform = Modifier.graphicsLayer {
            val z = zoom()
            scaleX = z.scale
            scaleY = z.scale
            translationX = z.tx
            translationY = z.ty
        }
        if (unappliedRotation != 0) {
            RotatedSurface(player, presentation.videoSizeDp, aspectMode, transform, videoWidthPx, videoHeightPx, unappliedRotation)
        } else {
            val sized = when (aspectMode) {
                AspectMode.ORIGINAL ->
                    if (videoWidthPx > 0 && videoHeightPx > 0) {
                        with(density) { Modifier.requiredSize(videoWidthPx.toDp(), videoHeightPx.toDp()) }
                    } else {
                        Modifier.resizeWithContentScale(ContentScale.Fit, presentation.videoSizeDp)
                    }
                AspectMode.FIT -> Modifier.resizeWithContentScale(ContentScale.Fit, presentation.videoSizeDp)
                AspectMode.CROP -> Modifier.resizeWithContentScale(ContentScale.Crop, presentation.videoSizeDp)
                AspectMode.STRETCH -> Modifier.fillMaxSize()
            }
            PlayerSurface(player = player, surfaceType = SURFACE_TYPE_SURFACE_VIEW, modifier = sized.then(transform))
        }
        if (presentation.coverSurface) Box(Modifier.fillMaxSize().background(Color.Black))
    }
}

/**
 * A video whose decoder left the container rotation unapplied (FFmpeg software decoding of a portrait camera clip).
 * A `SurfaceView` cannot be rotated, so this case alone uses a `TextureView` (CLAUDE.md §5.2.6 allows it where a
 * device needs it). The frame box has the *displayed* shape and takes the zoom transform; the surface inside is laid
 * out in the video's raw shape and turned by [rotation] so it fills that box.
 */
@Composable
private fun RotatedSurface(
    player: Player,
    rawSizeDp: Size?,
    aspectMode: AspectMode,
    zoom: Modifier,
    displayedWidthPx: Int,
    displayedHeightPx: Int,
    rotation: Int,
) {
    val density = LocalDensity.current
    val displayedDp = rawSizeDp?.let { Size(it.height, it.width) }
    val frame = when (aspectMode) {
        AspectMode.ORIGINAL ->
            if (displayedWidthPx > 0 && displayedHeightPx > 0) {
                with(density) { Modifier.requiredSize(displayedWidthPx.toDp(), displayedHeightPx.toDp()) }
            } else {
                Modifier.resizeWithContentScale(ContentScale.Fit, displayedDp)
            }
        AspectMode.FIT -> Modifier.resizeWithContentScale(ContentScale.Fit, displayedDp)
        AspectMode.CROP -> Modifier.resizeWithContentScale(ContentScale.Crop, displayedDp)
        AspectMode.STRETCH -> Modifier.fillMaxSize()
    }
    BoxWithConstraints(frame.then(zoom), contentAlignment = Alignment.Center) {
        PlayerSurface(
            player = player,
            surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
            modifier = Modifier
                .requiredSize(width = maxHeight, height = maxWidth)
                .graphicsLayer { rotationZ = rotation.toFloat() },
        )
    }
}
