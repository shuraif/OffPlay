package dev.blackout.player

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.AndroidEntryPoint
import dev.blackout.player.domain.model.ExternalIntentParser
import dev.blackout.player.feature.permission.PermissionGate
import dev.blackout.player.navigation.AppNavHost
import dev.blackout.player.navigation.ExternalPlayRequest
import dev.blackout.player.ui.theme.BlackoutTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private var externalRequest by mutableStateOf<ExternalPlayRequest?>(null)

    /**
     * True once this task was opened by another app's `ACTION_VIEW`. It must stay stable for the life of the
     * task: the gate decision keys off it, so clearing [externalRequest] after navigation cannot rebuild the tree.
     */
    private var startedExternally by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // A recreated activity must not replay the intent that started it.
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            BlackoutTheme {
                // Files the caller granted play without READ_MEDIA_VIDEO, so an external launch bypasses the gate.
                // The player reports FileUnreadable with a "Grant access" action if the file really is unreadable.
                if (startedExternally) {
                    Host()
                } else {
                    PermissionGate { Host() }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun Host() {
        AppNavHost(
            externalRequest = externalRequest,
            onExternalHandled = { externalRequest = null },
            onExitExternal = { finish() },
        )
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val launch = ExternalIntentParser.parse(
            action = intent.action,
            data = intent.data?.toString(),
            extraTitle = intent.getStringExtra(Intent.EXTRA_TITLE),
            positionExtraMs = if (intent.hasExtra("position")) intent.getIntExtra("position", 0).toLong() else null,
        ) ?: return
        startedExternally = true
        externalRequest = ExternalPlayRequest(launch, token = System.nanoTime())
    }
}
