package com.regx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.text.withStyle
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regx.customization.CardLayout
import com.regx.customization.HomeSection
import com.regx.model.Album
import com.regx.model.Source
import com.regx.model.Track
import com.regx.source.youtube.YouTubeParsing
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.Tab
import com.regx.ui.color.rememberArtworkPalette
import com.regx.ui.components.AlbumCard
import com.regx.ui.components.Artwork
import com.regx.ui.components.EqualizerBars
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.QuickTile
import com.regx.ui.components.SectionHeader
import com.regx.ui.components.SkeletonCard
import com.regx.ui.components.TintButton
import com.regx.ui.components.TrackRow
import com.regx.ui.components.tappable
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import java.util.Calendar

private data class Shortcut(
    val key: String, val title: String, val art: String?, val solid: Boolean = false,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    /** One line under the title on the poster card ("1,204 songs", "Mix"…), with an optional glyph. */
    val meta: String? = null, val metaIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    val open: () -> Unit,
)

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Good night"
}

/**
 * Home, "your music first": greeting, shortcut grid, then the sections in the order and
 * visibility set in Studio › Home (recently played, quick picks, mixes, trending, playlists,
 * saved albums).
 */
@Composable
fun HomeScreen() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val cfg = ReGx.config.home
    val lib = env.container.library
    val recent by lib.recent(40).collectAsState(emptyList())
    val playlists by lib.playlists.collectAsState(emptyList())
    val saved by lib.savedAlbums.collectAsState(emptyList())
    val liked by lib.liked.collectAsState(emptyList())
    val feed by env.container.homeFeed.feed.collectAsState()
    val feedLoading by env.container.homeFeed.loading.collectAsState()

    val account by env.container.account.state.collectAsState()
    LaunchedEffect(recent.firstOrNull()?.id) { env.container.homeFeed.refreshIfStale(recent) }
    LaunchedEffect(Unit) { env.container.account.sync() }

    val cardWidth: Dp = when (cfg.cardLayout) {
        CardLayout.LARGE_CARDS -> (cfg.artworkSize * 1.3f).dp
        CardLayout.COMPACT -> (cfg.artworkSize * 0.75f).dp
        else -> cfg.artworkSize.dp
    }
    val online = com.regx.ui.rememberOnline()
    val isNew = recent.isEmpty() && playlists.isEmpty() && saved.isEmpty() && env.likedIds.isEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item { HomeHeader() }
        if (!online) item("offline") { OfflineCard() }
        else if (isNew) item { Welcome() }
        else item("hero") { HomeHero(recent) }

        // Five sections at first; the rest wait behind "Show more" (less to take in at once).
        var shown = 0
        var held = false
        cfg.visibleSections.forEach { section ->
            if (!env.cache.homeExpanded && shown >= HOME_SECTIONS_AT_FIRST) { held = true; return@forEach }
            when (section) {
                HomeSection.SHORTCUTS -> if (!isNew) {
                    shown++
                    header("music", "Your music", "Library") { env.cache.libraryTab = -1; env.nav.select(Tab.LIBRARY) }
                    item("shortcuts") { PosterRow(buildShortcuts(env, recent, playlists, saved, account.playlists, account.albums, liked, cfg.shortcutCount + 4)) }
                }
                HomeSection.RECENT -> if (recent.isNotEmpty()) {
                    shown++
                    val list = recent.take(cfg.recentCount)
                    header("recent", "Recently played", "See all") { env.nav.push(Screen.History) }
                    if (cfg.recentAsList || cfg.cardLayout == CardLayout.LIST) {
                        items(list.take(6), key = { "r" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(list, list.indexOf(t)) }, env.actions, isPlayingNow = env.player.isPlaying) }
                    } else item("recent-row") {
                        TrackShelf(list, cardWidth, cfg.cardLayout) { i -> env.play(list, i) }
                    }
                }
                HomeSection.QUICK_PICKS -> {
                    val picks = feed?.quickPicks.orEmpty().take(cfg.quickPicksCount)
                    if (picks.isNotEmpty() || (feedLoading && recent.isNotEmpty())) {
                        shown++
                        item("qp-h") {
                            Spacer(Modifier.height(18.dp))
                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Quick picks", style = ReGxType.heading, color = c.text)
                                    Text(feed?.seedTitle?.let { "Based on $it" } ?: "Based on your listening", style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (picks.isNotEmpty()) TintButton("Play all", Icons.Rounded.PlayArrow) { env.play(picks, 0) }
                            }
                            Spacer(Modifier.height(6.dp))
                        }
                        if (picks.isEmpty()) item("qp") { SkeletonRow(140.dp) }
                        else items(picks.take(6), key = { "qp" + it.id }) { t -> QuickPickRow(t) { env.play(picks, picks.indexOf(t)) } }
                    }
                }
                HomeSection.FOR_YOU -> if (account.signedIn) {
                    account.home.take(3).forEachIndexed { n, shelf ->
                        val usable = shelf.items.filter { it.videoId != null || it.toAlbum() != null }
                        if (usable.isEmpty()) return@forEachIndexed
                        shown++
                        val songs = usable.mapNotNull { it.toTrack() }
                        header("yt$n", shelf.title, if (songs.size == usable.size) "Play" else null) { env.play(songs, 0) }
                        item("yt$n-row") { ForYouShelf(usable, songs, cardWidth) }
                    }
                }
                HomeSection.MIXES -> {
                    val seeds = recent.filter { YouTubeParsing.videoId(it.streamUri) != null }.distinctBy { it.artist.lowercase() }.take(cfg.mixesCount)
                    if (seeds.isNotEmpty()) {
                        shown++
                        header("mixes", "Your mixes", null) {}
                        item("mixes-row") {
                            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                items(seeds, key = { "m" + it.id }) { seed -> MixCard(seed, cardWidth) }
                            }
                        }
                    }
                }
                HomeSection.TRENDING -> {
                    val trending = feed?.trending.orEmpty().take(cfg.trendingCount)
                    if (trending.isNotEmpty() || feedLoading) {
                        shown++
                        header("trend", "Trending now", if (trending.isNotEmpty()) "Play" else null) { env.play(trending, 0) }
                        item("trend-row") {
                            if (trending.isEmpty()) SkeletonRow(cardWidth) else TrackShelf(trending, cardWidth, cfg.cardLayout) { i -> env.play(trending, i) }
                        }
                    }
                }
                HomeSection.PLAYLISTS -> if (playlists.isNotEmpty()) {
                    shown++
                    header("pl", "Your playlists", "See all") { env.cache.libraryTab = 0; env.nav.select(Tab.LIBRARY) }
                    item("pl-row") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(playlists, key = { "p" + it.id }) { p -> AlbumCard(p.name, "${p.trackCount} songs", p.artworkUri, { env.nav.push(Screen.PlaylistPage(p.id)) }, cardWidth) }
                        }
                    }
                }
                HomeSection.SAVED_ALBUMS -> if (saved.isNotEmpty()) {
                    shown++
                    header("sa", "Saved albums", "See all") { env.cache.libraryTab = 1; env.nav.select(Tab.LIBRARY) }
                    item("sa-row") {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(saved, key = { "s" + it.id }) { a -> AlbumCard(a.title, a.artist, a.artworkUri, { env.nav.openAlbum(a) }, cardWidth) }
                        }
                    }
                }
            }
        }
        if (held || env.cache.homeExpanded) item("more") {
            Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
                TintButton(if (env.cache.homeExpanded) "Show less" else "Show more") { env.cache.homeExpanded = !env.cache.homeExpanded }
            }
        }
    }
}

/** How many Home sections show before "Show more". */
private const val HOME_SECTIONS_AT_FIRST = 5

private fun LazyListScope.header(key: String, title: String, action: String?, onAction: () -> Unit) {
    item("$key-h") {
        Spacer(Modifier.height(14.dp))
        SectionHeader(title, action, onAction)
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun HomeHeader() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        // The wordmark: "ReG" in the text colour, the "x" in the accent.
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append("ReG")
                withStyle(androidx.compose.ui.text.SpanStyle(color = c.accent)) { append("x") }
            },
            style = ReGxType.title.copy(fontWeight = FontWeight.ExtraBold), color = c.text, modifier = Modifier.weight(1f),
        )
        IconButton(onClick = { env.nav.select(Tab.SEARCH) }) { Icon(Icons.Rounded.Search, "Search", tint = c.text) }
        IconButton(onClick = { env.nav.push(Screen.Settings) }) { Icon(Icons.Outlined.Settings, "Settings", tint = c.text) }
    }
}

/**
 * The greeting card: time of day, a line about what you last played, and one big play button
 * that continues where you left off (the paused queue, or your recent songs).
 */
@Composable
private fun HomeHero(recent: List<Track>) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val cfg = ReGx.config.home
    val current = env.player.current
    val last = current ?: recent.firstOrNull()
    val shape = ReGxShapes.xl
    Box(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().height(120.dp).clip(shape)
            .background(Brush.linearGradient(listOf(lerp(c.accent, Color.Black, 0.35f), lerp(c.accent, Color.Black, 0.72f))))
            .border(1.dp, c.accent.copy(alpha = 0.35f), shape)
    ) {
        // The last song's cover, faded into the right side: the card is about your music.
        if (last?.artworkUri != null) Box(Modifier.align(Alignment.CenterEnd).fillMaxHeight().aspectRatio(1f)) {
            Artwork(last.artworkUri, last.title, Modifier.fillMaxSize(), androidx.compose.ui.graphics.RectangleShape, 120.dp)
            Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(lerp(c.accent, Color.Black, 0.5f), Color.Transparent))))
        }
        Row(Modifier.fillMaxSize().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (cfg.greeting) greeting() else "Welcome back", style = ReGxType.heading, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (last != null) "Continue with ${last.title}" else "Keep listening to what you love",
                    style = ReGxType.body14, color = Color.White.copy(alpha = 0.78f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(c.accent).tappable({
                    when {
                        current != null -> env.container.player.toggle()
                        recent.isNotEmpty() -> env.play(recent, 0)
                        else -> env.nav.select(Tab.SEARCH)
                    }
                }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(if (current != null && env.player.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (current != null && env.player.isPlaying) "Pause" else "Play", tint = c.onAccent, modifier = Modifier.size(28.dp))
            }
        }
    }
}

/** Poster cards: tall artwork with the title and a meta line over a dark fade. */
@Composable
private fun PosterRow(list: List<Shortcut>) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(list, key = { it.key }) { s -> PosterCard(s) }
    }
}

@Composable
private fun PosterCard(s: Shortcut) {
    val c = ReGx.colors
    val shape = ReGxShapes.lg
    Box(Modifier.width(128.dp).height(168.dp).clip(shape).background(c.surface).tappable(s.open)) {
        if (s.art != null) Artwork(s.art, s.title, Modifier.fillMaxSize(), androidx.compose.ui.graphics.RectangleShape, 168.dp)
        else Box(Modifier.fillMaxSize().background(if (s.solid) c.accent else c.accentSubtle), contentAlignment = Alignment.Center) {
            s.icon?.let { Icon(it, null, tint = if (s.solid) c.onAccent else c.accent, modifier = Modifier.size(44.dp)) }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.82f))))
        Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
            Text(s.title, style = ReGxType.label14.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (s.meta != null) Row(verticalAlignment = Alignment.CenterVertically) {
                s.metaIcon?.let { Icon(it, null, tint = if (s.solid) c.accent else Color.White.copy(alpha = 0.75f), modifier = Modifier.padding(end = 4.dp).size(13.dp)) }
                Text(s.meta, style = ReGxType.meta, color = Color.White.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A Quick picks row: cover, title, artist, and a button that adds the song to the queue. */
@Composable
private fun QuickPickRow(t: Track, onPlay: () -> Unit) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val playing = env.isPlaying(t)
    Row(
        Modifier.fillMaxWidth().tappable(onPlay).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box {
            Artwork(t.artworkUri, t.title, Modifier.size(56.dp), ReGxShapes.md, 56.dp)
            if (playing) Box(Modifier.matchParentSize().clip(ReGxShapes.md).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) { EqualizerBars(env.player.isPlaying, Color.White) }
        }
        Column(Modifier.weight(1f)) {
            Text(t.title, style = ReGxType.label14, color = if (playing) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.artist, style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { env.actions.onAddToQueue(t) }) {
            Box(Modifier.size(30.dp).clip(CircleShape).border(1.5.dp, c.textMuted, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Add, "Add ${t.title} to queue", tint = c.text, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** No connection: point at what still plays (downloads and phone music). */
@Composable
private fun OfflineCard() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val downloaded = env.downloads.values.filter { it.status == com.regx.playback.Downloads.Status.DONE }.map { it.track }
    Column(
        Modifier.padding(16.dp).fillMaxWidth().clip(ReGxShapes.lg).background(c.surface).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.CloudOff, null, tint = c.accent, modifier = Modifier.size(20.dp))
            Text("You're offline", style = ReGxType.heading, color = c.text)
        }
        Text(
            if (downloaded.isNotEmpty()) "Your ${downloaded.size} downloaded songs and the music on this phone still play."
            else "Downloaded songs and the music on this phone play without a connection.",
            style = ReGxType.body14, color = c.textMuted,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (downloaded.isNotEmpty()) TintButton("Play downloads") { env.play(downloaded, 0, shuffle = true) }
            TintButton("Phone music") { env.cache.libraryTab = 3; env.nav.select(Tab.LIBRARY) }
        }
    }
}

@Composable
private fun Welcome() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    Column(
        Modifier.padding(16.dp).fillMaxWidth().clip(ReGxShapes.lg)
            .background(c.surface)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Welcome to ReGx", style = ReGxType.heading, color = c.text)
        Text("Search YouTube Music to start. Your history, likes, mixes and playlists build up here.", style = ReGxType.body14, color = c.textMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TintButton("Search") { env.nav.select(Tab.SEARCH) }
            TintButton("Make it yours") { env.nav.push(Screen.Studio) }
        }
    }
}

/**
 * The shortcut grid: your online library. Liked songs, then your YouTube Music playlists, your
 * ReGx playlists, saved albums and your YouTube Music albums. Only when that leaves room (signed
 * out, small library) do mixes of artists you play fill in. Recently played albums, channels and
 * phone folders are not shortcuts any more; they are in Recently played.
 */
private fun buildShortcuts(
    env: com.regx.ui.ScreenEnv,
    recent: List<Track>,
    playlists: List<com.regx.model.Playlist>,
    saved: List<Album>,
    ytPlaylists: List<Album>,
    ytAlbums: List<Album>,
    liked: List<Track>,
    count: Int,
): List<Shortcut> = buildList {
    add(Shortcut("liked", "Liked Songs", liked.firstOrNull()?.artworkUri, solid = true, icon = Icons.Rounded.Favorite,
        meta = "${liked.size} songs", metaIcon = Icons.Rounded.Favorite) { env.nav.push(Screen.Liked) })
    ytPlaylists.filterNot { it.id.endsWith("list=LM") || it.id.endsWith("list=SE") }.forEach { a ->
        add(Shortcut("y${a.id}", a.title, a.artworkUri, meta = "YouTube Music", metaIcon = Icons.Rounded.MusicNote) { env.nav.openAlbum(a) })
    }
    playlists.forEach { p -> add(Shortcut("p${p.id}", p.name, p.artworkUri, meta = "${p.trackCount} songs", metaIcon = Icons.Rounded.MusicNote) { env.nav.push(Screen.PlaylistPage(p.id)) }) }
    saved.filter { it.source == Source.YOUTUBE }.forEach { a -> add(Shortcut("a${a.id}", a.title, a.artworkUri, meta = a.artist) { env.nav.openAlbum(a) }) }
    ytAlbums.forEach { a -> add(Shortcut("ya${a.id}", a.title, a.artworkUri, meta = a.artist) { env.nav.openAlbum(a) }) }
    recent.filter { it.source == Source.YOUTUBE }.distinctBy { it.artist.lowercase() }.forEach { t ->
        val id = YouTubeParsing.videoId(t.streamUri) ?: return@forEach
        add(Shortcut("mx$id", "${t.artist} Mix", t.artworkUri, meta = "Mix", metaIcon = Icons.Rounded.PlayArrow) { env.nav.push(Screen.AlbumPage(Source.YOUTUBE, YouTubeParsing.mixUrl(id), "${t.artist} Mix")) })
    }
}.distinctBy { it.key }.take(count)

@Composable
private fun Shortcuts(list: List<Shortcut>) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        list.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { s -> QuickTile(s.title, s.art, s.open, Modifier.weight(1f), solid = s.solid, icon = s.icon) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** A horizontal shelf of song cards; tapping one plays the shelf from there. */
@Composable
private fun TrackShelf(tracks: List<Track>, width: Dp, layout: CardLayout, onPlay: (Int) -> Unit) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(tracks.size, key = { tracks[it].id + "@" + it }) { i ->
            val t = tracks[i]
            val playing = env.isPlaying(t)
            AlbumCard(
                t.title, if (layout == CardLayout.COMPACT) "" else t.artist, t.artworkUri, { onPlay(i) }, width,
                overlay = if (playing) ({ PlayingBadge() }) else null,
            )
        }
    }
}

/** A YouTube Music home shelf: songs play the shelf's songs from there; albums and playlists open. */
@Composable
private fun ForYouShelf(items: List<com.regx.source.youtube.InnerTubeParser.Item>, songs: List<Track>, width: Dp) {
    val env = LocalScreenEnv.current
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(items.size, key = { "${items[it].videoId ?: items[it].browseId}@$it" }) { i ->
            val item = items[i]
            val track = item.toTrack()
            val album = item.toAlbum()
            AlbumCard(
                item.title, item.artist ?: item.subtitle.orEmpty(), item.thumbnail,
                {
                    if (track != null) env.play(songs, songs.indexOfFirst { it.id == track.id }.coerceAtLeast(0))
                    else if (album != null) env.nav.openAlbum(album)
                },
                width,
                overlay = if (track != null && env.isPlaying(track)) ({ PlayingBadge() }) else null,
            )
        }
    }
}

@Composable
private fun BoxScope.PlayingBadge() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(30.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
        EqualizerBars(env.player.isPlaying, c.onAccent, Modifier.size(12.dp))
    }
}

@Composable
private fun SkeletonRow(width: Dp) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), userScrollEnabled = false) {
        items(4) { SkeletonCard(width) }
    }
}

/** YouTube Music-style quick picks: pages of four compact rows, scrolling sideways. */
@Composable
private fun QuickPicks(picks: List<Track>) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    // Pages of four rows that snap into place: covers line up with the section title (16 dp,
    // rows have 8 dp of their own padding) and 40 dp of the next page peeks in as a hint.
    val pageWidth = (LocalConfiguration.current.screenWidthDp - 48).dp
    if (picks.isEmpty()) { SkeletonRow(140.dp); return }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val snap = androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior(
        listState, androidx.compose.foundation.gestures.snapping.SnapPosition.Start,
    )
    LazyRow(state = listState, flingBehavior = snap, contentPadding = PaddingValues(start = 8.dp, end = 40.dp)) {
        items(picks.chunked(4), key = { it.first().id }) { page ->
            Column(Modifier.width(pageWidth)) {
                page.forEach { t ->
                    val playing = env.isPlaying(t)
                    Row(
                        Modifier.fillMaxWidth().clip(ReGxShapes.md).tappable({ env.play(picks, picks.indexOf(t)) }).padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box {
                            Artwork(t.artworkUri, t.title, Modifier.size(52.dp), size = 52.dp)
                            if (playing) Box(Modifier.matchParentSize().clip(ReGxShapes.sm).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) { EqualizerBars(env.player.isPlaying, Color.White) }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = ReGxType.label14, color = if (playing) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/** A "ReGx Mix" card: the seed's cover under a gradient in its own colours, opening its radio. */
@Composable
private fun MixCard(seed: Track, width: Dp) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val palette = rememberArtworkPalette(seed.artworkUri)
    val tone = palette?.deep ?: c.accentSubtle
    val id = YouTubeParsing.videoId(seed.streamUri) ?: return
    val open = { env.nav.push(Screen.AlbumPage(Source.YOUTUBE, YouTubeParsing.mixUrl(id), "${seed.artist} Mix")) }
    Column(Modifier.width(width).tappable(open), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(width).clip(ReGxShapes.md)) {
            Artwork(seed.artworkUri, seed.title, Modifier.fillMaxSize(), size = width)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to tone.copy(alpha = 0.95f))))
            Text(seed.artist, style = ReGxType.subhead, color = Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, end = 44.dp, bottom = 10.dp))
            Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(32.dp).clip(CircleShape).background(c.accent).tappable({ env.container.player.startRadio(seed) }), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, "Play mix", tint = c.onAccent, modifier = Modifier.size(20.dp))
            }
        }
        Column {
            Text("${seed.artist} Mix", style = ReGxType.label13.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Radio from ${seed.title}", style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
