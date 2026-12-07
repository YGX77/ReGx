package com.regx.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regx.model.AlbumDetail
import com.regx.model.Track
import com.regx.model.formatDuration
import com.regx.ui.Load
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.color.rememberArtworkPalette
import com.regx.ui.components.Artwork
import com.regx.ui.components.EmptyState
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.Mosaic
import com.regx.ui.components.PlayCircle
import com.regx.ui.components.TrackRow
import com.regx.ui.rememberLoad
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch

/** A menu entry for the header's ⋯ button. */
data class HeaderAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/**
 * Album/playlist page shell: a header with a gradient in the cover's colour, a big centred cover,
 * title, details and the action row (heart, ⋯, shuffle, play); a top bar fades in as you scroll.
 */
@Composable
fun CollectionPage(
    title: String,
    subtitle: String,
    meta: String,
    cover: @Composable (Modifier) -> Unit,
    artForColor: String?,
    tracks: List<Track>,
    saved: Boolean?,
    onToggleSave: () -> Unit,
    menu: List<HeaderAction>,
    listState: LazyListState = rememberLazyListState(),
    body: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val palette = rememberArtworkPalette(artForColor)
    val tone = com.regx.ui.theme.backdropTone(if (ReGx.config.appearance.dynamicColors) palette?.dominant ?: c.accent else c.accent, c.isDark)
    val playingHere = tracks.any { env.isPlaying(it) }
    val barAlpha by remember { derivedStateOf { if (listState.firstVisibleItemIndex > 0) 1f else (listState.firstVisibleItemScrollOffset / 600f).coerceIn(0f, 1f) } }
    var menuOpen by remember { mutableStateOf(false) }
    val topPad = env.contentPadding.calculateTopPadding()

    Box(Modifier.fillMaxSize()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = env.contentPadding.calculateBottomPadding())) {
            item {
                Column(
                    Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to tone.copy(alpha = 0.75f), 0.65f to tone.copy(alpha = 0.18f), 1f to Color.Transparent))
                        .padding(top = topPad + 56.dp, start = 16.dp, end = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    cover(Modifier.size(232.dp).shadow(24.dp, ReGxShapes.md))
                    Spacer(Modifier.height(20.dp))
                    Text(title, style = ReGxType.display, color = c.text, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text(subtitle, style = ReGxType.label14, color = c.text, modifier = Modifier.fillMaxWidth(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    MonoLabel(meta, Modifier.fillMaxWidth().padding(top = 2.dp))
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (saved != null) IconButton(onClick = onToggleSave) {
                            Icon(if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (saved) "Remove from library" else "Save to library", tint = if (saved) c.accent else c.textMuted, modifier = Modifier.size(28.dp))
                        }
                        DownloadAllButton(tracks)
                        if (menu.isNotEmpty()) Box {
                            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreHoriz, "More", tint = c.textMuted, modifier = Modifier.size(28.dp)) }
                            DropdownMenu(menuOpen, { menuOpen = false }, shape = ReGxShapes.md, containerColor = c.surfaceStrong) {
                                menu.forEach { a ->
                                    DropdownMenuItem({ Text(a.label, style = ReGxType.label14, color = c.text) }, { menuOpen = false; a.onClick() }, leadingIcon = { Icon(a.icon, null, tint = c.textMuted) })
                                }
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        if (tracks.isNotEmpty()) {
                            IconButton(onClick = { env.play(tracks, 0, shuffle = true) }) { Icon(Icons.Rounded.Shuffle, "Shuffle", tint = c.textMuted, modifier = Modifier.size(26.dp)) }
                            Spacer(Modifier.size(4.dp))
                            PlayCircle(playingHere && env.player.isPlaying, { if (playingHere) env.container.player.toggle() else env.play(tracks, 0) })
                        }
                    }
                }
            }
            body()
        }
        // Top bar: back always; title and colour fade in on scroll.
        Box(Modifier.fillMaxWidth().background(c.bg.copy(alpha = barAlpha)).padding(top = topPad)) {
            Box(Modifier.matchParentSize().background(tone.copy(alpha = 0.35f * barAlpha)))
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { env.nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.text) }
                Text(title, style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f).graphicsLayer { alpha = barAlpha }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Spotify-style download toggle for a whole list: an arrow when nothing is saved, a ring while
 * downloading, a filled accent badge when every song is on the phone (tap again to remove them).
 */
@Composable
private fun DownloadAllButton(tracks: List<Track>) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val dl = env.container.downloads
    val wanted = tracks.filter(dl::canDownload)
    if (wanted.isEmpty()) return
    val states = wanted.map { env.downloads[it.id] }
    val done = states.count { it?.status == com.regx.playback.Downloads.Status.DONE }
    val active = states.count { it?.status == com.regx.playback.Downloads.Status.DOWNLOADING || it?.status == com.regx.playback.Downloads.Status.QUEUED }
    var confirm by remember { mutableStateOf(false) }
    IconButton(onClick = {
        when {
            done == wanted.size -> confirm = true
            active > 0 -> env.toast("Downloading ${done + 1} of ${wanted.size}…")
            else -> { dl.download(wanted); env.toast("Downloading ${wanted.size - done} songs") }
        }
    }) {
        when {
            done == wanted.size -> Icon(Icons.Rounded.DownloadForOffline, "Remove downloads", tint = c.accent, modifier = Modifier.size(28.dp))
            active > 0 -> Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { done / wanted.size.toFloat() }, color = c.accent, trackColor = c.border, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
                Icon(Icons.Rounded.Download, null, tint = c.accent, modifier = Modifier.size(14.dp))
            }
            else -> Icon(Icons.Rounded.Download, "Download", tint = c.textMuted, modifier = Modifier.size(28.dp))
        }
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        containerColor = c.surfaceStrong,
        title = { Text("Remove downloads?", style = ReGxType.label14, color = c.text) },
        text = { Text("These ${wanted.size} songs will no longer play offline. You can download them again any time.", style = ReGxType.body14, color = c.textMuted) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { confirm = false; wanted.forEach(dl::remove); env.toast("Downloads removed") }) { Text("Remove", color = c.accent) } },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text("Cancel", color = c.textMuted) } },
    )
}

@Composable
fun AlbumScreen(page: Screen.AlbumPage) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    var retry by remember { mutableIntStateOf(0) }
    val savedIds by env.container.library.savedAlbumIds.collectAsState(emptySet())
    val state by rememberLoad(page.id, retry) { env.container.collection(page.id) }

    when (val s = state) {
        Load.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(30.dp)) }
        is Load.Err -> Column(Modifier.fillMaxSize().padding(env.contentPadding)) {
            IconButton(onClick = { env.nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.text) }
            EmptyState("Couldn't open this", s.message, "Retry" to { retry++ })
        }
        is Load.Ok -> {
            val d: AlbumDetail = s.value
            val saved = d.album.id in savedIds
            val title = page.title?.takeIf { it.endsWith(" Mix") } ?: d.album.title
            val isAlbum = d.tracks.isNotEmpty() && d.album.title.isNotBlank() && !d.album.id.contains("list=RD")
            CollectionPage(
                title = title,
                subtitle = d.album.artist,
                meta = listOfNotNull(if (d.album.id.contains("list=RD")) "Mix" else "Playlist", "${d.tracks.size} songs", formatDuration(d.tracks.sumOf { it.durationMs })).joinToString(" · "),
                cover = { m -> Artwork(d.album.artworkUri ?: d.tracks.firstOrNull()?.artworkUri, title, m, ReGxShapes.md, 232.dp) },
                artForColor = d.album.artworkUri ?: d.tracks.firstOrNull()?.artworkUri,
                tracks = d.tracks,
                saved = saved,
                onToggleSave = { scope.launch { env.container.library.setAlbumSaved(d.album.copy(title = title), !saved); env.toast(if (saved) "Removed from Library" else "Saved to Library") } },
                menu = listOfNotNull(
                    d.tracks.firstOrNull()?.let { first -> HeaderAction("Start radio", Icons.Rounded.Radio) { env.container.player.startRadio(first) } },
                    HeaderAction("Add all to queue", Icons.AutoMirrored.Rounded.PlaylistAdd) { d.tracks.forEach { env.container.player.addToQueue(it) } },
                ),
            ) {
                d.description?.takeIf { it.isNotBlank() }?.let { desc ->
                    item {
                        var open by remember { mutableStateOf(false) }
                        Text(desc, style = ReGxType.body14, color = c.textMuted, maxLines = if (open) 30 else 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp).animateContentSize().clickable { open = !open })
                    }
                }
                if (d.tracks.isEmpty()) item { EmptyState("Nothing playable here", "This list has no songs ReGx can play.") }
                itemsIndexed(d.tracks, key = { i, t -> "$i/${t.id}" }) { i, t ->
                    TrackRow(t, env.isPlaying(t), { env.play(d.tracks, i) }, env.actions.copy(onGoToAlbum = null), index = if (isAlbum) i + 1 else null, showArt = !isAlbum, isPlayingNow = env.player.isPlaying)
                }
            }
        }
    }
}

sealed interface TrackListKind {
    data object Liked : TrackListKind
    data object History : TrackListKind
    data class Playlist(val id: Long) : TrackListKind
}

/** Liked songs, history and your own playlists, in the same page shell. */
@Composable
fun TrackListScreen(kind: TrackListKind) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val lib = env.container.library
    val scope = rememberCoroutineScope()
    val tracks by remember(kind) {
        when (kind) {
            TrackListKind.Liked -> lib.liked
            TrackListKind.History -> lib.recent(100)
            is TrackListKind.Playlist -> lib.playlistTracks(kind.id)
        }
    }.collectAsState(null)
    val title by produceState(
        when (kind) { TrackListKind.Liked -> "Liked Songs"; TrackListKind.History -> "History"; is TrackListKind.Playlist -> "" }, kind,
    ) { if (kind is TrackListKind.Playlist) value = lib.playlistName(kind.id) ?: "Playlist" }
    var rename by remember { mutableStateOf(false) }
    val list: List<Track> = tracks.orEmpty()
    val actions = if (kind is TrackListKind.Playlist) env.actions.copy(onRemove = { t -> scope.launch { lib.removeFromPlaylist(kind.id, t.id) } }) else env.actions

    CollectionPage(
        title = title,
        subtitle = when (kind) { TrackListKind.Liked -> "Your favourites"; TrackListKind.History -> "Recently played"; is TrackListKind.Playlist -> "Your playlist" },
        meta = "${list.size} songs · ${formatDuration(list.sumOf { it.durationMs })}",
        cover = { m ->
            when (kind) {
                TrackListKind.Liked -> Artwork(null, title, m, ReGxShapes.md, 232.dp, solid = true, icon = Icons.Rounded.Favorite)
                TrackListKind.History -> Artwork(null, title, m, ReGxShapes.md, 232.dp, solid = true, icon = Icons.Rounded.History)
                is TrackListKind.Playlist -> Mosaic(list.map { it.artworkUri }, title, m, ReGxShapes.md, 232.dp)
            }
        },
        artForColor = if (kind is TrackListKind.Playlist) list.firstOrNull()?.artworkUri else null,
        tracks = list,
        saved = null,
        onToggleSave = {},
        menu = if (kind is TrackListKind.Playlist) listOf(
            HeaderAction("Rename", Icons.Rounded.Edit) { rename = true },
            HeaderAction("Delete playlist", Icons.Rounded.Delete) { scope.launch { lib.deletePlaylist(kind.id); env.nav.back(); env.toast("Playlist deleted") } },
        ) else emptyList(),
    ) {
        if (tracks != null && list.isEmpty()) item {
            EmptyState(
                when (kind) { TrackListKind.Liked -> "No liked songs yet"; TrackListKind.History -> "Nothing played yet"; is TrackListKind.Playlist -> "This playlist is empty" },
                when (kind) { TrackListKind.Liked -> "Tap the heart in the player, or long-press a song."; TrackListKind.History -> null; is TrackListKind.Playlist -> "Long-press any song and choose “Add to playlist”." },
            )
        }
        itemsIndexed(list, key = { i, t -> "$i/${t.id}" }) { i, t -> TrackRow(t, env.isPlaying(t), { env.play(list, i) }, actions, isPlayingNow = env.player.isPlaying) }
    }

    if (rename && kind is TrackListKind.Playlist) NewPlaylistDialog(onDismiss = { rename = false }, initial = title, confirm = "Rename") { name ->
        rename = false; scope.launch { lib.renamePlaylist(kind.id, name) }
    }
}

