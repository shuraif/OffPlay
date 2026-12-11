package dev.blackout.player.feature.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.core.common.SizeFormat
import dev.blackout.player.core.common.TimeFormat
import dev.blackout.player.domain.model.VideoItem
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.OnBlackMuted

@Composable
fun VideoGridCell(
    video: VideoItem,
    isNew: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth().clickable(onClick = onClick).padding(8.dp)) {
        VideoThumbnailFrame(
            video = video,
            isNew = isNew,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)),
        )
        Text(
            text = video.name,
            style = MaterialTheme.typography.bodyMedium,
            color = OnBlack,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = stringResource(
                R.string.meta_separator,
                SizeFormat.bytes(video.sizeBytes),
                TimeFormat.date(video.dateAddedSec),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = OnBlackMuted,
        )
    }
}
