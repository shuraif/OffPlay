package com.ei.ownplayer.feature.player.gesture

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1
import com.ei.ownplayer.ui.theme.TabularNumbers
import com.ei.ownplayer.ui.theme.Warn

enum class LevelKind { BRIGHTNESS, VOLUME }

/** Vertical pill with an icon, a fill bar and `NN%`. The player puts it on the side opposite the swipe, so the finger never covers it (§5.2.2). */
@Composable
fun LevelIndicator(
    visible: Boolean,
    kind: LevelKind,
    percent: Int,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(if (kind == LevelKind.BRIGHTNESS) R.string.indicator_brightness else R.string.indicator_volume)
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Column(
            Modifier
                .padding(horizontal = 32.dp)
                .width(56.dp)
                .height(200.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(Surface1.copy(alpha = 0.9f))
                .padding(vertical = 12.dp)
                .semantics { contentDescription = "$label $percent%" },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(kind.icon(percent), contentDescription = null, tint = OnBlack, modifier = Modifier.size(24.dp))
            Box(
                Modifier
                    .weight(1f)
                    .width(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Divider),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Volume above 100% fills the bar in amber (§5.2.3): the bar shows the share of the full 0–200% range.
                val boosted = kind == LevelKind.VOLUME && percent > 100
                val fill = if (kind == LevelKind.VOLUME && percent > 100) percent / 200f else percent.coerceIn(0, 100) / 100f
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fill)
                        .background(if (boosted) Warn else Accent),
                )
            }
            Text("$percent%", style = TabularNumbers, color = if (kind == LevelKind.VOLUME && percent > 100) Warn else OnBlack)
        }
    }
}

private fun LevelKind.icon(percent: Int): ImageVector = when (this) {
    LevelKind.BRIGHTNESS -> when {
        percent < 34 -> Icons.Filled.BrightnessLow
        percent < 67 -> Icons.Filled.BrightnessMedium
        else -> Icons.Filled.BrightnessHigh
    }
    LevelKind.VOLUME -> when {
        percent == 0 -> Icons.AutoMirrored.Filled.VolumeMute
        percent < 50 -> Icons.AutoMirrored.Filled.VolumeDown
        else -> Icons.AutoMirrored.Filled.VolumeUp
    }
}
