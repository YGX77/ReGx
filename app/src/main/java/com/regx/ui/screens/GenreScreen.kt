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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Nightlife
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.regx.ui.Load
import com.regx.ui.LocalScreenEnv
import com.regx.ui.components.AlbumCard
import com.regx.ui.components.EmptyState
import com.regx.ui.components.PlayCircle
import com.regx.ui.components.SectionHeader
import com.regx.ui.components.TopBar
import com.regx.ui.components.TrackRow
import com.regx.ui.components.tappable
import com.regx.ui.rememberLoad
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/** A Browse-all tile: name, the YouTube Music search behind it, two gradient colours and a glyph. */
enum class Genre(val title: String, val query: String, val from: Long, val to: Long, val icon: ImageVector) {
    CHILL("Chill", "chill", 0xFF3E8E8A, 0xFF1F3F5B, Icons.Rounded.Spa),
    WORKOUT("Workout", "workout", 0xFFE8505B, 0xFF8A1E3C, Icons.Rounded.FitnessCenter),
    FOCUS("Focus", "focus music", 0xFF5A63D8, 0xFF2A2F6E, Icons.Rounded.Headphones),
    PARTY("Party", "party hits", 0xFFE3368D, 0xFF6A1B9A, Icons.Rounded.Celebration),
    POP("Pop", "pop hits", 0xFFF08A5D, 0xFFB83B5E, Icons.Rounded.Star),
    HIPHOP("Hip-hop", "hip hop", 0xFF9B6B3D, 0xFF3D2817, Icons.Rounded.LocalFireDepartment),
    ROCK("Rock", "rock classics", 0xFFB23A48, 0xFF2E0F14, Icons.Rounded.GraphicEq),
    ELECTRONIC("Electronic", "electronic dance", 0xFF00B4D8, 0xFF3A0CA3, Icons.Rounded.Nightlife),
    JAZZ("Jazz", "jazz", 0xFFC9A227, 0xFF5C4410, Icons.Rounded.Piano),
    AFRO("Afrobeats", "afrobeats", 0xFF2A9D8F, 0xFF264653, Icons.Rounded.Public),
    ARABIC("Arabic", "arabic music", 0xFFB5838D, 0xFF4A2C3A, Icons.Rounded.MusicNote),
    ANIME("Anime", "anime openings", 0xFFFF6B9A, 0xFF5B2A86, Icons.Rounded.AutoAwesome),
    LOFI("Lo-fi", "lofi beats", 0xFF7F7FD5, 0xFF3B3B6D, Icons.Rounded.Bedtime),
    CLASSICAL("Classical", "classical music", 0xFF8D99AE, 0xFF2B2D42, Icons.Rounded.SelfImprovement),
}

/** The genre's single colour (between its two old gradient stops, so text stays white-readable). */
val Genre.color: Color get() = lerp(Color(from), Color(to), 0.45f)

/** Browse-all tile: one flat colour, title top-left, a small icon bottom-right. */
@Composable
fun GenreTile(g: Genre, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.height(88.dp).clip(ReGxShapes.md).background(g.color).tappable(onClick)) {
        Text(g.title, style = ReGxType.label14.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = Color.White, modifier = Modifier.padding(14.dp))
        Icon(g.icon, null, tint = Color.White.copy(alpha = 0.55f), modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).size(26.dp))
    }
}

/** A genre page: gradient header, popular playlists, and songs you can play straight away. */
@Composable
fun GenreScreen(g: Genre) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    var retry by remember { mutableIntStateOf(0) }
    val state by rememberLoad(g, retry) {
        coroutineScope {
            val pl = async { runCatching { env.container.youtube.searchPlaylists("${g.query} playlist") }.getOrDefault(emptyList()) }
            val songs = async { env.container.youtube.searchSongs(g.query) }
            pl.await() to songs.await()
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = env.contentPadding.calculateBottomPadding())) {
        item {
            Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(g.color, g.color.copy(alpha = 0.5f), Color.Transparent)))) {
                Column(Modifier.padding(top = env.contentPadding.calculateTopPadding())) {
                    TopBar("", onBack = { env.nav.back() })
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(g.title, style = ReGxType.display, color = Color.White, modifier = Modifier.weight(1f))
                        val songs = (state as? Load.Ok)?.value?.second.orEmpty()
                        if (songs.isNotEmpty()) PlayCircle(false, { env.play(songs, 0, shuffle = true) })
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        when (val s = state) {
            Load.Loading -> item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp)) } }
            is Load.Err -> item { EmptyState("Couldn't load ${g.title}", s.message, "Retry" to { retry++ }) }
            is Load.Ok -> {
                val (playlists, songs) = s.value
                if (playlists.isNotEmpty()) {
                    item { SectionHeader("Popular playlists"); Spacer(Modifier.height(8.dp)) }
                    item {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            items(playlists, key = { it.id }) { a -> AlbumCard(a.title, a.artist, a.artworkUri, { env.nav.openAlbum(a) }) }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)); SectionHeader("Songs", "Shuffle", { env.play(songs, 0, shuffle = true) }) }
                items(songs, key = { "g" + it.id }) { t -> TrackRow(t, env.isPlaying(t), { env.play(songs, songs.indexOf(t)) }, env.actions, isPlayingNow = env.player.isPlaying) }
            }
        }
    }
}

