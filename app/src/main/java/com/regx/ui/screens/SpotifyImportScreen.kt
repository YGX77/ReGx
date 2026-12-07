package com.regx.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regx.model.Track
import com.regx.source.spotify.SpotifyLinks
import com.regx.source.spotify.SpotifyList
import com.regx.source.spotify.SpotifyReader
import com.regx.source.spotify.TrackMatcher
import com.regx.source.youtube.YouTubeParsing
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.components.Artwork
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.PrimaryButton
import com.regx.ui.components.SecondaryButton
import com.regx.ui.components.TintButton
import com.regx.ui.components.TopBar
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Import from Spotify: paste (or share) a playlist or album link; ReGx reads it, finds each song
 * on YouTube Music, then saves it as a ReGx playlist (and, when signed in, optionally to your
 * YouTube Music account too).
 */
@Composable
fun SpotifyImportScreen(page: Screen.SpotifyImport) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val account by env.container.account.state.collectAsState()

    var link by remember { mutableStateOf(page.link.orEmpty()) }
    var list by remember { mutableStateOf<SpotifyList?>(null) }
    val matches = remember { mutableStateListOf<Track?>() }
    var done by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var name by remember { mutableStateOf("") }
    var toYouTube by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    fun start() {
        if (busy) return
        error = null; list = null; matches.clear(); done = 0; busy = true
        scope.launch {
            try {
                val l = SpotifyReader(env.container.http).load(link.trim())
                list = l; name = l.name
                matches.addAll(List(l.tracks.size) { null })
                val gate = Semaphore(4)
                coroutineScope {
                    l.tracks.mapIndexed { i, t ->
                        async(Dispatchers.IO) {
                            gate.withPermit {
                                val found = runCatching { TrackMatcher.best(t, env.container.youtube.searchSongs(TrackMatcher.query(t))) }.getOrNull()
                                launch(Dispatchers.Main) { matches[i] = found; done++ }
                            }
                        }
                    }.awaitAll()
                }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                error = e.message ?: "Couldn't import this link"
            } finally { busy = false }
        }
    }

    // A link that came in from a share opens straight away.
    LaunchedEffect(Unit) {
        if (page.link != null && SpotifyLinks.parse(link) != null) start()
    }

    val l = list
    val found = matches.filterNotNull().distinctBy { it.id }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { TopBar("Import from Spotify", onBack = { env.nav.back() }) }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Paste a link to a public Spotify playlist or album. ReGx finds each song on YouTube Music.", style = ReGxType.body14, color = c.textMuted)
                OutlinedTextField(
                    link, { link = it }, Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("https://open.spotify.com/playlist/…", color = c.textDim) },
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.border, focusedTextColor = c.text, unfocusedTextColor = c.text, cursorColor = c.accent),
                    shape = ReGxShapes.md,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton(if (busy) "Importing…" else "Import", null, { start() })
                    TintButton("Paste", Icons.Rounded.ContentPaste) { clipboardText(context)?.let { link = it } }
                }
                error?.let { Text(it, style = ReGxType.body14, color = c.accent) }
            }
        }
        if (l != null) {
            item {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Artwork(l.cover, l.name, Modifier.size(72.dp), ReGxShapes.md, 72.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.name, style = ReGxType.subhead, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        MonoLabel(listOfNotNull(if (l.type == "album") "Album" else "Playlist", l.owner, "${l.tracks.size} songs").joinToString(" · "))
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (busy || done < l.tracks.size) {
                        Text("Finding songs on YouTube Music… $done of ${l.tracks.size}", style = ReGxType.label13, color = c.textMuted)
                        LinearProgressIndicator(progress = { if (l.tracks.isEmpty()) 1f else done / l.tracks.size.toFloat() }, color = c.accent, trackColor = c.border, modifier = Modifier.fillMaxWidth())
                    } else {
                        Text("Found ${found.size} of ${l.tracks.size} songs.", style = ReGxType.label14, color = c.text)
                    }
                    if (l.type == "playlist" && l.tracks.size >= 100) Text("Spotify shares the first 100 songs of a playlist without an account, so longer playlists are cut at 100.", style = ReGxType.body14, color = c.textDim)
                    if (!busy && found.isNotEmpty()) {
                        OutlinedTextField(
                            name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Playlist name") },
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.border, focusedTextColor = c.text, unfocusedTextColor = c.text, cursorColor = c.accent, focusedLabelColor = c.accent, unfocusedLabelColor = c.textMuted),
                            shape = ReGxShapes.md,
                        )
                        if (account.signedIn) Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Also save to my YouTube Music", style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f))
                            Switch(toYouTube, { toYouTube = it })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton(if (saving) "Saving…" else "Save playlist", null, {
                                if (saving) return@PrimaryButton
                                saving = true
                                scope.launch {
                                    val lib = env.container.library
                                    val id = lib.createPlaylist(name.ifBlank { l.name })
                                    lib.addToPlaylist(id, found)
                                    if (toYouTube) {
                                        val ok = runCatching { env.container.account.innerTube.createPlaylist(name.ifBlank { l.name }, found.mapNotNull { YouTubeParsing.videoId(it.streamUri) }) }.getOrNull() != null
                                        if (ok) env.container.account.sync(force = true) else env.toast("Saved in ReGx; couldn't create it on YouTube Music")
                                    }
                                    saving = false
                                    env.toast("Playlist saved")
                                    env.nav.back()
                                    env.nav.push(Screen.PlaylistPage(id))
                                }
                            })
                            SecondaryButton("Play", null, { env.play(found, 0) })
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
            itemsIndexed(l.tracks) { i, t ->
                val m = matches.getOrNull(i)
                val checked = i < matches.size && (m != null || done == l.tracks.size || !busy)
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                        when {
                            m != null -> Icon(Icons.Rounded.CheckCircle, "Found", tint = c.accent, modifier = Modifier.size(20.dp))
                            checked -> Icon(Icons.Rounded.RemoveCircleOutline, "Not found", tint = c.textDim, modifier = Modifier.size(20.dp))
                            else -> Box(Modifier.size(8.dp).clip(ReGxShapes.full).background(c.border))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = ReGxType.label14, color = if (m == null && checked) c.textDim else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(m?.let { "${it.title} · ${it.artist}" } ?: t.artists.joinToString(), style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private fun clipboardText(context: Context): String? =
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()

