package dev.blackout.player.feature.licences

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.blackout.player.R
import dev.blackout.player.ui.components.BlackScaffold
import dev.blackout.player.ui.components.BlackTopBar
import dev.blackout.player.ui.components.SettingsGroup
import dev.blackout.player.ui.components.SettingsRowDivider
import dev.blackout.player.ui.theme.Accent
import dev.blackout.player.ui.theme.OnBlack
import dev.blackout.player.ui.theme.OnBlackMuted

/** Open source licences: why OwnPlay is GPL-3.0, where its source is, and each library it ships with its licence. */
@Composable
fun LicencesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    BlackScaffold(topBar = { BlackTopBar(stringResource(R.string.licences_title), onBack = onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Text(
                text = stringResource(R.string.licences_intro, LicenceKind.GPL_3.displayName),
                style = MaterialTheme.typography.bodyMedium,
                color = OnBlackMuted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            SettingsGroup(stringResource(R.string.licences_group_ownplay)) {
                LinkRow(
                    title = stringResource(R.string.licences_source_code),
                    detail = SOURCE_URL,
                    onClick = { context.openLink(SOURCE_URL) },
                )
                SettingsRowDivider()
                LinkRow(
                    title = stringResource(R.string.licences_gpl_text),
                    detail = LicenceKind.GPL_3.url,
                    onClick = { context.openLink(LicenceKind.GPL_3.url) },
                )
            }
            SettingsGroup(stringResource(R.string.licences_group_libraries)) {
                OpenSourceLibraries.forEachIndexed { index, library ->
                    if (index > 0) SettingsRowDivider()
                    LibraryRow(library, onClick = { context.openLink(library.url) })
                }
            }
            Text(
                text = stringResource(R.string.licences_footnote),
                style = MaterialTheme.typography.bodySmall,
                color = OnBlackMuted,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

@Composable
private fun LibraryRow(library: OpenSourceLibrary, onClick: () -> Unit) {
    val licence = if (library.forcesGpl) {
        stringResource(R.string.licences_requires_gpl, library.licence.displayName)
    } else {
        library.licence.displayName
    }
    LinkRow(
        title = library.name,
        detail = library.purpose,
        extra = licence,
        extraColor = if (library.forcesGpl) Accent else OnBlackMuted,
        onClick = onClick,
    )
}

@Composable
private fun LinkRow(title: String, detail: String, onClick: () -> Unit, extra: String? = null, extraColor: androidx.compose.ui.graphics.Color = OnBlackMuted) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = OnBlack)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = OnBlackMuted)
            if (extra != null) Text(extra, style = MaterialTheme.typography.labelMedium, color = extraColor)
        }
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = OnBlackMuted)
    }
}

/**
 * Opens [url] in the phone's browser. No `INTERNET` permission is needed to hand a link to another app. If no app can
 * open it, a short message says so instead of the app crashing.
 */
private fun Context.openLink(url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, getString(R.string.licences_no_browser), Toast.LENGTH_SHORT).show()
    }
}
