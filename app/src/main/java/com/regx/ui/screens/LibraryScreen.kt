package com.regx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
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
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.DownloadForOffline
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

/**
 * "Your Library", Spotify-style: filter chips (tap the selected one again to see everything),
 * pinned rows for Liked Songs, Downloads, phone music and History, then playlists and albums as a
 * list or a grid, sortable.
 */
@Composable
fun LibraryScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val lib = env.container.library
    val cache = env.cache
    val scope = rememberCoroutineScope()
    val playlists by lib.playlists.collectAsState(emptyList())
    val saved by lib.savedAlbums.collectAsState(emptyList())
    var newPlaylist by remember { mutableStateOf(false) }
    var grid by rememberSaveable { mutableStateOf(false) }
    var alphabetical by rememberSaveable { mutableStateOf(false) }
    val tab = cache.libraryTab
    val waitingForWifi by env.container.downloads.waitingForNetwork.collectAsState()
    // Back clears a filter before leaving the tab.
    androidx.activity.compose.BackHandler(enabled = tab != -1) { cache.libraryTab = -1 }

    val perm = com.regx.ui.rememberAudioPermission { cache.localTracks = null }
    var scanning by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(perm.granted, tab, cache.localTracks == null) {
        if ((tab == 3 || tab == -1) && perm.granted && cache.localTracks == null) {
            scanning = true
            cache.localTracks = env.container.local.tracks()
            scanning = false
        }
    }
    val account by env.container.account.state.collectAsState()
    androidx.compose.runtime.LaunchedEffect(Unit) { env.container.account.sync() }
    val showPlaylists = tab == -1 || tab == 0
    val showAlbums = tab == -1 || tab == 1
    val items = buildList {
        if (showPlaylists) {
            playlists.forEachIndexed { i, p -> add(LibItem("p${p.id}", p.name, "Playlist · ${p.trackCount} songs", p.artworkUri, p.name.lowercase(), i) { env.nav.push(Screen.PlaylistPage(p.id)) }) }
            if (account.signedIn) account.playlists.forEachIndexed { i, a ->
                add(LibItem("y${a.id}", a.title, "Playlist · ${a.artist}", a.artworkUri, a.title.lowercase(), 1_000 + i) { env.nav.openAlbum(a) })
            }
        }
        if (showAlbums) {
            saved.forEachIndexed { i, a -> add(LibItem("a${a.id}", a.title, "Album · ${a.artist}", a.artworkUri, a.title.lowercase(), 2_000 + i) { env.nav.openAlbum(a) }) }
            val savedTitles = saved.map { it.title.lowercase() to it.artist.lowercase() }.toSet()
            if (account.signedIn) account.albums.filter { (it.title.lowercase() to it.artist.lowercase()) !in savedTitles }.forEachIndexed { i, a ->
                add(LibItem("ya${a.id}", a.title, "Album · ${a.artist}", a.artworkUri, a.title.lowercase(), 3_000 + i) { env.nav.openAlbum(a) })
            }
        }
    }.let { if (alphabetical) it.sortedBy { i -> i.sortTitle } else it.sortedBy { i -> i.order } }
    val downloaded = env.downloads.values.count { it.status == com.regx.playback.Downloads.Status.DONE }
    val downloading = env.downloads.size - downloaded

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Your Library", style = ReGxType.title, color = c.text, modifier = Modifier.weight(1f))
                Box {
                    var addMenu by remember { mutableStateOf(false) }
                    IconButton(onClick = { addMenu = true }) { Icon(Icons.Rounded.Add, "Add", tint = c.text) }
                    androidx.compose.material3.DropdownMenu(addMenu, { addMenu = false }, shape = com.regx.ui.theme.ReGxShapes.md, containerColor = c.surfaceStrong) {
                        androidx.compose.material3.DropdownMenuItem({ Text("New playlist", style = ReGxType.label14, color = c.text) }, { addMenu = false; newPlaylist = true },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = c.textMuted) })
                        androidx.compose.material3.DropdownMenuItem({ Text("Import from Spotify", style = ReGxType.label14, color = c.text) }, { addMenu = false; env.nav.push(Screen.SpotifyImport()) },
                            leadingIcon = { Icon(Icons.Rounded.Link, null, tint = c.textMuted) })
                    }
                }
            }
        }
        item {
            TagRow(listOf("Playlists", "Albums", "Downloaded", "Local"), tab, { cache.libraryTab = if (it == tab) -1 else it }, Modifier.padding(bottom = 4.dp))
        }

        when (tab) {
            2 -> downloadsTab(env, waitingForWifi)
            3 -> localTab(env, perm, scanning)
            else -> {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.tappable({ alphabetical = !alphabetical }), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.SwapVert, null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                            Text(if (alphabetical) "Alphabetical" else "Recents", style = ReGxType.label13, color = c.textMuted)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { grid = !grid }) {
                            Icon(if (grid) Icons.AutoMirrored.Rounded.List else Icons.Rounded.GridView, if (grid) "List view" else "Grid view", tint = c.textMuted)
                        }
                    }
                }
                // Pinned: your collections that aren't playlists or albums.
                if (tab == 0) item("pin-liked") {
                    ListRow("Liked Songs", "Playlist · ${env.likedIds.size} songs", null, { env.nav.push(Screen.Liked) }, solidArt = true, artIcon = Icons.Rounded.Favorite, artSize = 64.dp)
                }
                // Pinned collections as a compact 2x2 grid instead of four tall rows.
                if (tab == -1) item("pins") {
                    val localCount = cache.localTracks?.size
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.regx.ui.components.QuickTile("Liked Songs", null, { env.nav.push(Screen.Liked) }, Modifier.weight(1f), solid = true, icon = Icons.Rounded.Favorite)
                            com.regx.ui.components.QuickTile(if (downloading > 0) "Downloads · $downloading" else "Downloads", null, { cache.libraryTab = 2 }, Modifier.weight(1f), icon = Icons.Rounded.DownloadForOffline)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.regx.ui.components.QuickTile(if (localCount != null && localCount > 0) "On this phone · $localCount" else "On this phone", null, { cache.libraryTab = 3 }, Modifier.weight(1f), icon = Icons.Rounded.PhoneAndroid)
                            com.regx.ui.components.QuickTile("History", null, { env.nav.push(Screen.History) }, Modifier.weight(1f), icon = Icons.Rounded.History)
                        }
                    }
                }
                if (items.isNotEmpty()) item { Spacer(Modifier.height(4.dp)) }
                if (grid) {
                    items(items.chunked(2), key = { it.first().key }) { row ->
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEach { i -> Box(Modifier.weight(1f)) { AlbumCard(i.title, i.subtitle, i.art, i.open, width = 168.dp) } }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                } else items(items, key = { it.key }) { i -> ListRow(i.title, i.subtitle, i.art, i.open, artSize = 64.dp) }
                // Nothing saved yet: say what will appear here and offer the two ways to start.
                if (items.isEmpty() && tab == -1) item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No playlists yet", style = ReGxType.subhead, color = c.text)
                        Text("Your playlists and saved albums will appear here.", style = ReGxType.body14, color = c.textMuted)
                        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            com.regx.ui.components.PrimaryButton("New playlist", null, { newPlaylist = true })
                            com.regx.ui.components.SecondaryButton("Import from Spotify", null, { env.nav.push(Screen.SpotifyImport()) })
                        }
                    }
                }
                if (items.isEmpty() && tab != -1) item {
                    if (tab == 0) EmptyState("No playlists yet", "Long-press any song and choose “Add to playlist”, make one now, or import one from Spotify with +.", "New playlist" to { newPlaylist = true })
                    else EmptyState("No saved albums", "Tap the heart on an album or playlist page to keep it here.")
                }
                if (account.status == com.regx.account.YouTubeAccount.Status.SIGNED_OUT && playlists.isEmpty() && saved.isEmpty()) item {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 16.dp).fillMaxWidth().clip(com.regx.ui.theme.ReGxShapes.lg).background(c.surface).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Sign in to see your YouTube Music playlists.", style = ReGxType.body14, color = c.textMuted, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(12.dp))
                        com.regx.ui.components.TintButton("Sign in") { env.nav.push(Screen.SignIn) }
                    }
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

/** Downloaded songs (play offline), newest last, with progress for running downloads. */
private fun androidx.compose.foundation.lazy.LazyListScope.downloadsTab(env: com.regx.ui.ScreenEnv, waitingForWifi: Boolean) {
    val all = env.downloads.values.toList()
    val done = all.filter { it.status == com.regx.playback.Downloads.Status.DONE }.map { it.track }
    val pending = all.filter { it.status != com.regx.playback.Downloads.Status.DONE }
    if (all.isEmpty()) {
        item { EmptyState("No downloads yet", "Download a song from its ⋮ menu, or a whole album or playlist with the arrow on its page. Downloads play without a connection.") }
        return
    }
    item {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (done.isNotEmpty()) {
                com.regx.ui.components.PrimaryButton("Play", androidx.compose.material.icons.Icons.Rounded.PlayArrow, { env.play(done, 0) })
                com.regx.ui.components.SecondaryButton("Shuffle", androidx.compose.material.icons.Icons.Rounded.Shuffle, { env.play(done, 0, shuffle = true) })
            }
            Spacer(Modifier.weight(1f))
        }
    }
    item {
        com.regx.ui.components.MonoLabel(
            "${done.size} songs · ${formatBytes(all.sumOf { it.bytes })}" +
                (if (pending.isNotEmpty()) " · ${pending.size} in progress" else "") +
                (if (waitingForWifi) " · waiting for Wi-Fi" else ""),
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
    items(pending, key = { "dp" + it.track.id }) { d ->
        Column(Modifier.fillMaxWidth()) {
            TrackRow(d.track, env.isPlaying(d.track), { if (d.status == com.regx.playback.Downloads.Status.FAILED) env.container.downloads.download(listOf(d.track)) }, env.actions, isPlayingNow = env.player.isPlaying)
            if (d.status == com.regx.playback.Downloads.Status.FAILED) Text("Failed · tap to retry", style = ReGxType.body14, color = ReGx.colors.accent, modifier = Modifier.padding(start = 76.dp, bottom = 6.dp))
            else androidx.compose.material3.LinearProgressIndicator(
                progress = { d.percent / 100f }, color = ReGx.colors.accent, trackColor = ReGx.colors.border,
                modifier = Modifier.padding(start = 76.dp, end = 24.dp, bottom = 6.dp).fillMaxWidth().height(2.dp),
            )
        }
    }
    items(done, key = { "d" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(done, done.indexOf(t)) }, env.actions, isPlayingNow = env.player.isPlaying) }
}

/** Music files stored on the phone. */
private fun androidx.compose.foundation.lazy.LazyListScope.localTab(env: com.regx.ui.ScreenEnv, perm: com.regx.ui.PermissionState, scanning: Boolean) {
    if (!perm.granted) {
        item { EmptyState("Music on this phone", "ReGx needs permission to read the music files stored on this phone.", "Allow access" to { perm.request() }) }
        return
    }
    val tracks = env.cache.localTracks.orEmpty()
    item {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (tracks.isNotEmpty()) {
                com.regx.ui.components.PrimaryButton("Play", androidx.compose.material.icons.Icons.Rounded.PlayArrow, { env.play(tracks, 0) })
                com.regx.ui.components.SecondaryButton("Shuffle", androidx.compose.material.icons.Icons.Rounded.Shuffle, { env.play(tracks, 0, shuffle = true) })
            }
            Spacer(Modifier.weight(1f))
            com.regx.ui.components.TintButton(if (scanning) "Scanning…" else "Rescan", androidx.compose.material.icons.Icons.Rounded.Refresh) { env.cache.localTracks = null }
        }
    }
    item { com.regx.ui.components.MonoLabel("${tracks.size} songs on this phone", Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
    items(tracks, key = { "l" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(tracks, tracks.indexOf(t)) }, env.actions, isPlayingNow = env.player.isPlaying) }
    if (tracks.isEmpty() && !scanning) item { EmptyState("No music found", "Copy audio files to the phone's Music folder, then tap Rescan.") }
}

private fun formatBytes(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / (1L shl 30).toDouble())
    b >= 1L shl 20 -> "%.0f MB".format(b / (1L shl 20).toDouble())
    else -> "${b / 1024} KB"
}
