package dev.blackout.player.ui.components

import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import dev.blackout.player.ui.theme.Divider
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.Surface1

/**
 * A compact panel pinned to the right edge, for the player. Unlike [BlackBottomSheet] it leaves most of the picture
 * visible (so subtitle changes can be seen while adjusting them) in both landscape and portrait. Tapping outside, or
 * Back, dismisses it. The scrim is black-based (§7.2).
 */
@Composable
fun BlackSidePanel(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.apply {
                // Full-window dialog; the scrim is drawn below so it is exactly the same in every orientation.
                clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
        }
        val scrimTap = remember { MutableInteractionSource() }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = SCRIM_ALPHA))
                .clickable(interactionSource = scrimTap, indication = null, onClick = onDismiss)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(PANEL_MARGIN),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val landscape = maxWidth > maxHeight
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Surface1,
                contentColor = OnBlack,
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, Divider),
                modifier = Modifier
                    .width(minOf(PANEL_WIDTH, maxWidth))
                    // Full height beside a landscape picture; at most 70% of a portrait screen.
                    .heightIn(max = if (landscape) maxHeight else maxHeight * PORTRAIT_MAX_HEIGHT)
                    // Taps on the panel itself must not fall through to the scrim and dismiss it.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .semantics { paneTitle = title },
            ) {
                Column(content = content)
            }
        }
    }
}

private val PANEL_WIDTH = 300.dp
private val PANEL_MARGIN = 8.dp
private const val SCRIM_ALPHA = 0.3f
private const val PORTRAIT_MAX_HEIGHT = 0.7f
