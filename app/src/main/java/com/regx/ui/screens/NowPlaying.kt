package com.regx.ui.screens

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.regx.AppContainer
import com.regx.lyrics.LrcParser
import com.regx.lyrics.LyricLine
import com.regx.lyrics.Lyrics
import com.regx.model.RepeatMode
import com.regx.model.Track
import com.regx.model.formatDuration
import com.regx.playback.PlayerState
import com.regx.ui.components.Artwork
import com.regx.ui.components.TrackActions
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val White = Color.White
private sealed interface LyricsState {
    data object Loading : LyricsState
    data class Ready(val lyrics: Lyrics) : LyricsState
    data object Failed : LyricsState
}

/**
 * Lyrics-first player. Background = the cover, heavily blurred, under a dark scrim. Swipe down to
 * close, swipe the header sideways to skip, tap a lyric line to seek.
 */
@Composable
fun NowPlayingScreen(
    container: AppContainer,
    state: PlayerState,
    likedIds: Set<String>,
    actions: TrackActions,
    lyricsFirst: Boolean,
    onClose: () -> Unit,
    onQueue: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
) {
    val track = state.current ?: return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragY = remember { Animatable(0f) }
    var showLyrics by remember { mutableStateOf(lyricsFirst) }

    val lyrics by produceState<LyricsState>(LyricsState.Loading, track.id) {
        value = LyricsState.Loading
        value = try { LyricsState.Ready(container.library.lyrics(track)) } catch (e: CancellationException) { throw e } catch (_: Exception) { LyricsState.Failed }
    }
    val synced = ((lyrics as? LyricsState.Ready)?.lyrics as? Lyrics.Synced)?.lines
    val plain = ((lyrics as? LyricsState.Ready)?.lyrics as? Lyrics.Plain)?.text

    Box(
        Modifier.fillMaxSize()
            .offset { IntOffset(0, dragY.value.roundToInt()) }
            .background(Color(0xFF0B0B12))
            .pointerInput(Unit) {
                // Swipe down anywhere on the chrome to close.
                detectVerticalDragGestures(
                    onDragEnd = { scope.launch { if (dragY.value > with(density) { 140.dp.toPx() }) onClose() else dragY.animateTo(0f) } },
                    onDragCancel = { scope.launch { dragY.animateTo(0f) } },
                ) { _, d -> scope.launch { dragY.snapTo((dragY.value + d).coerceAtLeast(0f)) } }
            }
    ) {
        // Blurred cover backdrop (real blur on Android 12+, a darker scrim before that).
        AsyncImage(
            model = track.artworkUri, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.6f; scaleY = 1.6f }
                .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(90.dp) else Modifier),
        )
        Box(Modifier.fillMaxSize().background(Color(0xFF07070E).copy(alpha = if (Build.VERSION.SDK_INT >= 31) 0.45f else 0.72f)))

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(White.copy(alpha = 0.35f)))
            }
            Header(track, track.id in likedIds, actions, container, state, onAddToPlaylist, onClose)

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    showLyrics && synced != null -> SyncedLyrics(synced, state.positionMs, state.isPlaying) { container.player.seekTo(it) }
                    showLyrics && plain != null -> PlainLyrics(plain)
                    else -> CoverView(track, lyrics, hasLyrics = synced != null || plain != null) { showLyrics = true }
                }
            }

            Controls(state, container, showLyrics = showLyrics, lyricsAvailable = synced != null || plain != null, onToggleLyrics = { showLyrics = !showLyrics }, onQueue = onQueue)
        }
    }
}

@Composable
private fun Header(track: Track, liked: Boolean, actions: TrackActions, container: AppContainer, state: PlayerState, onAddToPlaylist: (Track) -> Unit, onClose: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var dx by remember { mutableFloatStateOf(0f) }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = { if (dx < -120f) container.player.next() else if (dx > 120f) container.player.previous(); dx = 0f },
                ) { _, d -> dx += d }
            }
            .graphicsLayer { translationX = dx * 0.4f },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(track.artworkUri, track.title, Modifier.size(52.dp), shape = ReGxShapes.md)
        Column(Modifier.weight(1f)) {
            Text(track.title, style = ReGxType.subhead, color = White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = ReGxType.label14, color = White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = { actions.onToggleLike(track) }) {
            Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Unlike" else "Like", tint = White)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreHoriz, "More", tint = White) }
            val c = ReGx.colors
            DropdownMenu(menu, { menu = false }, shape = ReGxShapes.md, containerColor = c.surface) {
                DropdownMenuItem({ Text("Add to playlist", style = ReGxType.label14, color = c.text) }, { menu = false; onAddToPlaylist(track) }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = c.textMuted) })
                if (track.albumId != null) DropdownMenuItem({ Text("Go to album", style = ReGxType.label14, color = c.text) }, { menu = false; actions.onGoToAlbum?.invoke(track) }, leadingIcon = { Icon(Icons.Rounded.Album, null, tint = c.textMuted) })
                HorizontalDivider(color = c.border)
                val sleep = state.sleepAtMs
                listOf(15, 30, 60).forEach { m ->
                    DropdownMenuItem({ Text("Sleep in $m min", style = ReGxType.label14, color = c.text) }, { menu = false; container.player.setSleepTimer(m) }, leadingIcon = { Icon(Icons.Rounded.Bedtime, null, tint = c.textMuted) })
                }
                if (sleep != null) DropdownMenuItem({ Text("Cancel sleep timer", style = ReGxType.label14, color = c.accent) }, { menu = false; container.player.setSleepTimer(null) }, leadingIcon = { Icon(Icons.Rounded.Close, null, tint = c.accent) })
                HorizontalDivider(color = c.border)
                DropdownMenuItem({ Text("Close player", style = ReGxType.label14, color = c.text) }, { menu = false; onClose() })
            }
        }
    }
}

/**
 * Big bold synced lyrics. The active line glows and fills word by word; lines further away fade
 * and blur. Auto-scrolls, but pauses for a few seconds after the user scrolls.
 */
@Composable
private fun SyncedLyrics(lines: List<LyricLine>, positionMs: Long, playing: Boolean, onSeek: (Long) -> Unit) {
    val listState = rememberLazyListState()
    val active = LrcParser.activeIndex(lines, positionMs + 120)
    var lastUserScroll by remember { mutableLongStateOf(0L) }
    var autoScrolling by remember { mutableStateOf(false) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { scrolling -> if (scrolling && !autoScrolling) lastUserScroll = System.currentTimeMillis() }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val third = with(LocalDensity.current) { (maxHeight * 0.3f).toPx() }.roundToInt()
        LaunchedEffect(active) {
            if (active < 0 || System.currentTimeMillis() - lastUserScroll < 3500) return@LaunchedEffect
            autoScrolling = true
            try { listState.animateScrollToItem(active, -third) } finally { autoScrolling = false }
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = maxHeight * 0.6f)) {
            itemsIndexed(lines) { i, line -> LyricLineView(line, i, active, positionMs, playing, onSeek) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricLineView(line: LyricLine, index: Int, active: Int, positionMs: Long, playing: Boolean, onSeek: (Long) -> Unit) {
    val isActive = index == active
    val distance = if (active < 0) index + 1 else abs(index - active)
    val targetAlpha = when {
        isActive -> 1f
        index < active -> 0.32f
        else -> (0.55f - 0.07f * (distance - 1)).coerceAtLeast(0.22f)
    }
    val alpha by animateFloatAsState(targetAlpha, tween(350), label = "alpha")
    val scale by animateFloatAsState(if (isActive) 1f else 0.93f, tween(350), label = "scale")
    val blurDp = if (isActive || Build.VERSION.SDK_INT < 31) 0f else (distance.coerceAtMost(4) * 0.9f)

    val text = if (isActive) buildAnnotatedString {
        line.words.forEachIndexed { wi, w ->
            val next = line.words.getOrNull(wi + 1)?.timeMs ?: (w.timeMs + 600)
            val p = ((positionMs - w.timeMs).toFloat() / (next - w.timeMs).coerceAtLeast(1)).coerceIn(0f, 1f)
            withStyle(SpanStyle(color = lerp(White.copy(alpha = 0.42f), White, p))) { append(w.text) }
            if (wi < line.words.lastIndex) append(' ')
        }
    } else buildAnnotatedString { append(line.text) }

    Text(
        text = text,
        style = ReGxType.lyric.copy(shadow = if (isActive && playing) Shadow(White.copy(alpha = 0.35f), blurRadius = 28f) else null),
        color = White.copy(alpha = if (isActive) 1f else alpha),
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0.5f) }
            .then(if (blurDp > 0f) Modifier.blur(blurDp.dp) else Modifier)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSeek(line.timeMs) }
            .padding(vertical = 10.dp),
    )
}

@Composable
private fun PlainLyrics(text: String) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        Text("Not synced · LRCLIB", style = ReGxType.mono11, color = White.copy(alpha = 0.6f))
        Spacer(Modifier.height(12.dp))
        Text(text, style = ReGxType.body16.copy(lineHeight = ReGxType.body16.lineHeight * 1.2f), color = White.copy(alpha = 0.88f))
        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun CoverView(track: Track, lyrics: LyricsState, hasLyrics: Boolean, onShowLyrics: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
        Artwork(track.artworkUri, track.title, Modifier.fillMaxWidth().aspectRatio(1f).weight(1f, fill = false), shape = ReGxShapes.lg)
        Spacer(Modifier.height(16.dp))
        val (label, clickable) = when {
            lyrics is LyricsState.Loading -> "Looking for lyrics…" to false
            lyrics is LyricsState.Failed -> "Couldn't reach LRCLIB" to false
            hasLyrics -> "Show lyrics" to true
            (lyrics as? LyricsState.Ready)?.lyrics is Lyrics.Instrumental -> "Instrumental" to false
            else -> "No synced lyrics · LRCLIB" to false
        }
        Row(
            Modifier.clip(ReGxShapes.full).background(White.copy(alpha = 0.12f))
                .then(if (clickable) Modifier.clickable(onClick = onShowLyrics) else Modifier)
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Lyrics, null, tint = White.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
            Text(label, style = ReGxType.label13, color = White.copy(alpha = 0.8f))
        }
    }
}

@Composable
private fun Controls(state: PlayerState, container: AppContainer, showLyrics: Boolean, lyricsAvailable: Boolean, onToggleLyrics: () -> Unit, onQueue: () -> Unit) {
    val p = container.player
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(White.copy(alpha = 0.07f))
            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SeekBar(state.positionMs, state.durationMs) { p.seekTo(it) }
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration(state.positionMs), style = ReGxType.mono11, color = White.copy(alpha = 0.6f))
            Spacer(Modifier.weight(1f))
            Text(formatDuration(state.durationMs), style = ReGxType.mono11, color = White.copy(alpha = 0.6f))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = { p.toggleShuffle() }) { Icon(Icons.Rounded.Shuffle, "Shuffle", tint = White.copy(alpha = if (state.shuffle) 1f else 0.45f)) }
            IconButton(onClick = { p.previous() }, modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = White, modifier = Modifier.size(34.dp)) }
            Box(
                Modifier.size(68.dp).clip(CircleShape).background(White).clickable { p.toggle() },
                contentAlignment = Alignment.Center,
            ) {
                if (state.buffering && !state.isPlaying) CircularProgressIndicator(color = Color(0xFF101014), strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
                else Icon(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.isPlaying) "Pause" else "Play", tint = Color(0xFF101014), modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = { p.next() }, modifier = Modifier.size(52.dp)) { Icon(Icons.Rounded.SkipNext, "Next", tint = White, modifier = Modifier.size(34.dp)) }
            IconButton(onClick = { p.cycleRepeat() }) {
                Icon(if (state.repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = White.copy(alpha = if (state.repeat == RepeatMode.OFF) 0.45f else 1f))
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggleLyrics, enabled = lyricsAvailable || showLyrics) {
                Icon(Icons.Rounded.Lyrics, "Lyrics", tint = White.copy(alpha = if (showLyrics && lyricsAvailable) 1f else 0.45f))
            }
            Spacer(Modifier.weight(1f))
            if (state.sleepAtMs != null) {
                Icon(Icons.Rounded.Bedtime, null, tint = White.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(state.sleepAtMs)), style = ReGxType.mono11, color = White.copy(alpha = 0.6f))
                Spacer(Modifier.weight(1f))
            }
            IconButton(onClick = onQueue) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", tint = White.copy(alpha = 0.75f)) }
        }
    }
}

/** Thin white seek bar with a round thumb; tap or drag to seek. */
@Composable
private fun SeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val fraction = dragFraction ?: if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(20.dp)
            .pointerInput(durationMs) {
                detectTapGestures { o -> if (durationMs > 0) onSeek((o.x / size.width * durationMs).toLong()) }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { dragFraction?.let { if (durationMs > 0) onSeek((it * durationMs).toLong()) }; dragFraction = null },
                    onDragCancel = { dragFraction = null },
                ) { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(White.copy(alpha = 0.25f)))
        Box(Modifier.fillMaxWidth(fraction).height(3.dp).clip(CircleShape).background(White))
        val thumb = if (dragFraction != null) 16.dp else 12.dp
        Box(Modifier.offset(x = (maxWidth - thumb) * fraction).size(thumb).clip(CircleShape).background(White))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(state: PlayerState, container: AppContainer, onDismiss: () -> Unit) {
    val c = ReGx.colors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (state.index - 1).coerceAtLeast(0))
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = c.bg, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Up next", style = ReGxType.heading, color = c.text, modifier = Modifier.weight(1f))
            Text("${state.queue.size} songs", style = ReGxType.mono11, color = c.textDim)
        }
        LazyColumn(state = list, modifier = Modifier.fillMaxHeight(0.7f)) {
            itemsIndexed(state.queue, key = { i, t -> "$i/${t.id}" }) { i, t ->
                val current = i == state.index
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(ReGxShapes.md)
                        .background(if (current) c.accentSubtle else Color.Transparent)
                        .clickable { container.player.skipTo(i) }
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Artwork(t.artworkUri, t.title, Modifier.size(40.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.title, style = ReGxType.label14, color = if (current) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.artist, style = ReGxType.label13, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (!current) IconButton(onClick = { container.player.removeAt(i) }) { Icon(Icons.Rounded.Close, "Remove", tint = c.textDim, modifier = Modifier.size(18.dp)) }
                }
            }
        }
    }
}
