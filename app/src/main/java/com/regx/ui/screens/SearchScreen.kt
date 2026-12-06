package com.regx.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.async
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.regx.model.Album
import com.regx.model.Track
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.components.AppBar
import com.regx.ui.components.EmptyState
import com.regx.ui.components.ListRow
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.QuickTile
import com.regx.ui.components.SearchField
import com.regx.ui.components.SectionHeader
import com.regx.ui.components.TagRow
import com.regx.ui.components.TintButton
import com.regx.ui.components.TrackRow
import com.regx.ui.components.UnderlineTabs
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.delay

@Composable
fun SearchScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val cache = env.cache
    val focus = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    // Debounced query that actually runs.
    var submitted by remember { mutableStateOf(cache.searchQuery.trim()) }
    LaunchedEffect(cache.searchQuery) {
        val q = cache.searchQuery.trim()
        if (q.length >= 2 || q.isEmpty()) { delay(450); submitted = q }
    }

    // YouTube Music: songs + albums/playlists, loaded side by side.
    var ytSongs by remember(submitted) { mutableStateOf<List<Track>?>(null) }
    var ytAlbums by remember(submitted) { mutableStateOf<List<Album>?>(null) }
    var ytError by remember(submitted) { mutableStateOf<String?>(null) }
    var ytRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(submitted, ytRetry) {
        if (submitted.isEmpty()) return@LaunchedEffect
        ytError = null
        try {
            kotlinx.coroutines.coroutineScope {
                val songs = async { env.container.youtube.searchSongs(submitted) }
                val albums = async { runCatching { env.container.youtube.searchAlbums(submitted) }.getOrDefault(emptyList()) }
                ytSongs = songs.await(); ytAlbums = albums.await()
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            ytError = "Couldn't reach YouTube Music."
            ytSongs = emptyList(); ytAlbums = emptyList()
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { AppBar("Search") }
        item {
            SearchField(
                cache.searchQuery, { cache.searchQuery = it }, "Songs, albums, artists",
                onSearch = { submitted = cache.searchQuery.trim(); focusManager.clearFocus() }, focusRequester = focus,
            )
        }
        item { UnderlineTabs(listOf("All", "Songs", "Albums"), cache.searchTab, { cache.searchTab = it }, Modifier.padding(top = 4.dp, bottom = 8.dp)) }

        if (submitted.isEmpty()) {
            if (cache.recentSearches.isNotEmpty()) {
                item { MonoLabel("Recent searches", Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                item { TagRow(cache.recentSearches.toList(), -1, { cache.searchQuery = cache.recentSearches[it]; submitted = cache.searchQuery }) }
                item { Spacer(Modifier.height(16.dp)) }
            }
            return@LazyColumn
        }

        val tab = cache.searchTab // 0 All, 1 Songs, 2 Albums
        run {
            run {
                val songs = ytSongs
                val albums = ytAlbums.orEmpty()
                if (tab != 2) item { Spacer(Modifier.height(8.dp)); SectionHeader("Songs") }
                if (tab != 2) when {
                    songs == null -> item { Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) } }
                    ytError != null -> item {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(ytError!!, style = ReGxType.body14, color = c.textMuted); TintButton("Retry") { ytRetry++ }
                        }
                    }
                    songs.isEmpty() -> item { Text("No songs found.", style = ReGxType.body14, color = c.textMuted, modifier = Modifier.padding(16.dp)) }
                    else -> {
                        val shown = if (tab == 0) songs.take(5) else songs
                        items(shown, key = { "y" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(shown, shown.indexOf(t)) }, env.actions) }
                    }
                }
                if (albums.isNotEmpty() && tab != 1) {
                    item { Spacer(Modifier.height(8.dp)); SectionHeader("Albums & playlists") }
                    val shownAlbums = if (tab == 0) albums.take(4) else albums
                    items(shownAlbums, key = { "ya" + it.id }) { a -> ListRow(a.title, a.artist, a.artworkUri, { env.nav.openAlbum(a) }) }
                }
            }
        }
    }
}

