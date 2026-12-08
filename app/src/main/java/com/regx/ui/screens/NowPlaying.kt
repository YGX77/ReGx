package com.regx.ui.screens

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Radio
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
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.regx.AppContainer
import com.regx.customization.ArtShape
import com.regx.customization.ControlLayout
import com.regx.customization.LyricsAlign
import com.regx.customization.LyricsColor
import com.regx.customization.NpBackground
import com.regx.customization.NpLayout
import com.regx.customization.PlayButton
import com.regx.customization.SeekStyle
import com.regx.customization.ThemeConfig
import com.regx.lyrics.LrcParser
import com.regx.lyrics.LyricLine
import com.regx.lyrics.Lyrics
import com.regx.model.RepeatMode as Repeat
import com.regx.model.Track
import com.regx.model.formatDuration
import com.regx.playback.PlayerState
import com.regx.source.youtube.YouTubeParsing
import com.regx.ui.color.ArtworkPalette
import com.regx.ui.components.Artwork
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.PlayPauseIcon
import com.regx.ui.components.TrackActions
import com.regx.ui.components.artShape
import com.regx.ui.components.tappable
import com.regx.ui.theme.LocalNowPlayingPalette
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

private val White = Color.White

private sealed interface LyricsState {
    data object Loading : LyricsState
    data class Ready(val lyrics: Lyrics) : LyricsState
    data object Failed : LyricsState
}

/** Position updated every frame while playing (smooth seek bar and lyrics). */
@Composable
private fun rememberLivePosition(state: PlayerState): Long {
    val pos by produceState(state.positionMs, state) {
        value = state.livePosition()
        if (state.isPlaying) while (true) { withFrameMillis { }; value = state.livePosition() }
    }
    return pos
}

/** Long-press a lyric line to share it as an image (set by [NowPlayingScreen]). */
private val LocalLyricShare = androidx.compose.runtime.staticCompositionLocalOf<((String) -> Unit)?> { null }

/**
 * Now Playing, in the layout chosen in Studio › Now Playing: Lyrics-first, Classic, Immersive or
 * Minimal. Swipe down to close, swipe the song header sideways to skip, tap a lyric to seek.
 */
@Composable
fun NowPlayingScreen(
    container: AppContainer,
    state: PlayerState,
    likedIds: Set<String>,
    actions: TrackActions,
    cfg: ThemeConfig,
    onClose: () -> Unit,
    onQueue: () -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    sharedArt: Modifier = Modifier,
) {
    val track = state.current ?: return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dragY = remember { Animatable(0f) }
    val np = cfg.nowPlaying
    val palette = LocalNowPlayingPalette.current
    var showLyrics by remember { mutableStateOf(np.layout == NpLayout.LYRICS_FIRST) }

    val lyrics by produceState<LyricsState>(LyricsState.Loading, track.id) {
        value = LyricsState.Loading
        value = try { LyricsState.Ready(container.library.lyrics(track)) } catch (e: CancellationException) { throw e } catch (_: Exception) { LyricsState.Failed }
    }
    val synced = ((lyrics as? LyricsState.Ready)?.lyrics as? Lyrics.Synced)?.lines
    val plain = ((lyrics as? LyricsState.Ready)?.lyrics as? Lyrics.Plain)?.text
    val position = rememberLivePosition(state)
    val liked = track.id in likedIds
    val context = androidx.compose.ui.platform.LocalContext.current
    val accent = ReGx.colors.accent
    val share: (String) -> Unit = { text ->
        scope.launch {
            runCatching {
                com.regx.ui.LyricShare.share(context, track, text, (palette?.deep ?: Color(0xFF101018)).toArgb(), (palette?.vibrant ?: accent).toArgb())
            }
        }
    }
    var fullLyrics by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = fullLyrics) { fullLyrics = false }
    val hasLyrics = synced != null || plain != null

    androidx.compose.runtime.CompositionLocalProvider(LocalLyricShare provides share) {
    Box(
        Modifier.fillMaxSize()
            .offset { IntOffset(0, dragY.value.roundToInt()) }
            .background(Color(0xFF0B0B12))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { scope.launch { if (dragY.value > with(density) { 140.dp.toPx() }) onClose() else dragY.animateTo(0f) } },
                    onDragCancel = { scope.launch { dragY.animateTo(0f) } },
                ) { _, d -> scope.launch { dragY.snapTo((dragY.value + d).coerceAtLeast(0f)) } }
            }
    ) {
        Backdrop(track, palette, cfg)

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.width(36.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(White.copy(alpha = 0.35f)))
            }
            TopRow(track, state, container, actions, onAddToPlaylist, onClose)

            when (np.layout) {
                NpLayout.LYRICS_FIRST -> {
                    SongRow(track, liked, sharedArt, Modifier.padding(horizontal = 20.dp, vertical = 8.dp), container, actions)
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when {
                            showLyrics && synced != null -> SyncedLyrics(synced, position, state.isPlaying, cfg) { container.player.seekTo(it) }
                            showLyrics && plain != null -> PlainLyrics(plain)
                            else -> CoverBlock(track, cfg, lyrics, synced != null || plain != null, Modifier) { showLyrics = true }
                        }
                        if (showLyrics && hasLyrics) IconButton(onClick = { fullLyrics = true }, modifier = Modifier.align(Alignment.TopEnd).padding(end = 8.dp)) {
                            Icon(Icons.Rounded.OpenInFull, "Full-screen lyrics", tint = White.copy(alpha = 0.45f), modifier = Modifier.size(18.dp))
                        }
                    }
                    ControlsPanel(state, position, container, cfg, showLyrics, synced != null || plain != null, { showLyrics = !showLyrics }, onQueue)
                }
                NpLayout.CLASSIC -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().heightIn(min = maxHeight).padding(horizontal = 24.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                            ArtImage(track, cfg, sharedArt.fillMaxWidth().aspectRatio(1f), state.isPlaying)
                            Spacer(Modifier.height(24.dp))
                            TitleRow(track, liked, actions, container)
                            Spacer(Modifier.height(16.dp))
                            ControlsBlock(state, position, container, cfg)
                            BottomRow(state, cfg, showLyrics = false, lyricsAvailable = false, onToggleLyrics = {}, onQueue = onQueue)
                        }
                    }
                    if (synced != null || plain != null) LyricsCard(synced, plain, position, state.isPlaying, palette, cfg, onFull = { fullLyrics = true }) { container.player.seekTo(it) }
                    Spacer(Modifier.height(24.dp))
                }
                NpLayout.IMMERSIVE -> {
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        ArtImage(track, cfg.copy(nowPlaying = np.copy(artShape = ArtShape.SQUARE)), sharedArt.fillMaxSize(), false)
                        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xFF0B0B12))))
                        Column(Modifier.align(Alignment.BottomStart).padding(horizontal = 24.dp, vertical = 12.dp)) { TitleRow(track, liked, actions, container) }
                    }
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                        ControlsBlock(state, position, container, cfg)
                        BottomRow(state, cfg, showLyrics, synced != null || plain != null, { showLyrics = !showLyrics }, onQueue)
                    }
                }
                NpLayout.MINIMAL -> {
                    Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(track.title, style = ReGxType.display, color = White, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(8.dp))
                        Text(track.artist, style = ReGxType.subhead, color = White.copy(alpha = 0.7f), textAlign = TextAlign.Center)
                        if (synced != null) {
                            Spacer(Modifier.height(28.dp))
                            val i = LrcParser.activeIndex(synced, position + 120)
                            synced.getOrNull(i)?.let { Text(it.text, style = ReGxType.heading, color = White, textAlign = TextAlign.Center) }
                            synced.getOrNull(i + 1)?.let { Text(it.text, style = ReGxType.body16, color = White.copy(alpha = 0.5f), textAlign = TextAlign.Center) }
                        }
                    }
                    Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                        ControlsBlock(state, position, container, cfg)
                        BottomRow(state, cfg, false, false, {}, onQueue)
                    }
                }
            }
        }

        // Full-screen lyrics: only the words, with small controls.
        if (fullLyrics && hasLyrics) {
            Box(Modifier.fillMaxSize().background(Color(0xFF0B0B12))) {
                Backdrop(track, palette, cfg)
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text(track.title, style = ReGxType.label14, color = White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, style = ReGxType.label13, color = White.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { fullLyrics = false }) { Icon(Icons.Rounded.CloseFullscreen, "Exit full-screen lyrics", tint = White) }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (synced != null) SyncedLyrics(synced, position, state.isPlaying, cfg) { container.player.seekTo(it) } else if (plain != null) PlainLyrics(plain)
                    }
                    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { container.player.previous() }) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = White) }
                        Spacer(Modifier.width(16.dp))
                        PlayButtonView(state, cfg.nowPlaying.playButton, 52.dp) { container.player.toggle() }
                        Spacer(Modifier.width(16.dp))
                        IconButton(onClick = { container.player.next() }) { Icon(Icons.Rounded.SkipNext, "Next", tint = White) }
                    }
                }
            }
        }
    }
    }
}

// ---- Background -------------------------------------------------------------------------------

@Composable
private fun Backdrop(track: Track, palette: ArtworkPalette?, cfg: ThemeConfig) {
    val motion = ReGx.motion
    val deep = palette?.deep ?: Color(0xFF101018)
    val surface = palette?.surface ?: Color(0xFF181826)
    val glass = cfg.glass
    when (cfg.nowPlaying.background) {
        NpBackground.BLURRED_ART -> {
            val blurOk = Build.VERSION.SDK_INT >= 31 && !cfg.performanceMode
            AsyncImage(
                model = YouTubeParsing.sized(track.artworkUri, 300), contentDescription = null, contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(glass.saturation) }),
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.6f; scaleY = 1.6f }.then(if (blurOk) Modifier.blur(90.dp) else Modifier),
            )
            Box(Modifier.fillMaxSize().background(Color(0xFF07070E).copy(alpha = (if (blurOk) glass.dimming else glass.dimming + 0.3f).coerceIn(0f, 0.95f))))
        }
        NpBackground.ART_GRADIENT -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(surface, Color.White, 0.08f), deep, Color(0xFF07070B)))))
        NpBackground.SOLID -> Box(Modifier.fillMaxSize().background(deep))
        NpBackground.ANIMATED -> {
            Box(Modifier.fillMaxSize().background(deep))
            val vib = palette?.vibrant ?: ReGx.colors.accent
            val mut = palette?.muted ?: ReGx.colors.accentSubtle
            val t = rememberInfiniteTransition(label = "bg")
            val a by if (motion.backgroundMotion) t.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Reverse), label = "a") else remember { mutableFloatStateOf(0.3f) }
            val b by if (motion.backgroundMotion) t.animateFloat(1f, 0f, infiniteRepeatable(tween(19000, easing = LinearEasing), RepeatMode.Reverse), label = "b") else remember { mutableFloatStateOf(0.7f) }
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(Brush.radialGradient(listOf(vib.copy(alpha = 0.55f), Color.Transparent), Offset(size.width * a, size.height * 0.3f), size.minDimension * 0.9f), size.minDimension * 0.9f, Offset(size.width * a, size.height * 0.3f))
                drawCircle(Brush.radialGradient(listOf(mut.copy(alpha = 0.6f), Color.Transparent), Offset(size.width * b, size.height * 0.75f), size.minDimension), size.minDimension, Offset(size.width * b, size.height * 0.75f))
            }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = glass.dimming * 0.6f)))
        }
    }
}

// ---- Pieces ------------------------------------------------------------------------------------

@Composable
private fun TopRow(track: Track, state: PlayerState, container: AppContainer, actions: TrackActions, onAddToPlaylist: (Track) -> Unit, onClose: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var sleepDialog by remember { mutableStateOf(false) }
    val c = ReGx.colors
    if (sleepDialog) androidx.compose.material3.AlertDialog(
        onDismissRequest = { sleepDialog = false },
        containerColor = c.surfaceStrong,
        title = { Text("Sleep timer", style = ReGxType.label14, color = c.text) },
        text = {
            Column {
                listOf(15, 30, 45, 60).forEach { m ->
                    Text("$m minutes", style = ReGxType.body16, color = c.text,
                        modifier = Modifier.fillMaxWidth().clickable { container.player.setSleepTimer(m); sleepDialog = false }.padding(vertical = 12.dp))
                }
            }
        },
        confirmButton = {
            if (state.sleepAtMs != null) androidx.compose.material3.TextButton(onClick = { container.player.setSleepTimer(null); sleepDialog = false }) { Text("Turn off", color = c.accent) }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { sleepDialog = false }) { Text("Cancel", color = c.textMuted) } },
    )
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close player", tint = White, modifier = Modifier.size(30.dp)) }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            val offline = actions.downloadStatus(track) == com.regx.playback.Downloads.Status.DONE
            MonoLabel(
                when { track.source == com.regx.model.Source.LOCAL -> "Playing from your phone"; offline -> "Playing offline"; track.album != null -> "Playing from"; else -> "Now playing" },
                color = White.copy(alpha = 0.65f),
            )
            Text(track.album ?: "Your queue", style = ReGxType.label13, color = White, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box {
            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreHoriz, "More", tint = White) }
            DropdownMenu(menu, { menu = false }, shape = ReGxShapes.md, containerColor = c.surfaceStrong) {
                if (track.source == com.regx.model.Source.YOUTUBE) DropdownMenuItem({ Text("Start radio", style = ReGxType.label14, color = c.text) }, { menu = false; container.player.startRadio(track) }, leadingIcon = { Icon(Icons.Rounded.Radio, null, tint = c.textMuted) })
                if (actions.canDownload(track)) {
                    val st = actions.downloadStatus(track)
                    val (label, icon) = when (st) {
                        com.regx.playback.Downloads.Status.DONE -> "Remove download" to Icons.Rounded.DownloadForOffline
                        com.regx.playback.Downloads.Status.DOWNLOADING, com.regx.playback.Downloads.Status.QUEUED -> "Cancel download" to Icons.Rounded.Close
                        else -> "Download" to Icons.Rounded.Download
                    }
                    DropdownMenuItem({ Text(label, style = ReGxType.label14, color = c.text) }, {
                        menu = false
                        if (st == null || st == com.regx.playback.Downloads.Status.FAILED) actions.onDownload(track) else actions.onRemoveDownload(track)
                    }, leadingIcon = { Icon(icon, null, tint = c.textMuted) })
                }
                DropdownMenuItem({ Text("Add to playlist", style = ReGxType.label14, color = c.text) }, { menu = false; onAddToPlaylist(track) }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, tint = c.textMuted) })
                if (track.source == com.regx.model.Source.YOUTUBE && track.artist.isNotBlank()) DropdownMenuItem({ Text("Go to artist", style = ReGxType.label14, color = c.text) }, { menu = false; actions.onGoToArtist?.invoke(track) }, leadingIcon = { Icon(Icons.Rounded.Person, null, tint = c.textMuted) })
                if (track.albumId != null) DropdownMenuItem({ Text("Go to album", style = ReGxType.label14, color = c.text) }, { menu = false; actions.onGoToAlbum?.invoke(track) }, leadingIcon = { Icon(Icons.Rounded.Album, null, tint = c.textMuted) })
                HorizontalDivider(color = c.border)
                DropdownMenuItem({ Text(if (state.sleepAtMs != null) "Sleep timer · on" else "Sleep timer", style = ReGxType.label14, color = if (state.sleepAtMs != null) c.accent else c.text) },
                    { menu = false; sleepDialog = true }, leadingIcon = { Icon(Icons.Rounded.Bedtime, null, tint = if (state.sleepAtMs != null) c.accent else c.textMuted) })
            }
        }
    }
}

/** Small cover + title/artist + like; swipe sideways to skip. */
@Composable
private fun SongRow(track: Track, liked: Boolean, sharedArt: Modifier, modifier: Modifier, container: AppContainer, actions: TrackActions) {
    var dx by remember { mutableFloatStateOf(0f) }
    Row(
        modifier.fillMaxWidth()
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dx = 0f },
                    onDragEnd = { if (dx < -120f) container.player.next() else if (dx > 120f) container.player.previous(); dx = 0f },
                ) { _, d -> dx += d }
            }
            .graphicsLayer { translationX = dx * 0.4f },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(track.artworkUri, track.title, sharedArt.size(54.dp), artShape(ReGx.config.nowPlaying.artShape), 54.dp)
        Column(Modifier.weight(1f)) {
            Text(track.title, style = ReGxType.subhead, color = White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = ReGxType.label14, color = White.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(enabled = track.source == com.regx.model.Source.YOUTUBE) { actions.onGoToArtist?.invoke(track) })
        }
        LikeButton(liked) { actions.onToggleLike(track) }
    }
}

@Composable
private fun TitleRow(track: Track, liked: Boolean, actions: TrackActions, container: AppContainer) {
    var dx by remember { mutableFloatStateOf(0f) }
    Row(
        Modifier.fillMaxWidth().pointerInput(track.id) {
            detectHorizontalDragGestures(onDragStart = { dx = 0f }, onDragEnd = { if (dx < -120f) container.player.next() else if (dx > 120f) container.player.previous(); dx = 0f }) { _, d -> dx += d }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(track.title, style = ReGxType.heading, color = White, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(track.artist, style = ReGxType.body16, color = White.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(enabled = track.source == com.regx.model.Source.YOUTUBE) { actions.onGoToArtist?.invoke(track) })
        }
        LikeButton(liked) { actions.onToggleLike(track) }
    }
}

@Composable
private fun LikeButton(liked: Boolean, onClick: () -> Unit) {
    val c = ReGx.colors
    val motion = ReGx.motion
    val scale by animateFloatAsState(if (liked) 1f else 0.9f, motion.spring(), label = "like")
    IconButton(onClick = onClick) {
        Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Unlike" else "Like", tint = if (liked) c.accent else White, modifier = Modifier.size(26.dp).graphicsLayer { scaleX = scale; scaleY = scale })
    }
}

/** The cover in the chosen shape; a circle turns slowly like a record while playing. */
@Composable
private fun ArtImage(track: Track, cfg: ThemeConfig, modifier: Modifier, playing: Boolean) {
    val motion = ReGx.motion
    val shape = artShape(cfg.nowPlaying.artShape)
    val spin = cfg.nowPlaying.artShape == ArtShape.CIRCLE && motion.backgroundMotion
    val angle = remember { Animatable(0f) }
    LaunchedEffect(spin, playing) {
        if (spin && playing) while (true) { angle.animateTo(angle.value + 360f, tween(24000, easing = LinearEasing)) }
    }
    Artwork(track.artworkUri, track.title, modifier.graphicsLayer { rotationZ = if (spin) angle.value else 0f }, shape, 600.dp)
}

@Composable
private fun CoverBlock(track: Track, cfg: ThemeConfig, lyrics: LyricsState, hasLyrics: Boolean, modifier: Modifier, onShowLyrics: () -> Unit) {
    Column(modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.Center) {
        ArtImage(track, cfg, Modifier.fillMaxWidth().aspectRatio(1f).weight(1f, fill = false), false)
        Spacer(Modifier.height(16.dp))
        val (label, clickable) = when {
            lyrics is LyricsState.Loading -> "Looking for lyrics…" to false
            lyrics is LyricsState.Failed -> "Couldn't reach LRCLIB" to false
            hasLyrics -> "Show lyrics" to true
            (lyrics as? LyricsState.Ready)?.lyrics is Lyrics.Instrumental -> "Instrumental" to false
            else -> "No synced lyrics · LRCLIB" to false
        }
        Row(
            Modifier.clip(ReGxShapes.full).background(White.copy(alpha = 0.12f)).then(if (clickable) Modifier.clickable(onClick = onShowLyrics) else Modifier).padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Rounded.Lyrics, null, tint = White.copy(alpha = 0.75f), modifier = Modifier.size(14.dp))
            Text(label, style = ReGxType.label13, color = White.copy(alpha = 0.8f))
        }
    }
}

// ---- Lyrics ------------------------------------------------------------------------------------

/**
 * Synced lyrics in the Lyrics look from the Studio: size, alignment, glow, neighbour blur, word fill,
 * active colour, inactive opacity. Auto-scrolls; pauses a few seconds after you scroll yourself.
 */
@Composable
private fun SyncedLyrics(lines: List<LyricLine>, positionMs: Long, playing: Boolean, cfg: ThemeConfig, compact: Boolean = false, onSeek: (Long) -> Unit) {
    val listState = rememberLazyListState()
    val active = LrcParser.activeIndex(lines, positionMs + 120)
    var lastUserScroll by remember { mutableLongStateOf(0L) }
    var autoScrolling by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect { s -> if (s && !autoScrolling) lastUserScroll = System.currentTimeMillis() }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val third = with(LocalDensity.current) { (maxHeight * 0.3f).toPx() }.roundToInt()
        LaunchedEffect(active) {
            if (active < 0 || System.currentTimeMillis() - lastUserScroll < 3500) return@LaunchedEffect
            autoScrolling = true
            try { listState.animateScrollToItem(active, -third) } finally { autoScrolling = false }
        }
        LazyColumn(state = listState, contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = maxHeight * 0.6f)) {
            itemsIndexed(lines) { i, line -> LyricLineView(line, i, active, positionMs, playing, cfg, compact, onSeek) }
        }
    }
}

@Composable
private fun LyricLineView(line: LyricLine, index: Int, active: Int, positionMs: Long, playing: Boolean, cfg: ThemeConfig, compact: Boolean, onSeek: (Long) -> Unit) {
    val share = LocalLyricShare.current
    val look = cfg.nowPlaying.lyrics
    val motion = ReGx.motion
    val c = ReGx.colors
    val palette = LocalNowPlayingPalette.current
    val activeColor = when (look.activeColor) { LyricsColor.WHITE -> White; LyricsColor.ACCENT -> c.accent; LyricsColor.ARTWORK -> palette?.vibrant?.let { lerp(it, White, 0.35f) } ?: White }
    val isActive = index == active
    val distance = if (active < 0) index + 1 else abs(index - active)
    val target = when {
        isActive -> 1f
        index < active -> look.inactiveOpacity * 0.7f
        else -> (look.inactiveOpacity - 0.06f * (distance - 1)).coerceAtLeast(0.15f)
    }
    val alpha by animateFloatAsState(target, motion.tween(350), label = "alpha")
    val scale by animateFloatAsState(if (isActive || !motion.lyricsMotion) 1f else 0.93f, motion.tween(350), label = "scale")
    val blurDp = if (isActive || !look.blurNeighbours || Build.VERSION.SDK_INT < 31 || cfg.performanceMode) 0f else distance.coerceAtMost(4) * 0.9f
    val text = if (isActive && look.wordFill) buildAnnotatedString {
        line.words.forEachIndexed { wi, w ->
            val next = line.words.getOrNull(wi + 1)?.timeMs ?: (w.timeMs + 600)
            val p = ((positionMs - w.timeMs).toFloat() / (next - w.timeMs).coerceAtLeast(1)).coerceIn(0f, 1f)
            withStyle(SpanStyle(color = lerp(activeColor.copy(alpha = 0.42f), activeColor, p))) { append(w.text) }
            if (wi < line.words.lastIndex) append(' ')
        }
    } else buildAnnotatedString { append(line.text) }
    val size = if (compact) (look.size * 0.75f).roundToInt() else look.size
    Text(
        text = text,
        style = ReGxType.lyric(size).copy(shadow = if (isActive && playing && look.glow) Shadow(activeColor.copy(alpha = 0.35f), blurRadius = 28f) else null),
        color = if (isActive) activeColor else White.copy(alpha = alpha),
        textAlign = if (look.align == LyricsAlign.CENTER) TextAlign.Center else TextAlign.Start,
        modifier = Modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(if (look.align == LyricsAlign.CENTER) 0.5f else 0f, 0.5f) }
            .then(if (blurDp > 0f) Modifier.blur(blurDp.dp) else Modifier)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() }, indication = null,
                onLongClick = { share?.invoke(line.text) },
            ) { onSeek(line.timeMs) }
            .padding(vertical = if (compact) 6.dp else 10.dp),
    )
}

@Composable
private fun PlainLyrics(text: String) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp)) {
        MonoLabel("Not synced · LRCLIB", color = White.copy(alpha = 0.6f))
        Spacer(Modifier.height(12.dp))
        Text(text, style = ReGxType.body16.copy(lineHeight = ReGxType.body16.lineHeight * 1.2f), color = White.copy(alpha = 0.88f))
        Spacer(Modifier.height(48.dp))
    }
}

/** Classic layout: the lyrics card under the controls, in the cover's colour. */
@Composable
private fun LyricsCard(synced: List<LyricLine>?, plain: String?, position: Long, playing: Boolean, palette: ArtworkPalette?, cfg: ThemeConfig, onFull: () -> Unit, onSeek: (Long) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(ReGxShapes.lg).background(palette?.surface ?: Color(0xFF1C1C2A))) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Lyrics", style = ReGxType.subhead, color = White, modifier = Modifier.weight(1f))
            IconButton(onClick = onFull) { Icon(Icons.Rounded.OpenInFull, "Full-screen lyrics", tint = White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp)) }
        }
        Box(Modifier.fillMaxWidth().height(380.dp)) {
            if (synced != null) SyncedLyrics(synced, position, playing, cfg, compact = true, onSeek = onSeek) else if (plain != null) PlainLyrics(plain)
        }
    }
}

// ---- Controls ---------------------------------------------------------------------------------

@Composable
private fun ControlsPanel(state: PlayerState, position: Long, container: AppContainer, cfg: ThemeConfig, showLyrics: Boolean, lyricsAvailable: Boolean, onToggleLyrics: () -> Unit, onQueue: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(White.copy(alpha = 0.07f)).padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 8.dp),
    ) {
        ControlsBlock(state, position, container, cfg)
        BottomRow(state, cfg, showLyrics, lyricsAvailable, onToggleLyrics, onQueue)
    }
}

@Composable
private fun ControlsBlock(state: PlayerState, position: Long, container: AppContainer, cfg: ThemeConfig) {
    val p = container.player
    val np = cfg.nowPlaying
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SeekBar(position, state.durationMs, np.seek, state.isPlaying) { p.seekTo(it) }
        Row(Modifier.fillMaxWidth()) {
            Text(formatDuration(position), style = ReGxType.mono11, color = White.copy(alpha = 0.6f))
            Spacer(Modifier.weight(1f))
            Text(formatDuration(state.durationMs), style = ReGxType.mono11, color = White.copy(alpha = 0.6f))
        }
        val playSize: Dp = when (np.controls) { ControlLayout.COMPACT -> 56.dp; ControlLayout.LARGE -> 84.dp; else -> 68.dp }
        val skipSize: Dp = when (np.controls) { ControlLayout.COMPACT -> 28.dp; ControlLayout.LARGE -> 40.dp; else -> 34.dp }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = if (np.controls == ControlLayout.COMPACT) Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally) else Arrangement.SpaceBetween) {
            if (np.showShuffleRepeat && np.controls != ControlLayout.COMPACT) IconButton(onClick = { p.toggleShuffle() }) { Icon(Icons.Rounded.Shuffle, "Shuffle", tint = if (state.shuffle) ReGx.colors.accent else White.copy(alpha = 0.5f)) }
            IconButton(onClick = { p.previous() }, modifier = Modifier.size(skipSize + 16.dp)) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = White, modifier = Modifier.size(skipSize)) }
            PlayButtonView(state, np.playButton, playSize) { p.toggle() }
            IconButton(onClick = { p.next() }, modifier = Modifier.size(skipSize + 16.dp)) { Icon(Icons.Rounded.SkipNext, "Next", tint = White, modifier = Modifier.size(skipSize)) }
            if (np.showShuffleRepeat && np.controls != ControlLayout.COMPACT) IconButton(onClick = { p.cycleRepeat() }) {
                Icon(if (state.repeat == Repeat.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat", tint = if (state.repeat == Repeat.OFF) White.copy(alpha = 0.5f) else ReGx.colors.accent)
            }
        }
    }
}

@Composable
private fun PlayButtonView(state: PlayerState, style: PlayButton, size: Dp, onClick: () -> Unit) {
    val c = ReGx.colors
    val (bg, fg) = when (style) {
        PlayButton.CIRCLE_WHITE -> White to Color(0xFF101014)
        PlayButton.CIRCLE_ACCENT, PlayButton.SQUIRCLE_ACCENT -> c.accent to c.onAccent
    }
    val shape = if (style == PlayButton.SQUIRCLE_ACCENT) RoundedCornerShape(size * 0.32f) else CircleShape
    Box(Modifier.size(size).clip(shape).background(bg).tappable(onClick), contentAlignment = Alignment.Center) {
        if (state.buffering && !state.isPlaying) CircularProgressIndicator(color = fg, strokeWidth = 2.dp, modifier = Modifier.size(size * 0.38f))
        else PlayPauseIcon(state.isPlaying, fg, Modifier.size(size * 0.5f))
    }
}

@Composable
private fun BottomRow(state: PlayerState, cfg: ThemeConfig, showLyrics: Boolean, lyricsAvailable: Boolean, onToggleLyrics: () -> Unit, onQueue: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (lyricsAvailable || showLyrics) IconButton(onClick = onToggleLyrics) {
            Icon(Icons.Rounded.Lyrics, "Lyrics", tint = White.copy(alpha = if (showLyrics && lyricsAvailable) 1f else 0.45f))
        } else Spacer(Modifier.size(48.dp))
        Spacer(Modifier.weight(1f))
        // "Next" only near the end of the song, when it's useful; otherwise the row stays quiet.
        val nearEnd = state.durationMs > 0 && state.durationMs - state.livePosition() < 20_000
        val next = if (state.shuffle || state.repeat == Repeat.ONE || !nearEnd) null else state.queue.getOrNull(state.index + 1)
        when {
            state.radioLoading -> MonoLabel("Finding similar songs…", color = White.copy(alpha = 0.6f))
            state.sleepAtMs != null -> {
                Icon(Icons.Rounded.Bedtime, null, tint = White.copy(alpha = 0.6f), modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(state.sleepAtMs)), style = ReGxType.mono11, color = White.copy(alpha = 0.6f))
            }
            // Up next, tappable: opens the queue.
            next != null -> Row(
                Modifier.weight(6f).clip(ReGxShapes.full).clickable(onClick = onQueue).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
            ) {
                MonoLabel("Next", color = White.copy(alpha = 0.55f))
                Spacer(Modifier.width(8.dp))
                Text("${next.title} · ${next.artist}", style = ReGxType.label13, color = White.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onQueue) { Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", tint = White.copy(alpha = 0.8f)) }
    }
}

/** Seek bar in three styles: thin line, thick rounded, or a wave that moves while playing. Tap or drag to seek. */
@Composable
private fun SeekBar(positionMs: Long, durationMs: Long, style: SeekStyle, playing: Boolean, onSeek: (Long) -> Unit) {
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val fraction = dragFraction ?: if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val motion = ReGx.motion
    val phase = if (style == SeekStyle.WAVE && playing && motion.enabled) {
        val t = rememberInfiniteTransition(label = "wave")
        t.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "phase").value
    } else 0f
    val trackH = when (style) { SeekStyle.LINE -> 2.dp; SeekStyle.THICK -> 5.dp; SeekStyle.WAVE -> 3.dp }
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(24.dp)
            .pointerInput(durationMs) { detectTapGestures { o -> if (durationMs > 0) onSeek((o.x / size.width * durationMs).toLong()) } }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { dragFraction?.let { if (durationMs > 0) onSeek((it * durationMs).toLong()) }; dragFraction = null },
                    onDragCancel = { dragFraction = null },
                ) { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(trackH).clip(CircleShape).background(White.copy(alpha = 0.22f)))
        if (style == SeekStyle.WAVE) {
            Canvas(Modifier.fillMaxWidth(fraction).height(16.dp)) {
                val path = Path()
                val amp = if (playing) size.height * 0.28f else 0f
                val wl = 22.dp.toPx()
                var x = 0f
                path.moveTo(0f, size.height / 2)
                while (x <= size.width) { path.lineTo(x, size.height / 2 + amp * sin(x / wl * 2 * PI.toFloat() - phase)); x += 2f }
                drawPath(path, White, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
        } else Box(Modifier.fillMaxWidth(fraction).height(trackH).clip(CircleShape).background(White))
        val thumb = when {
            dragFraction != null -> 16.dp
            style == SeekStyle.THICK -> 0.dp
            else -> 12.dp
        }
        if (thumb > 0.dp) Box(Modifier.offset(x = (maxWidth - thumb) * fraction).size(thumb).clip(CircleShape).background(White))
    }
}

// ---- Queue -------------------------------------------------------------------------------------

/** Up next: drag the handle to reorder, tap to jump, ✕ to remove. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(state: PlayerState, container: AppContainer, onDismiss: () -> Unit) {
    val c = ReGx.colors
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val list = rememberLazyListState(initialFirstVisibleItemIndex = (state.index - 1).coerceAtLeast(0))
    var items by remember(state.queue) { mutableStateOf(state.queue.mapIndexed { i, t -> i to t }) }
    val reorder = rememberReorderableLazyListState(list) { from, to ->
        items = items.toMutableList().apply { add(to.index, removeAt(from.index)) }
        container.player.move(from.index, to.index)
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = c.bg, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Up next", style = ReGxType.heading, color = c.text, modifier = Modifier.weight(1f))
            MonoLabel("${state.queue.size} songs")
        }
        LazyColumn(state = list, modifier = Modifier.fillMaxHeight(0.7f)) {
            itemsIndexed(items, key = { _, (orig, t) -> "$orig/${t.id}" }) { i, (_, t) ->
                ReorderableItem(reorder, key = "${items[i].first}/${t.id}") { dragging ->
                    val current = t.id == state.current?.id && i == state.index
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(ReGxShapes.md)
                            .background(if (dragging) c.surfaceStrong else if (current) c.accentSubtle else Color.Transparent)
                            .clickable { container.player.skipTo(i) }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Artwork(t.artworkUri, t.title, Modifier.size(44.dp), size = 44.dp)
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = ReGxType.label14, color = if (current) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!current) IconButton(onClick = { container.player.removeAt(i) }) { Icon(Icons.Rounded.Close, "Remove", tint = c.textDim, modifier = Modifier.size(18.dp)) }
                        Icon(Icons.Rounded.DragHandle, "Reorder", tint = c.textDim, modifier = Modifier.draggableHandle().padding(8.dp))
                    }
                }
            }
        }
    }
}
