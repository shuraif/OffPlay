package dev.blackout.player

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.blackout.player.data.settings.SettingsRepository
import dev.blackout.player.domain.model.ExternalIntentParser
import dev.blackout.player.feature.permission.PermissionGate
import dev.blackout.player.navigation.AppNavHost
import dev.blackout.player.navigation.ExternalPlayRequest
import dev.blackout.player.ui.theme.BlackoutTheme
import dev.blackout.player.ui.theme.FirstFrame
import dev.blackout.player.ui.theme.LocalAccentChoice
import dev.blackout.player.ui.theme.paletteFor
import dev.blackout.player.ui.theme.wallpaperIsDark
import dev.blackout.player.ui.theme.wallpaperPalette
import dev.blackout.player.ui.theme.withAccent
import javax.inject.Inject
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var settings: SettingsRepository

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
        // The first frame uses the palette this device showed last, so a light theme does not start on black.
        FirstFrame.readBackground(this)?.let { window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(it)) }
        super.onCreate(savedInstanceState)
        // A recreated activity must not replay the intent that started it.
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            AppTheme {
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

    /**
     * The app's colour theme, from the saved choice. Nothing is drawn until the choice has loaded, so a saved light
     * theme never flashes the default black first. Whether the phone is in dark mode decides the choices that follow it.
     */
    @androidx.compose.runtime.Composable
    private fun AppTheme(content: @androidx.compose.runtime.Composable () -> Unit) {
        val choices = remember { settings.settings.map { it.themeChoice to it.accentChoice }.distinctUntilChanged() }
        val choice by choices.collectAsStateWithLifecycle(initialValue = null)
        val (saved, accent) = choice ?: return
        val systemDark = isSystemInDarkTheme()
        val wallpaperDark = wallpaperIsDark(saved, systemDark)
        val wallpaper = if (wallpaperDark != null) wallpaperPalette(wallpaperDark) else null
        CompositionLocalProvider(LocalAccentChoice provides accent) {
            BlackoutTheme(paletteFor(saved, systemDark, wallpaper).withAccent(accent), content)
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
