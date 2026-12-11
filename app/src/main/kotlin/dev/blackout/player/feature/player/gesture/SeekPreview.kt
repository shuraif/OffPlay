package dev.blackout.player.feature.player.gesture

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.blackout.player.core.common.TimeFormat
import dev.blackout.player.ui.theme.ErrorRed
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.Surface1

/** Green for a forward scrub. The palette (CLAUDE.md §7.1) has no green, so §5.2.4 gets its own named constant. */
private val ForwardGreen = Color(0xFF4CD964)

/**
 * Centre-top pill shown while scrubbing: the target time large, the offset from the start underneath,
 * green for forward and red for backward (CLAUDE.md §5.2.4).
 */
@Composable
fun SeekPreview(
    visible: Boolean,
    targetMs: Long,
    deltaMs: Long,
    modifier: Modifier = Modifier,
) {
    val time = TimeFormat.duration(targetMs)
    val delta = TimeFormat.signedDelta(deltaMs)
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Column(
            Modifier
                .padding(top = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Surface1.copy(alpha = 0.9f))
                .padding(horizontal = 24.dp, vertical = 12.dp)
                .semantics { contentDescription = "$time, $delta" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = time,
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                color = OnBlack,
            )
            Text(
                text = delta,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = if (deltaMs < 0) ErrorRed else ForwardGreen,
            )
        }
    }
}
