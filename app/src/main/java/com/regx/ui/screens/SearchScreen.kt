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
import com.regx.source.archive.ArchiveShelf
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
import com.regx.ui.rememberAudioPermission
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
    val perm = rememberAudioPermission { cache.localTracks = null }

    // Debounced query that actually runs.
    var submitted by remember { mutableStateOf(cache.searchQuery.trim()) }
    LaunchedEffect(cache.searchQuery) {
        val q = cache.searchQuery.trim()
        if (q.length >= 2 || q.isEmpty()) { delay(450); submitted = q }
    }

    val archiveResults = remember(submitted) { mutableStateListOf<Album>() }
    var page by remember(submitted) { mutableIntStateOf(1) }
    var loading by remember(submitted) { mutableStateOf(false) }
    var error by remember(submitted) { mutableStateOf<String?>(null) }
    var endReached by remember(submitted) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(submitted, page, retry) {
        if (submitted.isEmpty()) return@LaunchedEffect
        loading = true; error = null
        try {
            val r = env.container.archive.search(submitted, page)
            if (r.isEmpty()) endReached = true
            archiveResults.addAll(r.filter { a -> archiveResults.none { it.id == a.id } })
            if (page == 1 && submitted !in cache.recentSearches) { cache.recentSearches.add(0, submitted); while (cache.recentSearches.size > 8) cache.recentSearches.removeAt(cache.recentSearches.size - 1) }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            error = "Couldn't reach the Archive."
        } finally { loading = false }
    }

    // YouTube Music: songs + albums/playlists, loaded side by side.
    val ytEnabled by env.container.settings.settings.collectAsState(com.regx.data.Settings())
    var ytSongs by remember(submitted) { mutableStateOf<List<Track>?>(null) }
    var ytAlbums by remember(submitted) { mutableStateOf<List<Album>?>(null) }
    var ytError by remember(submitted) { mutableStateOf<String?>(null) }
    var ytRetry by remember { mutableIntStateOf(0) }
    LaunchedEffect(submitted, ytRetry, ytEnabled.youtube) {
        if (submitted.isEmpty() || !ytEnabled.youtube) return@LaunchedEffect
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

    LaunchedEffect(perm.granted) {
        if (perm.granted && cache.localTracks == null) cache.localTracks = env.container.local.tracks()
    }
    val localResults: List<Track> = remember(submitted, cache.localTracks) {
        val q = submitted.lowercase()
        if (q.isEmpty()) emptyList() else cache.localTracks.orEmpty().filter { t ->
            t.title.lowercase().contains(q) || t.artist.lowercase().contains(q) || (t.album?.lowercase()?.contains(q) == true)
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
        item { UnderlineTabs(listOf("All", "YouTube", "Archive", "Local"), cache.searchTab, { cache.searchTab = it }, Modifier.padding(top = 4.dp, bottom = 8.dp)) }

        if (submitted.isEmpty()) {
            if (cache.recentSearches.isNotEmpty()) {
                item { MonoLabel("Recent searches", Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
                item { TagRow(cache.recentSearches.toList(), -1, { cache.searchQuery = cache.recentSearches[it]; submitted = cache.searchQuery }) }
                item { Spacer(Modifier.height(16.dp)) }
            }
            item { SectionHeader("Browse the Archive") }
            item {
                androidx.compose.foundation.layout.Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ArchiveShelf.entries.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { s -> QuickTile(s.label, null, { env.nav.push(Screen.ShelfPage(s)) }, Modifier.weight(1f)) }
                        }
                    }
                }
            }
            return@LazyColumn
        }

        val tab = cache.searchTab // 0 All, 1 YouTube, 2 Archive, 3 Local
        val showLocal = tab == 0 || tab == 3
        val showYouTube = tab == 0 || tab == 1
        val showArchive = tab == 0 || tab == 2
        if (showLocal) {
            if (!perm.granted) {
                if (tab == 3) item { EmptyState("Your music files", "Allow access to search the music on this phone.", "Allow access" to { perm.request() }) }
            } else if (localResults.isNotEmpty()) {
                item { SectionHeader("On this phone") }
                val shown = if (tab == 0) localResults.take(4) else localResults
                items(shown, key = { "l" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(shown, shown.indexOf(t)) }, env.actions) }
            } else if (tab == 3) item { EmptyState("No matches on this phone") }
        }
        if (showYouTube) {
            if (!ytEnabled.youtube) {
                if (tab == 1) item { EmptyState("YouTube Music is off", "Turn it on in Settings to search it here.") }
            } else {
                val songs = ytSongs
                val albums = ytAlbums.orEmpty()
                item { Spacer(Modifier.height(8.dp)); SectionHeader("Songs · YouTube Music") }
                when {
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
                if (albums.isNotEmpty()) {
                    item { Spacer(Modifier.height(8.dp)); SectionHeader("Albums & playlists · YouTube Music") }
                    val shownAlbums = if (tab == 0) albums.take(4) else albums
                    items(shownAlbums, key = { "ya" + it.id }) { a -> ListRow(a.title, a.artist, a.artworkUri, { env.nav.openAlbum(a) }) }
                }
            }
        }
        if (showArchive) {
            item { Spacer(Modifier.height(8.dp)); SectionHeader("Archive items") }
            items(archiveResults, key = { "a" + it.id }) { a ->
                ListRow(a.title, listOfNotNull(a.artist, a.year).joinToString(" · "), a.artworkUri, { env.nav.openAlbum(a) })
            }
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    when {
                        loading -> CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                        error != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(error!!, style = ReGxType.body14, color = c.textMuted); TintButton("Retry") { retry++ }
                        }
                        archiveResults.isEmpty() -> Text("Nothing on the Archive for “$submitted”.", style = ReGxType.body14, color = c.textMuted)
                        !endReached && archiveResults.size >= 40 -> TintButton("Load more") { page++ }
                    }
                }
            }
        }
    }
}

/** Full list for one Archive shelf ("Browse"). */
@Composable
fun ShelfScreen(shelf: ArchiveShelf) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    var retry by remember { mutableIntStateOf(0) }
    val state by com.regx.ui.rememberLoad(shelf, retry) { env.container.archive.shelf(shelf, rows = 60) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { com.regx.ui.components.TopBar(shelf.label, onBack = { env.nav.back() }) }
        when (val s = state) {
            is com.regx.ui.Load.Ok -> items(s.value, key = { it.id }) { a -> ListRow(a.title, listOfNotNull(a.artist, a.year).joinToString(" · "), a.artworkUri, { env.nav.openAlbum(a) }) }
            is com.regx.ui.Load.Err -> item { EmptyState("Couldn't load", s.message, "Retry" to { retry++ }) }
            com.regx.ui.Load.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(24.dp)) }
            }
        }
    }
}
