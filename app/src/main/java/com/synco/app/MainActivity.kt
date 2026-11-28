package com.synco.app

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.synco.app.net.ConnState
import com.synco.app.net.RemoteClient
import com.synco.app.net.Target
import com.synco.app.ui.ConnectScreen
import com.synco.app.ui.ControlScreen
import com.synco.app.ui.SyncoTheme
import com.synco.app.ui.SettingsScreen

enum class Screen { Connect, Control, Settings }

class MainActivity : ComponentActivity() {
    private var currentScreen: Screen = Screen.Connect

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        val settings = SyncoApplication.settings
        if (savedInstanceState == null && settings.autoReconnect.value && !RemoteClient.isConnected) {
            Target.parse(settings.lastTarget)?.let { RemoteClient.connect(it) }
        }

        setContent {
            SyncoTheme {
                App(onScreenChanged = { currentScreen = it })
            }
        }
    }

    @Composable
    private fun App(onScreenChanged: (Screen) -> Unit) {
        val settings = SyncoApplication.settings
        val state by RemoteClient.state.collectAsState()
        var screen by rememberSaveable {
            mutableStateOf(if (RemoteClient.isConnected) Screen.Control else Screen.Connect)
        }
        var settingsReturn by rememberSaveable { mutableStateOf(Screen.Connect) }

        // Jump to the remote as soon as a (new) connection is established.
        val connectedId = (state as? ConnState.Connected)?.target?.id
        LaunchedEffect(connectedId) {
            if (connectedId != null && screen == Screen.Connect) screen = Screen.Control
        }
        LaunchedEffect(screen) { onScreenChanged(screen) }

        // Window behaviour driven by settings
        val keepOn = settings.keepScreenOn.value
        LaunchedEffect(keepOn, screen) {
            if (keepOn && screen == Screen.Control) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        val portrait = settings.lockPortrait.value
        LaunchedEffect(portrait) {
            requestedOrientation = if (portrait) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }

        fun openSettings() {
            settingsReturn = screen
            screen = Screen.Settings
        }

        when (screen) {
            Screen.Connect -> {
                BackHandler(enabled = RemoteClient.isConnected) { screen = Screen.Control }
                ConnectScreen(
                    canGoBack = state is ConnState.Connected,
                    onBack = { screen = Screen.Control },
                    onOpenSettings = ::openSettings,
                )
            }
            Screen.Control -> {
                BackHandler { screen = Screen.Connect }
                ControlScreen(
                    onOpenComputers = { screen = Screen.Connect },
                    onOpenSettings = ::openSettings,
                )
            }
            Screen.Settings -> {
                BackHandler { screen = settingsReturn }
                SettingsScreen(onBack = { screen = settingsReturn })
            }
        }
    }

    /** Optional: phone volume buttons control the computer's volume. */
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val settings = SyncoApplication.settings
        if (settings.volumeButtons.value && RemoteClient.isConnected && currentScreen == Screen.Control) {
            val k = when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> "volup"
                KeyEvent.KEYCODE_VOLUME_DOWN -> "voldown"
                else -> null
            }
            if (k != null) {
                if (event.action == KeyEvent.ACTION_DOWN) RemoteClient.media(k)
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
