package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.SizeFormat
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.OnBlack
import com.ei.ownplayer.ui.theme.OnBlackMuted

@Composable
fun FolderRow(
    folder: VideoFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Folder,
            contentDescription = stringResource(R.string.cd_folder),
            tint = Accent,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                color = OnBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (folder.path.isNotBlank()) {
                Text(
                    text = folder.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = OnBlackMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = stringResource(
                    R.string.meta_separator,
                    pluralStringResource(R.plurals.video_count, folder.videoCount, folder.videoCount),
                    SizeFormat.bytes(folder.totalSizeBytes),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = OnBlackMuted,
            )
        }
        if (folder.hasNew) {
            Spacer(Modifier.width(8.dp))
            NewBadge()
        }
    }
}
