package com.regx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regx.model.Album
import com.regx.model.Track
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.components.AlbumCard
import com.regx.ui.components.Artwork
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.SearchField
import com.regx.ui.components.SectionHeader
import com.regx.ui.components.TagRow
import com.regx.ui.components.TintButton
import com.regx.ui.components.TrackRow
import com.regx.ui.components.tappable
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

/**
 * Search: Spotify-style "Browse all" genre tiles until you type, then a top result, songs,
 * albums and playlists from YouTube Music (filter with the chips).
 */
@Composable
fun SearchScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val cache = env.cache
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    var submitted by remember { mutableStateOf(cache.searchQuery.trim()) }
    LaunchedEffect(cache.searchQuery) {
        val q = cache.searchQuery.trim()
        if (q.length >= 2 || q.isEmpty()) { delay(400); submitted = q }
    }

    var songs by remember(submitted) { mutableStateOf<List<Track>?>(null) }
    var albums by remember(submitted) { mutableStateOf<List<Album>>(emptyList()) }
    var playlists by remember(submitted) { mutableStateOf<List<Album>>(emptyList()) }
    var error by remember(submitted) { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(submitted, retry) {
        if (submitted.isEmpty()) return@LaunchedEffect
        error = null
        try {
            coroutineScope {
                val s = async { env.container.youtube.searchSongs(submitted) }
                val a = async { runCatching { env.container.youtube.searchAlbumsOnly(submitted) }.getOrDefault(emptyList()) }
                val p = async { runCatching { env.container.youtube.searchPlaylists(submitted) }.getOrDefault(emptyList()) }
                songs = s.await(); albums = a.await(); playlists = p.await()
            }
            if (submitted !in cache.recentSearches) {
                cache.recentSearches.add(0, submitted)
                while (cache.recentSearches.size > 8) cache.recentSearches.removeAt(cache.recentSearches.size - 1)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = "Couldn't reach YouTube Music."
            songs = emptyList()
        }
    }

    // Phone music is searched once the Local tab has been allowed (never asks from here).
    val localAllowed = com.regx.ui.rememberAudioPermission().granted
    LaunchedEffect(localAllowed) { if (localAllowed && cache.localTracks == null) cache.localTracks = env.container.local.tracks() }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { Text("Search", style = ReGxType.title, color = c.text, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 12.dp)) }
        item {
            SearchField(
                cache.searchQuery, { cache.searchQuery = it }, "What do you want to listen to?",
                onSearch = { submitted = cache.searchQuery.trim(); focusManager.clearFocus() }, focusRequester = focus,
            )
        }

        if (submitted.isEmpty()) {
            if (cache.recentSearches.isNotEmpty()) {
                item { MonoLabel("Recent searches", Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp)) }
                item { TagRow(cache.recentSearches.toList(), -1, { cache.searchQuery = cache.recentSearches[it]; submitted = cache.searchQuery }) }
            }
            item { Text("Browse all", style = ReGxType.heading, color = c.text, modifier = Modifier.padding(start = 16.dp, top = 24.dp, bottom = 12.dp)) }
            Genre.entries.chunked(2).forEach { row ->
                item(row.first().name) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { g -> GenreTile(g, { env.nav.push(Screen.Genre(g)) }, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            return@LazyColumn
        }

        item { TagRow(listOf("All", "Songs", "Albums", "Playlists"), cache.searchTab, { cache.searchTab = it }, Modifier.padding(vertical = 12.dp)) }
        val tab = cache.searchTab
        // Your downloads and the phone's own music match first (and work offline).
        if (tab == 0 || tab == 1) {
            val q = submitted.lowercase()
            val mine = (env.downloads.values.filter { it.status == com.regx.playback.Downloads.Status.DONE }.map { it.track } + cache.localTracks.orEmpty())
                .filter { t -> t.title.lowercase().contains(q) || t.artist.lowercase().contains(q) || t.album?.lowercase()?.contains(q) == true }
                .distinctBy { it.id }
            if (mine.isNotEmpty()) {
                item { SectionHeader("Downloaded & on this phone") }
                val shown = if (tab == 0) mine.take(4) else mine
                items(shown, key = { "m" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(shown, shown.indexOf(t)) }, env.actions, isPlayingNow = env.player.isPlaying) }
                item { Spacer(Modifier.height(12.dp)) }
            }
        }
        val list = songs
        when {
            list == null -> item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(26.dp)) } }
            error != null -> item {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(error!!, style = ReGxType.body14, color = c.textMuted); TintButton("Retry") { retry++ }
                }
            }
            else -> {
                if (tab == 0 && list.isNotEmpty()) {
                    item { SectionHeader("Top result"); Spacer(Modifier.height(8.dp)) }
                    item { TopResult(list.first()) { env.play(list, 0) } }
                }
                if ((tab == 0 || tab == 1) && list.isNotEmpty()) {
                    item { Spacer(Modifier.height(16.dp)); SectionHeader("Songs") }
                    val shown = if (tab == 0) list.take(5) else list
                    items(shown, key = { "s" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(shown, shown.indexOf(t)) }, env.actions, isPlayingNow = env.player.isPlaying) }
                }
                if ((tab == 0 || tab == 2) && albums.isNotEmpty()) albumSection("Albums", albums, shelf = tab == 0)
                if ((tab == 0 || tab == 3) && playlists.isNotEmpty()) albumSection("Playlists", playlists, shelf = tab == 0)
                if (list.isEmpty() && albums.isEmpty() && playlists.isEmpty()) item {
                    Text("No results for “$submitted”.", style = ReGxType.body14, color = c.textMuted, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.albumSection(title: String, list: List<Album>, shelf: Boolean) {
    item(title) { Spacer(Modifier.height(16.dp)); SectionHeader(title); Spacer(Modifier.height(8.dp)) }
    if (shelf) item("$title-row") {
        val env = LocalScreenEnv.current
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(list, key = { it.id }) { a -> AlbumCard(a.title, a.artist, a.artworkUri, { env.nav.openAlbum(a) }) }
        }
    } else items(list, key = { "$title${it.id}" }) { a ->
        val env = LocalScreenEnv.current
        com.regx.ui.components.ListRow(a.title, a.artist, a.artworkUri, { env.nav.openAlbum(a) })
    }
}

@Composable
private fun TopResult(t: Track, onPlay: () -> Unit) {
    val c = ReGx.colors
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(ReGxShapes.lg).background(c.surface).tappable(onPlay).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Artwork(t.artworkUri, t.title, Modifier.size(92.dp), ReGxShapes.md, 92.dp)
        Column(Modifier.weight(1f)) {
            Text(t.title, style = ReGxType.heading, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            MonoLabel("Song · ${t.artist}")
        }
        Box(Modifier.size(48.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, "Play", tint = c.onAccent, modifier = Modifier.size(28.dp))
        }
    }
}
