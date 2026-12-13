package dev.blackout.player.feature.player.surface

import android.text.Layout
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import androidx.media3.common.text.Cue
import androidx.media3.common.text.CueGroup
import dev.blackout.player.data.settings.SubtitleColor
import dev.blackout.player.data.settings.SubtitleEdge
import dev.blackout.player.feature.player.SubtitleStyle
import dev.blackout.player.ui.theme.OnBlack

/** Yellow subtitles. The §7.1 palette has no yellow; §5.3.2 asks for it, so it is one named constant. */
private val SubtitleYellow = Color(0xFFFFE14D)

/**
 * Draws the player's current cues in Compose (CLAUDE.md §5.3.2). The spec suggests Media3's `SubtitleView`, but that lives
 * in the forbidden `media3-ui` module, so cues are rendered here instead. It sits *outside* the zoom `graphicsLayer`, so
 * subtitles never scale with pinch-zoom, and is lifted by [bottomLift] while the controls are visible.
 *
 * Text cues: plain text with the user's size, colour, edge and background. Media3 already reduced ASS styling it does
 * not support, so nothing here can fail on exotic tags. Bitmap cues (PGS, VobSub, DVB) are drawn at their position.
 */
@Composable
fun SubtitleLayer(
    player: Player,
    style: SubtitleStyle,
    bottomLift: Dp,
    modifier: Modifier = Modifier,
) {
    var cues by remember(player) { mutableStateOf(player.currentCues.cues) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onCues(cueGroup: CueGroup) {
                cues = cueGroup.cues
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    if (cues.isEmpty()) return

    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightDp = maxHeight
        val widthDp = maxWidth
        val (bitmaps, texts) = cues.partition { it.bitmap != null }
        bitmaps.forEach { cue -> BitmapCue(cue, widthDp, heightDp) }
        if (texts.isNotEmpty()) {
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp + bottomLift),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Base size scales with the shorter side, like Media3's default fractional text size (5.33%).
                val base = (minOf(widthDp, heightDp).value * BASE_FRACTION * style.scale).sp
                texts.forEach { cue -> TextCue(cue, style, base) }
            }
        }
    }
}

@Composable
private fun TextCue(cue: Cue, style: SubtitleStyle, size: androidx.compose.ui.unit.TextUnit) {
    val text = cue.text?.toString()?.trim().orEmpty()
    if (text.isEmpty()) return
    val color = if (style.color == SubtitleColor.YELLOW) SubtitleYellow else OnBlack
    val align = when (cue.textAlignment) {
        Layout.Alignment.ALIGN_NORMAL -> TextAlign.Start
        Layout.Alignment.ALIGN_OPPOSITE -> TextAlign.End
        else -> TextAlign.Center
    }
    val base = TextStyle(fontSize = size, fontWeight = FontWeight.Medium, textAlign = align, lineHeight = size * 1.2f)
    val bg = Color.Black.copy(alpha = style.background)
    Box(Modifier.clip(RoundedCornerShape(4.dp)).background(bg).padding(horizontal = 6.dp, vertical = 2.dp)) {
        when (style.edge) {
            SubtitleEdge.OUTLINE -> {
                // Outline = a black stroke under the filled text.
                Text(text, style = base.copy(color = Color.Black, drawStyle = Stroke(width = with(LocalDensity.current) { 3.dp.toPx() })))
                Text(text, style = base.copy(color = color))
            }
            SubtitleEdge.DROP_SHADOW ->
                Text(text, style = base.copy(color = color, shadow = Shadow(Color.Black, Offset(3f, 3f), blurRadius = 6f)))
            SubtitleEdge.NONE -> Text(text, style = base.copy(color = color))
        }
    }
}

/** Positions a bitmap cue by its fractional `position`/`line` within the view, as Media3 defines them. */
@Composable
private fun BitmapCue(cue: Cue, width: Dp, height: Dp) {
    val bitmap = cue.bitmap ?: return
    val w = if (cue.size != Cue.DIMEN_UNSET) width * cue.size else width * 0.5f
    val x = if (cue.position != Cue.DIMEN_UNSET) width * cue.position else (width - w) / 2
    val anchoredX = when (cue.positionAnchor) {
        Cue.ANCHOR_TYPE_MIDDLE -> x - w / 2
        Cue.ANCHOR_TYPE_END -> x - w
        else -> x
    }
    val aspect = bitmap.height.toFloat() / bitmap.width.coerceAtLeast(1)
    val h = if (cue.bitmapHeight != Cue.DIMEN_UNSET) height * cue.bitmapHeight else w * aspect
    val y = if (cue.line != Cue.DIMEN_UNSET && cue.lineType == Cue.LINE_TYPE_FRACTION) height * cue.line else height - h - 24.dp
    val anchoredY = when (cue.lineAnchor) {
        Cue.ANCHOR_TYPE_MIDDLE -> y - h / 2
        Cue.ANCHOR_TYPE_END -> y - h
        else -> y
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.offset(anchoredX, anchoredY).width(w),
    )
}

private const val BASE_FRACTION = 0.0533f
