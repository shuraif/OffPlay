package com.ei.ownplayer.feature.player.controls

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.feature.player.DoubleTapState
import com.ei.ownplayer.feature.player.gesture.TapZone
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1
import java.util.Locale

/** A soft circle and `±Ns` over the tapped side (§5.2.5). */
@Composable
fun DoubleTapFeedback(state: DoubleTapState?, modifier: Modifier = Modifier) {
    val zone = state?.zone
    Box(modifier) {
        AnimatedVisibility(
            visible = state != null && zone != TapZone.CENTER,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(if (zone == TapZone.RIGHT) Alignment.CenterEnd else Alignment.CenterStart),
        ) {
            val forward = (state?.seconds ?: 0) > 0
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.35f)
                    .clip(if (forward) RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50) else RoundedCornerShape(topEndPercent = 50, bottomEndPercent = 50))
                    .background(Color.White.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (forward) Icons.Filled.FastForward else Icons.Filled.FastRewind, contentDescription = null, tint = OnBlack)
                    val secs = state?.seconds ?: 0
                    Text(
                        text = if (secs > 0) "+${secs}s" else "−${-secs}s",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = OnBlack,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
    }
}

/** Translucent pill used for `2.3x` while pinching and the 1 s aspect label. */
@Composable
fun InfoPill(text: String, visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Surface(shape = RoundedCornerShape(12.dp), color = Surface1.copy(alpha = 0.9f)) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = OnBlack,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

fun formatZoom(scale: Float): String = String.format(Locale.ROOT, "%.1fx", scale)

/** "Reset zoom 1.0x" chip shown while zoomed (§5.2.6). */
@Composable
fun ResetZoomChip(visible: Boolean, onReset: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        TextButton(
            onClick = onReset,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Surface1.copy(alpha = 0.9f)),
        ) {
            Text(stringResource(R.string.player_reset_zoom, formatZoom(1f)), color = OnBlack)
        }
    }
}

/** Floating Unlock button: centred-bottom, `#0D0D0D`, 1 dp `#1F1F1F` border, lock-open icon (§5.2.7). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UnlockButton(visible: Boolean, longPress: Boolean, onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    // It pops up with a small spring rather than just fading, so the one way out of the lock reads as a button.
    // Skipped when system animations are off.
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.6f, stiffness = 500f), initialScale = 0.7f),
        exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.9f),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = Surface1,
            border = BorderStroke(1.dp, Divider),
            modifier = Modifier
                .padding(bottom = 32.dp)
                .clip(CircleShape)
                .combinedClickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.player_unlock),
                    onClick = { if (!longPress) onUnlock() },
                    onLongClick = { if (longPress) onUnlock() },
                ),
        ) {
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 12.dp).heightIn(min = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.LockOpen, contentDescription = null, tint = OnBlack)
                Text(stringResource(R.string.player_unlock), color = OnBlack, modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}
