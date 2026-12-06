package com.regx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.components.AlbumCard
import com.regx.ui.components.EmptyState
import com.regx.ui.components.ListRow
import com.regx.ui.components.TagRow
import com.regx.ui.components.TrackRow
import com.regx.ui.components.tappable
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch

private data class LibItem(val key: String, val title: String, val subtitle: String, val art: String?, val sortTitle: String, val order: Int, val open: () -> Unit)

/** "Your Library": playlists, saved albums and history, as a list or a grid, sortable. */
@Composable
fun LibraryScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val lib = env.container.library
    val cache = env.cache
    val scope = rememberCoroutineScope()
    val playlists by lib.playlists.collectAsState(emptyList())
    val saved by lib.savedAlbums.collectAsState(emptyList())
    val history by lib.recent(60).collectAsState(emptyList())
    var newPlaylist by remember { mutableStateOf(false) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var alphabetical by rememberSaveable { mutableStateOf(false) }

    val account by env.container.account.state.collectAsState()
    androidx.compose.runtime.LaunchedEffect(Unit) { env.container.account.sync() }
    val items = buildList {
        if (cache.libraryTab == 0) {
            playlists.forEachIndexed { i, p -> add(LibItem("p${p.id}", p.name, "Playlist · ${p.trackCount} songs", p.artworkUri, p.name.lowercase(), i) { env.nav.push(Screen.PlaylistPage(p.id)) }) }
            if (account.signedIn) account.playlists.forEachIndexed { i, a ->
                add(LibItem("y${a.id}", a.title, "YouTube Music · ${a.artist}", a.artworkUri, a.title.lowercase(), playlists.size + i) { env.nav.openAlbum(a) })
            }
        }
        if (cache.libraryTab == 1) {
            saved.forEachIndexed { i, a -> add(LibItem("a${a.id}", a.title, "Album · ${a.artist}", a.artworkUri, a.title.lowercase(), i) { env.nav.openAlbum(a) }) }
            val savedTitles = saved.map { it.title.lowercase() to it.artist.lowercase() }.toSet()
            if (account.signedIn) account.albums.filter { (it.title.lowercase() to it.artist.lowercase()) !in savedTitles }.forEachIndexed { i, a ->
                add(LibItem("y${a.id}", a.title, "Album · ${a.artist}", a.artworkUri, a.title.lowercase(), saved.size + i) { env.nav.openAlbum(a) })
            }
        }
    }.let { if (alphabetical) it.sortedBy { i -> i.sortTitle } else it.sortedBy { i -> i.order } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c.accent, lerp(c.accent, Color(0xFFB06DE3), 0.7f)))).tappable({ env.nav.push(Screen.Studio) }),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.GraphicEq, "Customization Studio", tint = c.onAccent, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(12.dp))
                Text("Your Library", style = ReGxType.title, color = c.text, modifier = Modifier.weight(1f))
                IconButton(onClick = { newPlaylist = true }) { Icon(Icons.Rounded.Add, "New playlist", tint = c.text) }
            }
        }
        item { TagRow(listOf("Playlists", "Albums", "History"), cache.libraryTab, { cache.libraryTab = it }, Modifier.padding(bottom = 8.dp)) }

        if (cache.libraryTab != 2) item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.tappable({ alphabetical = !alphabetical }), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.SwapVert, null, tint = c.text, modifier = Modifier.size(18.dp))
                    Text(if (alphabetical) "Alphabetical" else "Recents", style = ReGxType.label13, color = c.text)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { grid = !grid }) {
                    Icon(if (grid) Icons.AutoMirrored.Rounded.List else Icons.Rounded.GridView, if (grid) "List view" else "Grid view", tint = c.text)
                }
            }
        }

        when (cache.libraryTab) {
            2 -> {
                if (history.isEmpty()) item { EmptyState("Nothing played yet", "Songs you play show up here.") }
                items(history, key = { "h" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(history, history.indexOf(t)) }, env.actions, isPlayingNow = env.player.isPlaying) }
            }
            else -> {
                if (cache.libraryTab == 0) item {
                    ListRow("Liked Songs", "Playlist · ${env.likedIds.size} songs", null, { env.nav.push(Screen.Liked) }, solidArt = true, artIcon = Icons.Rounded.Favorite, artSize = 64.dp)
                }
                if (grid) {
                    items(items.chunked(2), key = { it.first().key }) { row ->
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { i -> Box(Modifier.weight(1f)) { AlbumCard(i.title, i.subtitle, i.art, i.open, width = 168.dp) } }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else items(items, key = { it.key }) { i -> ListRow(i.title, i.subtitle, i.art, i.open, artSize = 64.dp) }
                if (cache.libraryTab != 2 && account.status == com.regx.account.YouTubeAccount.Status.SIGNED_OUT) item {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Have a YouTube Music library? Sign in to see it here.", style = ReGxType.body14, color = c.textMuted, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        com.regx.ui.components.TintButton("Sign in") { env.nav.push(Screen.SignIn) }
                    }
                }
                if (items.isEmpty()) item {
                    if (cache.libraryTab == 0) EmptyState("No playlists yet", "Long-press any song and choose “Add to playlist”, or make one now.", "New playlist" to { newPlaylist = true })
                    else EmptyState("No saved albums", "Tap the heart on an album or playlist page to keep it here.")
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (newPlaylist) NewPlaylistDialog(onDismiss = { newPlaylist = false }) { name ->
        newPlaylist = false
        scope.launch { val id = lib.createPlaylist(name); env.nav.push(Screen.PlaylistPage(id)) }
    }
}
