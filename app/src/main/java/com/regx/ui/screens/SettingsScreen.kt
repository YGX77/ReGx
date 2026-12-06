package com.regx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.regx.BuildConfig
import com.regx.data.Settings
import com.regx.data.AudioQuality
import com.regx.ui.LocalScreenEnv
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.TagRow
import com.regx.ui.components.TopBar
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.regx.ui.components.tappable

@Composable
fun SettingsScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    val repo = env.container.settings
    val s by repo.settings.collectAsState(Settings())
    val sleepAt = env.player.sleepAtMs

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(env.contentPadding)) {
        TopBar("Settings", onBack = { env.nav.back() })
        Text("Settings", style = ReGxType.title, color = c.text, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

        // The way into the Customization Studio.
        StudioBanner { env.nav.push(com.regx.ui.Screen.Studio) }

        Section("Audio quality")
        TagRow(listOf("Best", "Data saver"), if (s.audioQuality == AudioQuality.BEST) 0 else 1, {
            scope.launch { repo.setAudioQuality(if (it == 0) AudioQuality.BEST else AudioQuality.DATA_SAVER) }
        })
        Hint("Best picks the highest bitrate YouTube offers (usually Opus 160 kbps). Data saver picks the smallest stream.")

        Section("Playback")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Autoplay", style = ReGxType.label14, color = c.text)
                Text("When the queue ends, keep playing similar songs (the song's YouTube Music mix).", style = ReGxType.body14, color = c.textMuted)
            }
            Switch(s.autoplay, { scope.launch { repo.setAutoplay(it) } }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent))
        }

        Section("Player")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Open lyrics first", style = ReGxType.label14, color = c.text)
                Text("Show synced lyrics instead of the cover when available.", style = ReGxType.body14, color = c.textMuted)
            }
            Switch(s.lyricsFirst, { scope.launch { repo.setLyricsFirst(it) } }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent))
        }

        Section("Reliability")
        val context = androidx.compose.ui.platform.LocalContext.current
        val power = context.getSystemService(android.os.PowerManager::class.java)
        val unrestricted = power?.isIgnoringBatteryOptimizations(context.packageName) == true
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Background playback", style = ReGxType.label14, color = c.text)
                Text(
                    if (unrestricted) "ReGx is exempt from battery optimisation." else "Some phones (Xiaomi, Huawei, Samsung) stop music in the background. Exempting ReGx from battery optimisation prevents that.",
                    style = ReGxType.body14, color = c.textMuted,
                )
            }
            if (!unrestricted) com.regx.ui.components.TintButton("Open") {
                runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Playback diagnostics", style = ReGxType.label14, color = c.text)
                Text("How long each song took to start, and why.", style = ReGxType.body14, color = c.textMuted)
            }
            com.regx.ui.components.TintButton("View") { env.nav.push(com.regx.ui.Screen.Diagnostics) }
        }

        Section("Sleep timer")
        val options = listOf(null, 15, 30, 45, 60)
        TagRow(listOf("Off", "15 min", "30 min", "45 min", "1 hour"), if (sleepAt == null) 0 else -1, { env.container.player.setSleepTimer(options[it]) })
        if (sleepAt != null) Hint("Pausing at ${java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(sleepAt))}.")

        Section("About")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MonoLabel("ReGx ${BuildConfig.VERSION_NAME}")
            Text("Music from YouTube Music, via NewPipe Extractor (unofficial). Synced lyrics from LRCLIB (lrclib.net). ReGx is not affiliated with either.", style = ReGxType.body14, color = c.textMuted)
        }
    }
}

@Composable
private fun Section(title: String) = MonoLabel(title, Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp), color = ReGx.colors.accent)

@Composable
private fun Hint(text: String) = Text(text, style = ReGxType.body14, color = ReGx.colors.textMuted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))

@Composable
private fun StudioBanner(onOpen: () -> Unit) {
    val c = ReGx.colors
    Row(
        Modifier.padding(16.dp).fillMaxWidth()
            .clip(com.regx.ui.theme.ReGxShapes.lg)
            .background(Brush.linearGradient(listOf(c.accent, lerp(c.accent, Color(0xFFB06DE3), 0.7f))))
            .tappable(onOpen)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Customization Studio", style = ReGxType.heading, color = c.onAccent)
            Text("Themes, colours, glass, layouts, motion and fonts. Make ReGx yours.", style = ReGxType.body14, color = c.onAccent.copy(alpha = 0.85f))
        }
        Icon(Icons.Rounded.Palette, null, tint = c.onAccent, modifier = Modifier.size(36.dp))
    }
}
