package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider

/** 3 dp bar flush to the thumbnail bottom: accent on a `#1F1F1F` track (§5.1.4). */
@Composable
fun ResumeProgressBar(fraction: Float, modifier: Modifier = Modifier) {
    // Starts empty and eases to the value, so a row that scrolls in draws its bar rather than showing it fully formed;
    // later changes (the user watched more) glide too. Skipped when system animations are off.
    var shown by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(fraction) { shown = fraction.coerceIn(0f, 1f) }
    val animated by animateFloatAsState(shown, tween(450, easing = FastOutSlowInEasing), label = "resumeFill")
    Box(modifier.fillMaxWidth().height(3.dp).background(Divider)) {
        Box(Modifier.fillMaxWidth(animated).fillMaxHeight().background(Accent))
    }
}
