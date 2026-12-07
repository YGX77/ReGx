package com.regx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regx.playback.PlaybackTimer
import com.regx.ui.LocalScreenEnv
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.TintButton
import com.regx.ui.components.TopBar
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType

/** Settings › Playback diagnostics: how long each play took, and where the time went. */
@Composable
fun DiagnosticsScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val records by PlaybackTimer.records.collectAsState()
    val done = records.filter { it.totalMs != null }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { TopBar("Playback diagnostics", onBack = { env.nav.back() }) }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Playback diagnostics", style = ReGxType.title, color = c.text)
                Text(
                    "Time from your tap (or skip) until sound. Resolve = finding the audio URL on YouTube; " +
                        "ready = enough audio buffered. \"memory\" means the song was already resolved in the background; " +
                            "\"from cache\" means it played from storage (played before, prefetched or downloaded) with no YouTube request.",
                    style = ReGxType.body14, color = c.textMuted,
                )
            }
        }
        if (done.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Stat("Median total", PlaybackTimer.median(done.map { it.totalMs }))
                Stat("Median resolve", PlaybackTimer.median(done.map { it.resolveMs }))
                Stat("Median ready", PlaybackTimer.median(done.map { it.readyMs }))
            }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MonoLabel("${records.size} plays this session", Modifier.weight(1f))
                if (records.isNotEmpty()) TintButton("Clear") { PlaybackTimer.clear() }
            }
        }
        items(records.reversed(), key = { "${it.key}-${it.requestedAt}" }) { r ->
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(r.title.ifBlank { r.key }, style = ReGxType.label14, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                MonoLabel(
                    listOfNotNull(
                        r.cause,
                        r.totalMs?.let { "total $it ms" } ?: "in progress",
                        r.resolveMs?.let { "resolve $it ms (${r.resolveHow})" },
                        r.firstByteMs?.let { "1st byte $it ms" } ?: if (r.readyAt != null) "from cache" else null,
                        r.readyMs?.let { "ready $it ms" },
                        if (r.bitrate > 0) "${r.bitrate / 1000} kbps" else null,
                    ).joinToString(" · "),
                    color = if ((r.totalMs ?: 0) > 2500) c.accent else c.textDim,
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, ms: Long?) {
    val c = ReGx.colors
    Column {
        Text(ms?.let { "$it ms" } ?: "–", style = ReGxType.heading, color = c.text)
        MonoLabel(label)
    }
}
