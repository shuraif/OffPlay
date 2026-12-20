package com.ei.ownplayer.feature.library.components

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import coil3.video.videoFramePercent
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.TimeFormat
import com.ei.ownplayer.domain.model.ResolutionTag
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Black
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1

/**
 * Thumbnail (frame at 10% of duration) with the §5.1.4 overlays: duration, resolution, NEW and
 * the resume bar. The caller sizes it via [modifier].
 */
@Composable
fun VideoThumbnailFrame(
    video: VideoItem,
    isNew: Boolean,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
) {
    val context = LocalContext.current
    val model = remember(video.uri) {
        ImageRequest.Builder(context)
            .data(Uri.parse(video.uri))
            .videoFramePercent(0.1)
            .crossfade(true)
            .build()
    }

    Box(modifier.background(Black)) {
        AsyncImage(
            model = model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().background(Surface1),
        )

        if (isNew) {
            NewBadge(Modifier.align(Alignment.TopStart).padding(4.dp))
        }

        Row(Modifier.align(Alignment.TopEnd).padding(4.dp)) {
            ResolutionTag.from(video.width, video.height)?.let { tag ->
                OverlayPill(tag.label)
            }
        }

        OverlayPill(
            text = TimeFormat.duration(video.durationMs),
            modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
        )

        if (video.showsResumeBar) {
            ResumeProgressBar(
                fraction = video.progressFraction,
                modifier = Modifier.align(Alignment.BottomStart),
            )
        }

        // While selecting: a black veil plus a check (selected) or an empty ring (not selected). The veil fades and the
        // check pops with a small overshoot, so a tap is felt. Both are skipped when system animations are off.
        if (selected != null) {
            val veil by animateFloatAsState(if (selected) 0.45f else 0f, tween(160), label = "selectionVeil")
            if (veil > 0f) Box(Modifier.fillMaxSize().background(Black.copy(alpha = veil)))
            val pop by animateFloatAsState(
                targetValue = if (selected) 1f else 0.85f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                label = "selectionPop",
            )
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked,
                contentDescription = stringResource(if (selected) R.string.cd_selected else R.string.cd_not_selected),
                tint = if (selected) Accent else OnBlack,
                modifier = Modifier.align(Alignment.Center).size(32.dp).graphicsLayer { scaleX = pop; scaleY = pop },
            )
        }
    }
}
