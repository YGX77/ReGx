package com.regx

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.regx.ui.Navigator
import com.regx.ui.ReGxRoot
import com.regx.ui.UiCache

class MainActivity : ComponentActivity() {
    private val nav = Navigator()
    private val cache = UiCache()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as ReGxApp).container
        container.player.connect()
        handle(intent)
        setContent {
            val cfg by container.customization.config.collectAsState()
            val dark = remember(cfg.appearance) { com.regx.ui.theme.buildColors(cfg.appearance, null).isDark }
            // The player is always dark, so its status bar needs light icons on light themes too.
            val darkBars = dark || nav.playerOpen
            LaunchedEffect(darkBars) {
                val bars = if (darkBars) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            ReGxRoot(container, remember { nav }, remember { cache })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == ACTION_OPEN_PLAYER) nav.playerOpen = true
        // A Spotify playlist/album shared from the Spotify app (or opened as a link) → import it.
        val text = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
        if (text != null && com.regx.source.spotify.SpotifyLinks.parse(text) != null) {
            nav.playerOpen = false
            nav.select(com.regx.ui.Tab.LIBRARY)
            nav.push(com.regx.ui.Screen.SpotifyImport(text))
        }
    }

    companion object {
        const val ACTION_OPEN_PLAYER = "com.regx.action.OPEN_PLAYER"
    }
}
