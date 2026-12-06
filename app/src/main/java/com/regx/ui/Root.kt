package com.regx.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.regx.AppContainer
import com.regx.model.Track
import com.regx.playback.PlayerState
import com.regx.ui.components.Artwork
import com.regx.ui.components.TrackActions
import com.regx.ui.screens.AddToPlaylistDialog
import com.regx.ui.screens.AlbumScreen
import com.regx.ui.screens.HomeScreen
import com.regx.ui.screens.LibraryScreen
import com.regx.ui.screens.NowPlayingScreen
import com.regx.ui.screens.QueueSheet
import com.regx.ui.screens.SearchScreen
import com.regx.ui.screens.SettingsScreen
import com.regx.ui.screens.TrackListKind
import com.regx.ui.screens.TrackListScreen
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch

@Composable
fun ReGxRoot(container: AppContainer, nav: Navigator, cache: UiCache) {
    val c = ReGx.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player by container.player.state.collectAsStateWithLifecycle()
    val liked by container.library.likedIds.collectAsState(emptySet())
    val settings by container.settings.settings.collectAsState(com.regx.data.Settings())
    var addToPlaylist by remember { mutableStateOf<List<Track>?>(null) }
    val toast = remember { makeToast(context) }
    val haze = remember { HazeState() }

    val actions = remember(liked) {
        TrackActions(
            onPlayNext = { container.player.playNext(it); toast("Playing next") },
            onAddToQueue = { container.player.addToQueue(it); toast("Added to queue") },
            onToggleLike = { t -> scope.launch { container.library.setLiked(t, t.id !in liked) } },
            onAddToPlaylist = { addToPlaylist = listOf(it) },
            onStartRadio = { container.player.startRadio(it); toast("Starting radio") },
            onGoToAlbum = { t -> t.albumId?.let { nav.playerOpen = false; nav.push(Screen.AlbumPage(t.source, it, t.album)) } },
            isLiked = { it.id in liked },
        )
    }

    BackHandler(enabled = nav.canGoBack) { nav.back() }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomPad = navInset + 64.dp + (if (player.current != null) 68.dp else 0.dp) + 16.dp
    val env = ScreenEnv(container, nav, cache, actions, player, liked, PaddingValues(top = topInset, bottom = bottomPad), toast)

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxSize().hazeSource(haze)) {
            androidx.compose.runtime.CompositionLocalProvider(LocalScreenEnv provides env) {
                when (val s = nav.current) {
                    Screen.Home -> HomeScreen()
                    Screen.Search -> SearchScreen()
                    Screen.Library -> LibraryScreen()
                    is Screen.AlbumPage -> AlbumScreen(s)
                    is Screen.PlaylistPage -> TrackListScreen(TrackListKind.Playlist(s.playlistId))
                    Screen.Liked -> TrackListScreen(TrackListKind.Liked)
                    Screen.History -> TrackListScreen(TrackListKind.History)
                    Screen.Settings -> SettingsScreen()
                    Screen.Diagnostics -> com.regx.ui.screens.DiagnosticsScreen()
                }
            }
        }

        // Persistent chrome, frosted over the content.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .hazeEffect(haze, HazeStyle(backgroundColor = c.bg, tint = HazeTint(c.bg.copy(alpha = 0.72f)), blurRadius = 24.dp))
        ) {
            if (player.current != null) MiniPlayer(player, container, onOpen = { nav.playerOpen = true })
            BottomNav(nav)
            Box(Modifier.navigationBarsPadding())
        }

        AnimatedVisibility(
            visible = nav.playerOpen && player.current != null,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            NowPlayingScreen(container, player, liked, actions, settings.lyricsFirst, onClose = { nav.playerOpen = false }, onQueue = { nav.queueOpen = true }, onAddToPlaylist = { addToPlaylist = listOf(it) })
        }
        if (nav.queueOpen) QueueSheet(player, container, onDismiss = { nav.queueOpen = false })
        addToPlaylist?.let { tracks -> AddToPlaylistDialog(container, tracks, onDone = { msg -> addToPlaylist = null; if (msg != null) toast(msg) }) }
    }
}

@Composable
private fun MiniPlayer(state: PlayerState, container: AppContainer, onOpen: () -> Unit) {
    val c = ReGx.colors
    val t = state.current ?: return
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    Column(
        Modifier.fillMaxWidth().background(c.accentSubtle.copy(alpha = 0.82f))
            .pointerInput(Unit) {
                // Swipe ← next, → previous, ↑ open.
                var dx = 0f; var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDragEnd = {
                        val t1 = 64.dp.toPx()
                        when {
                            dy < -t1 && kotlin.math.abs(dy) > kotlin.math.abs(dx) -> onOpen()
                            dx < -t1 -> container.player.next()
                            dx > t1 -> container.player.previous()
                        }
                        scope.launch { drag.animateTo(0f) }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f) } },
                ) { _, d -> dx += d.x; dy += d.y; scope.launch { drag.snapTo(dx.coerceIn(-120f, 120f)) } }
            }
            .clickable(onClick = onOpen)
    ) {
        Box(Modifier.fillMaxWidth().height(2.dp).background(c.border)) {
            Box(Modifier.fillMaxWidth(progress).height(2.dp).background(c.accent))
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).graphicsLayer { translationX = drag.value },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Artwork(t.artworkUri, t.title, Modifier.size(44.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = ReGxType.label14, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist, style = ReGxType.label13, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = { container.player.toggle() }) {
                Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.isPlaying) "Pause" else "Play", tint = c.accent, modifier = Modifier.size(28.dp))
            }
            IconButton(onClick = { container.player.next() }) { Icon(Icons.Rounded.SkipNext, "Next", tint = c.text, modifier = Modifier.size(26.dp)) }
        }
    }
}

@Composable
private fun BottomNav(nav: Navigator) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable
        fun item(tab: Tab, on: ImageVector, off: ImageVector, label: String) {
            val active = nav.tab == tab
            Box(Modifier.weight(1f).fillMaxWidth().height(64.dp).clickable { nav.select(tab) }, contentAlignment = Alignment.Center) {
                Box(
                    Modifier.width(64.dp).height(32.dp).clip(ReGxShapes.lg).background(if (active) c.accentSubtle else c.bg.copy(alpha = 0f)),
                    contentAlignment = Alignment.Center,
                ) { Icon(if (active) on else off, label, tint = if (active) c.accent else c.textDim, modifier = Modifier.size(22.dp)) }
            }
        }
        item(Tab.HOME, Icons.Rounded.Home, Icons.Outlined.Home, "Home")
        item(Tab.SEARCH, Icons.Rounded.Search, Icons.Rounded.Search, "Search")
        item(Tab.LIBRARY, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "Library")
    }
}
