package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.Surface1
import com.ei.ownplayer.ui.theme.TabularNumbers

/** Small translucent black label used for duration and resolution overlays. */
@Composable
fun OverlayPill(text: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(4.dp), color = Surface1.copy(alpha = 0.9f)) {
        Text(
            text = text,
            style = TabularNumbers,
            color = OnBlack,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}
