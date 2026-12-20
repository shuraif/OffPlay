package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.SizeFormat
import com.ei.ownplayer.core.common.TimeFormat
import com.ei.ownplayer.domain.model.VideoItem
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VideoGridCell(
    video: VideoItem,
    isNew: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    /** `null` outside selection mode; otherwise whether this item is selected. */
    selected: Boolean? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = stringResource(R.string.action_select))
            .padding(8.dp),
    ) {
        VideoThumbnailFrame(
            video = video,
            isNew = isNew,
            selected = selected,
            modifier = Modifier.sharedInViewSwitch("video-thumb-${video.id}").fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)),
        )
        Text(
            text = video.name,
            style = MaterialTheme.typography.bodyMedium,
            color = OnBlack,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp).sharedInViewSwitch("video-name-${video.id}"),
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
