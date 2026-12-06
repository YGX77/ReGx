package com.regx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.components.AppBar
import com.regx.ui.components.EmptyState
import com.regx.ui.components.ListRow
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.PrimaryButton
import com.regx.ui.components.SecondaryButton
import com.regx.ui.components.TagRow
import com.regx.ui.components.TintButton
import com.regx.ui.components.TrackRow
import com.regx.ui.rememberAudioPermission
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen() {
    val env = LocalScreenEnv.current
    val lib = env.container.library
    val cache = env.cache
    val scope = rememberCoroutineScope()
    val playlists by lib.playlists.collectAsState(emptyList())
    val saved by lib.savedAlbums.collectAsState(emptyList())
    var newPlaylist by remember { mutableStateOf(false) }
    val perm = rememberAudioPermission { cache.localTracks = null }
    var scanning by remember { mutableStateOf(false) }

    LaunchedEffect(perm.granted, cache.libraryTab, cache.localTracks == null) {
        if (cache.libraryTab == 2 && perm.granted && cache.localTracks == null) {
            scanning = true
            cache.localTracks = env.container.local.tracks()
            scanning = false
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { AppBar("Library", Icons.Rounded.Add, "New playlist") { newPlaylist = true } }
        item { TagRow(listOf("Playlists", "Albums", "Local"), cache.libraryTab, { cache.libraryTab = it }, Modifier.padding(bottom = 8.dp)) }

        when (cache.libraryTab) {
            0 -> {
                item { ListRow("Liked songs", "${env.likedIds.size} songs", null, { env.nav.push(Screen.Liked) }, solidArt = true) }
                items(playlists, key = { it.id }) { p -> ListRow(p.name, "${p.trackCount} songs", p.artworkUri, { env.nav.push(Screen.PlaylistPage(p.id)) }) }
                if (playlists.isEmpty()) item { EmptyState("No playlists yet", "Long-press any song and choose “Add to playlist”, or make one now.", "New playlist" to { newPlaylist = true }) }
            }
            1 -> {
                items(saved, key = { it.id }) { a -> ListRow(a.title, listOfNotNull(when (a.source) { com.regx.model.Source.ARCHIVE -> "Archive"; com.regx.model.Source.YOUTUBE -> "YouTube Music"; else -> "Local" }, a.artist, a.year).joinToString(" · "), a.artworkUri, { env.nav.openAlbum(a) }) }
                if (saved.isEmpty()) item { EmptyState("No saved albums", "Tap the heart on an album or Archive item to keep it here.") }
            }
            else -> {
                if (!perm.granted) {
                    item { EmptyState("Your music files", "ReGx needs permission to read the music stored on this phone.", "Allow access" to { perm.request() }) }
                } else {
                    val tracks = cache.localTracks.orEmpty()
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton("Play", Icons.Rounded.PlayArrow, { env.play(tracks, 0) })
                            SecondaryButton("Shuffle", Icons.Rounded.Shuffle, { env.play(tracks, 0, shuffle = true) })
                            Spacer(Modifier.weight(1f))
                            TintButton(if (scanning) "Scanning…" else "Rescan", Icons.Rounded.Refresh) { cache.localTracks = null }
                        }
                    }
                    item { MonoLabel("${tracks.size} songs on this phone", Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                    items(tracks, key = { it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(tracks, tracks.indexOf(t)) }, env.actions) }
                    if (tracks.isEmpty() && !scanning) item { EmptyState("No music found", "Copy audio files to the phone's Music folder, then tap Rescan.") }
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
