package com.ei.ownplayer.feature.library.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.ScreenshotMonitor
import androidx.compose.material.icons.filled.Whatsapp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ei.ownplayer.R
import com.ei.ownplayer.core.common.SizeFormat
import com.ei.ownplayer.domain.model.FolderKind
import com.ei.ownplayer.domain.model.FolderKindPolicy
import com.ei.ownplayer.domain.model.VideoFolder
import com.ei.ownplayer.navigation.folderNameKey
import com.ei.ownplayer.navigation.sharedAcrossScreens
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.Black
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
        val kind = remember(folder.path, folder.name) { FolderKindPolicy.of(folder.path, folder.name) }
        FolderIcon(kind = kind, description = stringResource(kind.description()), modifier = Modifier.sharedInViewSwitch("folder-icon-${folder.id}"))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                color = OnBlack,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.sharedInViewSwitch("folder-name-${folder.id}").sharedAcrossScreens(folderNameKey(folder.id)),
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

/** Every folder icon is this big, so the rows stay aligned; 40 dp leaves the glyph inside the folder room to breathe. */
private val FOLDER_ICON_SIZE = 48.dp

/**
 * Every kind of folder is drawn as the accent-coloured folder shape with its glyph cut into the body, in the page
 * colour. The plain "other" folder has no glyph and stays a bare folder.
 */
@Composable
internal fun FolderIcon(kind: FolderKind, description: String, modifier: Modifier = Modifier, size: Dp = FOLDER_ICON_SIZE) {
    val glyph = kind.glyph()
    Box(modifier.size(size).semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Icon(imageVector = Icons.Filled.Folder, contentDescription = null, tint = Accent, modifier = Modifier.size(size))
        if (glyph != null) {
            // The glyph keeps its proportion to the folder, whatever size the folder is drawn at.
            Icon(
                imageVector = glyph,
                contentDescription = null,
                tint = Black,
                modifier = Modifier.size(size * (26f / 48f)).offset(y = size * (3f / 48f)),
            )
        }
    }
}

/** The glyph cut into a folder of this kind, or `null` for the plain folder. Drawn by OwnPlay or taken from Material's set; no app logos are bundled. */
private fun FolderKind.glyph(): ImageVector? = when (this) {
    FolderKind.CAMERA -> Icons.Filled.PhotoCamera
    FolderKind.SCREEN_RECORDING -> Icons.Filled.ScreenshotMonitor
    FolderKind.DOWNLOADS -> Icons.Filled.Download
    FolderKind.WHATSAPP -> Icons.Filled.Whatsapp
    FolderKind.TELEGRAM -> Icons.AutoMirrored.Filled.Send
    FolderKind.MESSAGING -> Icons.AutoMirrored.Filled.Chat
    FolderKind.MOVIES -> Icons.Filled.Movie
    FolderKind.OTHER -> null
}

/** What TalkBack says for the icon, so the picture is never the only way to tell the kind. */
internal fun FolderKind.description(): Int = when (this) {
    FolderKind.CAMERA -> R.string.cd_folder_camera
    FolderKind.SCREEN_RECORDING -> R.string.cd_folder_screen_recordings
    FolderKind.DOWNLOADS -> R.string.cd_folder_downloads
    FolderKind.WHATSAPP -> R.string.cd_folder_whatsapp
    FolderKind.TELEGRAM -> R.string.cd_folder_telegram
    FolderKind.MESSAGING -> R.string.cd_folder_messaging
    FolderKind.MOVIES -> R.string.cd_folder_movies
    FolderKind.OTHER -> R.string.cd_folder
}
