package com.regx.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateContentSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.regx.source.youtube.InnerTube
import com.regx.source.youtube.InnerTubeParser
import com.regx.source.youtube.YouTubeParsing
import com.regx.ui.Load
import com.regx.ui.LocalScreenEnv
import com.regx.ui.Screen
import com.regx.ui.components.AlbumCard
import com.regx.ui.components.EmptyState
import com.regx.ui.components.PlayCircle
import com.regx.ui.components.SectionHeader
import com.regx.ui.components.TrackRow
import com.regx.ui.rememberLoad
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType

/**
 * A YouTube Music artist: big photo header, Play / Shuffle / Radio, top songs, then the artist's
 * shelves (albums, singles, videos, playlists) and "Fans might also like". Opened by name (found
 * through a search) or by id.
 */
@Composable
fun ArtistScreen(page: Screen.Artist) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    var retry by remember { mutableIntStateOf(0) }
    val state by rememberLoad(page.name, page.browseId, retry) {
        val tube = env.container.account.innerTube
        val id = page.browseId ?: tube.findArtist(page.name) ?: throw java.io.IOException("Couldn't find “${page.name}” on YouTube Music")
        tube.artist(id)
    }

    when (val s = state) {
        Load.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(30.dp)) }
        is Load.Err -> Column(Modifier.fillMaxSize().padding(env.contentPadding)) {
            IconButton(onClick = { env.nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.text) }
            EmptyState("Couldn't open this artist", s.message, "Retry" to { retry++ })
        }
        is Load.Ok -> ArtistContent(s.value)
    }
}

@Composable
private fun ArtistContent(a: InnerTube.ArtistPage) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    // Top songs first, then the rest in YouTube Music's order.
    val top = a.shelves.firstOrNull { sh -> sh.items.count { it.videoId != null } >= 2 && sh.title.contains("song", ignoreCase = true) }
    val topTracks = top?.items?.mapNotNull { it.toTrack() }.orEmpty()
    val others = a.shelves.filter { it !== top }
    val allSongs = (topTracks + others.flatMap { sh -> sh.items.mapNotNull { it.toTrack() } }).distinctBy { it.id }
    val playingHere = env.player.current?.id in topTracks.map { it.id }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = env.contentPadding.calculateBottomPadding())) {
            item {
                Box(Modifier.fillMaxWidth().aspectRatio(1.15f)) {
                    AsyncImage(
                        model = YouTubeParsing.sized(a.thumbnail, 1080), contentDescription = a.name, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().background(c.surface),
                    )
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to c.bg)))
                    Text(
                        a.name, style = ReGxType.display, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val seed = topTracks.firstOrNull() ?: allSongs.firstOrNull()
                    if (seed != null) IconButton(onClick = { env.container.player.startRadio(seed); env.toast("Starting ${a.name} radio") }) {
                        Icon(Icons.Rounded.Radio, "Artist radio", tint = c.textMuted, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    if (allSongs.isNotEmpty()) {
                        IconButton(onClick = { env.play(allSongs, 0, shuffle = true) }) { Icon(Icons.Rounded.Shuffle, "Shuffle", tint = c.textMuted, modifier = Modifier.size(26.dp)) }
                        Spacer(Modifier.width(4.dp))
                        PlayCircle(playingHere && env.player.isPlaying, { if (playingHere) env.container.player.toggle() else env.play(topTracks.ifEmpty { allSongs }, 0) })
                    }
                }
            }
            if (topTracks.isNotEmpty()) {
                item { SectionHeader(top!!.title) }
                items(topTracks.size, key = { "t" + topTracks[it].id }) { i ->
                    val t = topTracks[i]
                    TrackRow(t, env.isPlaying(t), { env.play(topTracks, i) }, env.actions, index = i + 1, isPlayingNow = env.player.isPlaying)
                }
            }
            others.forEach { shelf ->
                item("h" + shelf.title) { Spacer(Modifier.height(16.dp)); SectionHeader(shelf.title); Spacer(Modifier.height(6.dp)) }
                item("r" + shelf.title) { ShelfRow(shelf) }
            }
            a.description?.takeIf { it.isNotBlank() }?.let { desc ->
                item {
                    var open by remember { mutableStateOf(false) }
                    Column(Modifier.padding(16.dp).fillMaxWidth().animateContentSize().clickable { open = !open }) {
                        Text("About", style = ReGxType.heading, color = c.text, modifier = Modifier.padding(bottom = 6.dp))
                        Text(desc, style = ReGxType.body14, color = c.textMuted, maxLines = if (open) 40 else 4, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        IconButton(onClick = { env.nav.back() }, modifier = Modifier.statusBarsPadding().padding(4.dp).size(44.dp).background(Color.Black.copy(alpha = 0.35f), CircleShape)) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White)
        }
    }
}

/** One shelf: songs play the shelf from there, albums and playlists open, artists open their page. */
@Composable
private fun ShelfRow(shelf: InnerTubeParser.Shelf) {
    val env = LocalScreenEnv.current
    val songs = shelf.items.mapNotNull { it.toTrack() }
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(shelf.items, key = { (it.videoId ?: it.browseId ?: it.title) + shelf.title }) { item ->
            when {
                item.kind == InnerTubeParser.Kind.ARTIST -> AlbumCard(item.title, "Artist", item.thumbnail, { env.nav.push(Screen.Artist(item.title, item.browseId)) }, 132.dp, CircleShape)
                item.videoId != null -> {
                    val t = item.toTrack()!!
                    AlbumCard(item.title, item.subtitle.orEmpty(), item.thumbnail, { env.play(songs, songs.indexOfFirst { it.id == t.id }.coerceAtLeast(0)) }, 140.dp)
                }
                else -> item.toAlbum()?.let { album -> AlbumCard(item.title, item.subtitle.orEmpty(), item.thumbnail, { env.nav.openAlbum(album) }, 140.dp) }
            }
        }
    }
}
