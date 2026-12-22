package com.ei.ownplayer.feature.permission

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.ei.ownplayer.R
import com.ei.ownplayer.core.permissions.MediaPermission
import com.ei.ownplayer.ui.components.BlackScaffold
import com.ei.ownplayer.ui.theme.Accent
import com.ei.ownplayer.ui.theme.OnAccent
import com.ei.ownplayer.ui.theme.OnBlack

/**
 * Wraps [content]: shows the black rationale screen until the device's media permission is fully granted (see [MediaPermission]).
 * Re-checks on resume so returning from app settings unlocks the library without a restart.
 */
@Composable
fun PermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by rememberSaveable { mutableStateOf(MediaPermission.isGranted(context)) }
    var hasRequested by rememberSaveable { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = MediaPermission.isGranted(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { result ->
        hasRequested = true
        granted = result
    }

    if (granted) {
        content()
        return
    }

    val permanentlyDenied = MediaPermission.isPermanentlyDenied(context, hasRequested)
    PermissionRationale(
        permanentlyDenied = permanentlyDenied,
        onGrant = { launcher.launch(MediaPermission.permission()) },
        onOpenSettings = {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        },
    )
}

@Composable
fun PermissionRationale(
    permanentlyDenied: Boolean,
    onGrant: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    BlackScaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(32.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Filled.VideoLibrary,
                contentDescription = stringResource(R.string.cd_video_library),
                tint = Accent,
                modifier = Modifier.size(64.dp),
            )
            Text(
                text = stringResource(if (permanentlyDenied) R.string.permission_denied_settings else R.string.permission_rationale),
                style = MaterialTheme.typography.bodyLarge,
                color = OnBlack,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = if (permanentlyDenied) onOpenSettings else onGrant,
                colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = OnAccent),
            ) {
                Text(stringResource(if (permanentlyDenied) R.string.permission_open_settings else R.string.permission_grant))
            }
        }
    }
}
