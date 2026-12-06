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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { AppBar("Library", Icons.Rounded.Add, "New playlist") { newPlaylist = true } }
        item { TagRow(listOf("Playlists", "Albums"), cache.libraryTab, { cache.libraryTab = it }, Modifier.padding(bottom = 8.dp)) }

        when (cache.libraryTab) {
            0 -> {
                item { ListRow("Liked songs", "${env.likedIds.size} songs", null, { env.nav.push(Screen.Liked) }, solidArt = true) }
                items(playlists, key = { it.id }) { p -> ListRow(p.name, "${p.trackCount} songs", p.artworkUri, { env.nav.push(Screen.PlaylistPage(p.id)) }) }
                if (playlists.isEmpty()) item { EmptyState("No playlists yet", "Long-press any song and choose “Add to playlist”, or make one now.", "New playlist" to { newPlaylist = true }) }
            }
            else -> {
                items(saved, key = { it.id }) { a -> ListRow(a.title, listOfNotNull(a.artist, a.year).joinToString(" · "), a.artworkUri, { env.nav.openAlbum(a) }) }
                if (saved.isEmpty()) item { EmptyState("No saved albums", "Tap the heart on an album or Archive item to keep it here.") }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }

    if (newPlaylist) NewPlaylistDialog(onDismiss = { newPlaylist = false }) { name ->
        newPlaylist = false
        scope.launch { val id = lib.createPlaylist(name); env.nav.push(Screen.PlaylistPage(id)) }
    }
}
