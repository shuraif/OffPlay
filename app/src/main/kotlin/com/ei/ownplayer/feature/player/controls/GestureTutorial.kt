package com.ei.ownplayer.feature.player.controls

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pinch
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.feature.player.gesture.TutorialProgress
import com.ei.ownplayer.feature.player.gesture.TutorialStep
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Divider
import com.ei.ownplayer.ui.theme.OnAccent
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted
import com.ei.ownplayer.ui.theme.Surface1

/**
 * The one-time, step-by-step gesture tutorial: one gesture at a time. The area the step uses is outlined, and a small
 * card says what to do. The outline and the card sit above the gesture layer without taking touches, so the gesture
 * really works while it is shown; doing it moves to the next step (the player reports it), and Next passes the step.
 * Skip tutorial ends it. The card moves out of the way of the outlined area, and the aspect step shows the controls
 * so the button it names is visible. The unlock step, shown only when unlocking is a long press, is read-only because
 * it cannot be tried without locking the screen.
 */
@Composable
fun BoxScope.GestureTutorial(
    progress: TutorialProgress,
    seekStepSec: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val step = progress.current ?: return
    BoxWithConstraints(Modifier.matchParentSize().safeDrawingPadding()) {
        val wide = maxWidth > maxHeight
        Highlight(step)
        // Each step's card fades in as the old one fades out, on its own side, so moving on reads as the tutorial
        // progressing rather than the same card changing its words. Skipped when system animations are off.
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(160))) },
            modifier = Modifier.align(Alignment.Center).matchParentSize(),
            label = "tutorialCard",
        ) { shownStep ->
            TutorialCard(
                progress = progress,
                step = shownStep,
                seekStepSec = seekStepSec,
                onNext = onNext,
                onSkip = onSkip,
                modifier = Modifier
                    .align(cardAlignment(shownStep, wide))
                    .padding(16.dp)
                    .width(minOf(340.dp, maxWidth - 32.dp))
                    .heightIn(max = maxHeight - 32.dp),
            )
        }
    }
}

/** The card sits on the side opposite the outlined area; in portrait it stays at the bottom, and mid-screen for aspect. */
private fun cardAlignment(step: TutorialStep, wide: Boolean): Alignment = when {
    step == TutorialStep.ASPECT_LONG_PRESS || step == TutorialStep.UNLOCK_LONG_PRESS -> Alignment.Center
    !wide -> Alignment.BottomCenter
    step == TutorialStep.BRIGHTNESS -> Alignment.CenterEnd
    step == TutorialStep.VOLUME -> Alignment.CenterStart
    step == TutorialStep.DOUBLE_TAP_CENTER -> Alignment.TopCenter
    else -> Alignment.BottomCenter
}

/** The outlined area for the step. It has no touch handling, so the gesture beneath it still works. */
@Composable
private fun BoxScope.Highlight(step: TutorialStep) {
    val zone = when (step) {
        TutorialStep.BRIGHTNESS -> Zone(Alignment.CenterStart, 0.5f)
        TutorialStep.VOLUME -> Zone(Alignment.CenterEnd, 0.5f)
        TutorialStep.DOUBLE_TAP_SIDE -> null // both sides, drawn below
        TutorialStep.DOUBLE_TAP_CENTER -> Zone(Alignment.Center, 0.30f)
        TutorialStep.SCRUB, TutorialStep.TAP, TutorialStep.PINCH -> Zone(Alignment.Center, 1f)
        TutorialStep.ASPECT_LONG_PRESS, TutorialStep.UNLOCK_LONG_PRESS -> return
    }
    if (zone != null) {
        ZoneBox(zone.alignment, zone.fraction)
    } else {
        ZoneBox(Alignment.CenterStart, 0.35f)
        ZoneBox(Alignment.CenterEnd, 0.35f)
    }
}

private data class Zone(val alignment: Alignment, val fraction: Float)

@Composable
private fun BoxScope.ZoneBox(alignment: Alignment, fraction: Float) {
    Box(
        Modifier
            .align(alignment)
            .fillMaxHeight()
            .fillMaxWidth(fraction)
            .padding(6.dp)
            .background(Accent.copy(alpha = ZONE_TINT), RoundedCornerShape(16.dp))
            .border(BorderStroke(2.dp, Accent.copy(alpha = ZONE_BORDER)), RoundedCornerShape(16.dp)),
    )
}

@Composable
private fun TutorialCard(
    progress: TutorialProgress,
    step: TutorialStep,
    seekStepSec: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier,
) {
    val last = progress.number == progress.steps.size
    val readOnly = step == TutorialStep.UNLOCK_LONG_PRESS
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Surface1,
        contentColor = OnBlack,
        border = BorderStroke(1.dp, Divider),
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                stringResource(R.string.tutorial_counter, progress.number, progress.steps.size),
                style = MaterialTheme.typography.labelMedium,
                color = OnBlackMuted,
            )
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(stepIcon(step), contentDescription = null, tint = Accent, modifier = Modifier.size(28.dp))
                Text(
                    stepText(step, seekStepSec),
                    style = MaterialTheme.typography.bodyMedium,
                    color = OnBlack,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            Text(
                stringResource(if (readOnly) R.string.tutorial_read_only else R.string.tutorial_try_it),
                style = MaterialTheme.typography.bodySmall,
                color = OnBlackMuted,
                modifier = Modifier.padding(top = 6.dp),
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onSkip) { Text(stringResource(R.string.tutorial_skip_all), color = OnBlackMuted) }
                Button(
                    onClick = onNext,
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
                ) { Text(stringResource(if (last) R.string.tutorial_done else R.string.tutorial_next)) }
            }
        }
    }
}

private fun stepIcon(step: TutorialStep): ImageVector = when (step) {
    TutorialStep.BRIGHTNESS -> Icons.Filled.BrightnessMedium
    TutorialStep.VOLUME -> Icons.Filled.VolumeUp
    TutorialStep.SCRUB -> Icons.Filled.SwapHoriz
    TutorialStep.DOUBLE_TAP_SIDE, TutorialStep.DOUBLE_TAP_CENTER, TutorialStep.TAP -> Icons.Filled.TouchApp
    TutorialStep.PINCH -> Icons.Filled.Pinch
    TutorialStep.ASPECT_LONG_PRESS -> Icons.Filled.AspectRatio
    TutorialStep.UNLOCK_LONG_PRESS -> Icons.Filled.LockOpen
}

@Composable
private fun stepText(step: TutorialStep, seekStepSec: Int): String = when (step) {
    TutorialStep.BRIGHTNESS -> stringResource(R.string.tutorial_step_brightness)
    TutorialStep.VOLUME -> stringResource(R.string.tutorial_step_volume)
    TutorialStep.SCRUB -> stringResource(R.string.tutorial_step_scrub)
    TutorialStep.DOUBLE_TAP_SIDE -> stringResource(R.string.tutorial_step_double_tap_side, seekStepSec)
    TutorialStep.DOUBLE_TAP_CENTER -> stringResource(R.string.tutorial_step_double_tap_center)
    TutorialStep.TAP -> stringResource(R.string.tutorial_step_tap)
    TutorialStep.PINCH -> stringResource(R.string.tutorial_step_pinch)
    TutorialStep.ASPECT_LONG_PRESS -> stringResource(R.string.tutorial_step_aspect)
    TutorialStep.UNLOCK_LONG_PRESS -> stringResource(R.string.tutorial_step_unlock)
}

private const val ZONE_TINT = 0.12f
private const val ZONE_BORDER = 0.7f
