package com.regx.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regx.model.AlbumDetail
import com.regx.model.Source
import com.regx.model.Track
import com.regx.model.formatDuration
import com.regx.ui.Load
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.components.Artwork
import com.regx.ui.components.EmptyState
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.PrimaryButton
import com.regx.ui.components.SecondaryButton
import com.regx.ui.components.TopBar
import com.regx.ui.components.TrackRow
import com.regx.ui.rememberLoad
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun AlbumScreen(page: Screen.AlbumPage) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    var retry by remember { mutableIntStateOf(0) }
    val savedIds by env.container.library.savedAlbumIds.collectAsState(emptySet())
    val state by rememberLoad(page.id, retry) {
        when (page.source) {
            Source.ARCHIVE -> env.container.archive.item(page.id, env.container.settings.settings.first().quality)
            Source.LOCAL -> env.container.local.album(page.id)
            Source.YOUTUBE -> env.container.youtube.playlist(page.id)
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { TopBar(when (page.source) { Source.ARCHIVE -> "Archive item"; Source.YOUTUBE -> "YouTube Music"; Source.LOCAL -> "Album" }, onBack = { env.nav.back() }) }
        when (val s = state) {
            Load.Loading -> item { Box(Modifier.fillMaxWidth().padding(64.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp)) } }
            is Load.Err -> item { EmptyState("Couldn't open this item", s.message, "Retry" to { retry++ }) }
            is Load.Ok -> {
                val d: AlbumDetail = s.value
                val saved = d.album.id in savedIds
                item {
                    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Artwork(d.album.artworkUri, d.album.title, Modifier.fillMaxWidth().aspectRatio(if (page.source == Source.ARCHIVE) 1.45f else 1f), shape = ReGxShapes.lg)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(d.album.title, style = ReGxType.title, color = c.text)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(d.album.artist, style = ReGxType.label14, color = c.accent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                MonoLabel(listOfNotNull(d.album.year, "${d.tracks.size} tracks", formatDuration(d.tracks.sumOf { it.durationMs })).joinToString(" · "))
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrimaryButton("Play", Icons.Rounded.PlayArrow, { env.play(d.tracks, 0) })
                            SecondaryButton("Shuffle", Icons.Rounded.Shuffle, { env.play(d.tracks, 0, shuffle = true) })
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { scope.launch { env.container.library.setAlbumSaved(d.album, !saved); env.toast(if (saved) "Removed from Library" else "Saved to Library") } }) {
                                Icon(if (saved) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Save", tint = c.accent)
                            }
                            IconButton(onClick = { env.actions.onAddToPlaylist(d.tracks.firstOrNull() ?: return@IconButton) }) {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", tint = c.textMuted)
                            }
                        }
                        d.description?.takeIf { it.isNotBlank() }?.let { desc ->
                            var open by remember { mutableStateOf(false) }
                            Text(desc, style = ReGxType.body14, color = c.textMuted, maxLines = if (open) 30 else 2, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.animateContentSize().clickable { open = !open })
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
                if (d.tracks.isEmpty()) item { EmptyState("No playable audio", "This item has no audio files ReGx can stream.") }
                itemsIndexed(d.tracks, key = { _, t -> t.id }) { i, t ->
                    TrackRow(t, env.isPlaying(t), { env.play(d.tracks, i) }, env.actions.copy(onGoToAlbum = null), index = t.trackNumber ?: (i + 1), showArt = false)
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

/** Liked songs, history and user playlists. */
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
        when (kind) { TrackListKind.Liked -> "Liked songs"; TrackListKind.History -> "History"; is TrackListKind.Playlist -> "" }, kind,
    ) { if (kind is TrackListKind.Playlist) value = lib.playlistName(kind.id) ?: "Playlist" }
    var menu by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf(false) }

    val actions = if (kind is TrackListKind.Playlist) env.actions.copy(onRemove = { t -> scope.launch { lib.removeFromPlaylist(kind.id, t.id) } }) else env.actions
    val list: List<Track> = tracks.orEmpty()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item {
            TopBar(title, onBack = { env.nav.back() }) {
                if (kind is TrackListKind.Playlist) Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = c.text) }
                    DropdownMenu(menu, { menu = false }, shape = ReGxShapes.md, containerColor = c.surface) {
                        DropdownMenuItem({ Text("Rename", style = ReGxType.label14, color = c.text) }, { menu = false; rename = true }, leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Delete playlist", style = ReGxType.label14, color = c.text) }, {
                            menu = false; scope.launch { lib.deletePlaylist(kind.id); env.nav.back(); env.toast("Playlist deleted") }
                        }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = c.textMuted) })
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = ReGxType.title, color = c.text)
                MonoLabel("${list.size} songs · ${formatDuration(list.sumOf { it.durationMs })}")
                if (list.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton("Play", Icons.Rounded.PlayArrow, { env.play(list, 0) })
                    SecondaryButton("Shuffle", Icons.Rounded.Shuffle, { env.play(list, 0, shuffle = true) })
                }
            }
        }
        if (tracks != null && list.isEmpty()) item {
            EmptyState(
                when (kind) { TrackListKind.Liked -> "No liked songs yet"; TrackListKind.History -> "Nothing played yet"; is TrackListKind.Playlist -> "This playlist is empty" },
                when (kind) { TrackListKind.Liked -> "Tap the heart in the player, or long-press a song."; TrackListKind.History -> null; is TrackListKind.Playlist -> "Long-press any song and choose “Add to playlist”." },
            )
        }
        itemsIndexed(list, key = { i, t -> "$i/${t.id}" }) { i, t -> TrackRow(t, env.isPlaying(t), { env.play(list, i) }, actions) }
    }

    if (rename && kind is TrackListKind.Playlist) NewPlaylistDialog(onDismiss = { rename = false }, initial = title, confirm = "Rename") { name ->
        rename = false; scope.launch { lib.renamePlaylist(kind.id, name) }
    }
}
