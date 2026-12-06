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
import com.regx.data.ThemeMode
import com.regx.source.archive.ArchiveParser
import com.regx.ui.LocalScreenEnv
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.TagRow
import com.regx.ui.components.TopBar
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch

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

        Section("Appearance")
        TagRow(listOf("Dark", "Light", "System"), ThemeMode.entries.indexOf(s.theme), { scope.launch { repo.setTheme(ThemeMode.entries[it]) } })

        Section("Archive audio quality")
        TagRow(listOf("MP3 (smaller)", "Lossless (FLAC)"), if (s.quality == ArchiveParser.Quality.MP3) 0 else 1, {
            scope.launch { repo.setQuality(if (it == 0) ArchiveParser.Quality.MP3 else ArchiveParser.Quality.LOSSLESS) }
        })
        Hint("Lossless uses far more data. Items without FLAC fall back to MP3.")

        Section("Sources")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("YouTube Music", style = ReGxType.label14, color = c.text)
                Text("Search and play YouTube Music through NewPipe Extractor. Unofficial; may break when YouTube changes.", style = ReGxType.body14, color = c.textMuted)
            }
            Switch(s.youtube, { scope.launch { repo.setYouTube(it) } }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent))
        }

        Section("Player")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Open lyrics first", style = ReGxType.label14, color = c.text)
                Text("Show synced lyrics instead of the cover when available.", style = ReGxType.body14, color = c.textMuted)
            }
            Switch(s.lyricsFirst, { scope.launch { repo.setLyricsFirst(it) } }, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent))
        }

        Section("Sleep timer")
        val options = listOf(null, 15, 30, 45, 60)
        TagRow(listOf("Off", "15 min", "30 min", "45 min", "1 hour"), if (sleepAt == null) 0 else -1, { env.container.player.setSleepTimer(options[it]) })
        if (sleepAt != null) Hint("Pausing at ${java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(sleepAt))}.")

        Section("About")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MonoLabel("ReGx ${BuildConfig.VERSION_NAME}")
            Text("Music from the files on this phone, the Internet Archive (archive.org) and YouTube Music (via NewPipe Extractor). Synced lyrics from LRCLIB (lrclib.net). ReGx is not affiliated with any of them.", style = ReGxType.body14, color = c.textMuted)
        }
    }
}

@Composable
private fun Section(title: String) = MonoLabel(title, Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 10.dp), color = ReGx.colors.accent)

@Composable
private fun Hint(text: String) = Text(text, style = ReGxType.body14, color = ReGx.colors.textMuted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
