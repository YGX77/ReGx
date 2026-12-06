package com.regx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import com.regx.model.Album
import com.regx.source.archive.ArchiveShelf
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.Tab
import com.regx.ui.components.AlbumCard
import com.regx.ui.components.AppBar
import com.regx.ui.components.QuickTile
import com.regx.ui.components.SectionHeader
import com.regx.ui.components.TagRow
import com.regx.ui.components.TintButton
import com.regx.ui.components.TrackRow
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType

private data class Shortcut(val title: String, val art: String?, val solid: Boolean = false, val open: () -> Unit)

/** Home, "your music first": shortcuts, recently played, playlists — then the Archive. */
@Composable
fun HomeScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val lib = env.container.library
    val recent by lib.recent(30).collectAsState(emptyList())
    val playlists by lib.playlists.collectAsState(emptyList())
    val saved by lib.savedAlbums.collectAsState(emptyList())
    val likedCount = env.likedIds.size
    val settings by env.container.settings.settings.collectAsState(com.regx.data.Settings())

    val shortcuts = buildList {
        add(Shortcut("Liked songs", null, solid = true) { env.nav.push(Screen.Liked) })
        playlists.take(2).forEach { p -> add(Shortcut(p.name, p.artworkUri) { env.nav.push(Screen.PlaylistPage(p.id)) }) }
        saved.take(2).forEach { a -> add(Shortcut(a.title, a.artworkUri) { env.nav.openAlbum(a) }) }
        recent.filter { it.albumId != null }.distinctBy { it.albumId }.forEach { t ->
            if (size < 6 && none { s -> s.title == (t.album ?: t.title) }) add(Shortcut(t.album ?: t.title, t.artworkUri) { env.nav.push(Screen.AlbumPage(t.source, t.albumId!!, t.album)) })
        }
    }.take(6)
    val isNew = recent.isEmpty() && playlists.isEmpty() && saved.isEmpty() && likedCount == 0

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { AppBar("ReGx", Icons.Outlined.Settings, "Settings") { env.nav.push(Screen.Settings) } }

        if (isNew) item {
            Box(Modifier.padding(16.dp)) {
                androidx.compose.foundation.layout.Column(
                    Modifier.fillMaxWidth().clip(ReGxShapes.lg).background(c.surface).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Welcome to ReGx", style = ReGxType.heading, color = c.text)
                    Text("Play the music on your phone, or dig into millions of free recordings on the Internet Archive.", style = ReGxType.body14, color = c.textMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TintButton("Browse the Archive") { env.nav.select(Tab.SEARCH) }
                        TintButton("My music files") { env.cache.libraryTab = 2; env.nav.select(Tab.LIBRARY) }
                    }
                }
            }
        } else item {
            // 2-column grid of shortcuts.
            androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                shortcuts.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { s -> QuickTile(s.title, s.art, s.open, Modifier.weight(1f), solid = s.solid) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item { Spacer(Modifier.height(12.dp)); SectionHeader("Recently played", "History", { env.nav.push(Screen.History) }) }
            val shown = recent.take(4)
            items(shown, key = { "r" + it.id }) { t ->
                TrackRow(t, env.isPlaying(t), onClick = { env.play(shown, shown.indexOf(t)) }, actions = env.actions)
            }
        }

        if (playlists.isNotEmpty()) {
            item { Spacer(Modifier.height(12.dp)); SectionHeader("Your playlists", "See all", { env.cache.libraryTab = 0; env.nav.select(Tab.LIBRARY) }) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(playlists, key = { it.id }) { p -> AlbumCard(p.name, "${p.trackCount} songs", p.artworkUri, { env.nav.push(Screen.PlaylistPage(p.id)) }) }
                }
            }
        }

        if (settings.youtube) {
            item { Spacer(Modifier.height(12.dp)); SectionHeader("From YouTube Music", "Search", { env.cache.searchTab = 1; env.nav.select(Tab.SEARCH) }) }
            item { YouTubeShelf() }
        }

        item { Spacer(Modifier.height(12.dp)); SectionHeader("From the Archive", "Browse", { env.nav.push(Screen.ShelfPage(env.cache.selectedShelf)) }) }
        item {
            val shelves = ArchiveShelf.entries
            TagRow(shelves.map { it.label }, shelves.indexOf(env.cache.selectedShelf), { env.cache.selectedShelf = shelves[it] }, Modifier.padding(vertical = 4.dp))
        }
        item { ShelfRow(env.cache.selectedShelf) { env.nav.openAlbum(it) } }
    }
}

@Composable
private fun ShelfRow(shelf: ArchiveShelf, onOpen: (Album) -> Unit) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    var error by remember(shelf) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    val items = env.cache.shelves[shelf]
    LaunchedEffect(shelf, retry) {
        if (env.cache.shelves[shelf] == null) {
            error = null
            try { env.cache.shelves[shelf] = env.container.archive.shelf(shelf) } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                error = "Couldn't load the Archive."
            }
        }
    }
    when {
        items != null -> LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.id }) { a -> AlbumCard(a.title, listOfNotNull(a.artist, a.year).joinToString(" · "), a.artworkUri, { onOpen(a) }) }
        }
        error != null -> Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(error!!, style = ReGxType.body14, color = c.textMuted)
            TintButton("Retry") { retry++ }
        }
        else -> Box(Modifier.fillMaxWidth().height(188.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
    }
}

/** Trending music on YouTube (falls back to a "top hits" search where the chart is empty). Tap plays the shelf. */
@Composable
private fun YouTubeShelf() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    var error by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(retry) {
        if (env.cache.ytShelf != null) return@LaunchedEffect
        error = false
        try {
            val yt = env.container.youtube
            env.cache.ytShelf = runCatching { yt.trending() }.getOrDefault(emptyList()).ifEmpty { yt.searchSongs("top hits") }.take(20)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = true
        }
    }
    val items = env.cache.ytShelf
    when {
        items != null -> LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items.size, key = { items[it].id }) { i -> val t = items[i]; AlbumCard(t.title, t.artist, t.artworkUri, { env.play(items, i) }) }
        }
        error -> Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Couldn't load YouTube Music.", style = ReGxType.body14, color = c.textMuted)
            TintButton("Retry") { retry++ }
        }
        else -> Box(Modifier.fillMaxWidth().height(188.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
        }
    }
}
