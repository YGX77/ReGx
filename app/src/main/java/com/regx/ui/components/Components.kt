package com.regx.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.regx.customization.ArtShape
import com.regx.model.Track
import com.regx.model.formatDuration
import com.regx.source.youtube.YouTubeParsing
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch

// ---- Basics -----------------------------------------------------------------------------------

/** Two-letter monogram for the no-cover fallback tile. */
fun monogram(text: String): String {
    val words = text.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    return when {
        words.size >= 2 -> "${words[0][0]}${words[1][0]}"
        words.size == 1 -> words[0].take(2)
        else -> "♪"
    }.uppercase()
}

/** Shrinks slightly while pressed (Animations › press feedback). */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource): Modifier {
    val motion = ReGx.motion
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) motion.pressScale else 1f, motion.spring(), label = "press")
    return if (motion.pressFeedback) graphicsLayer { scaleX = scale; scaleY = scale } else this
}

/** Click + press feedback in one. */
@Composable
fun Modifier.tappable(onClick: () -> Unit, onLongClick: (() -> Unit)? = null): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this.pressScale(interaction).then(
        if (onLongClick != null) Modifier.combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = onLongClick)
        else Modifier.clickable(interactionSource = interaction, indication = null, onClick = onClick)
    )
}

/**
 * Cover shape. Corners are a share of the cover's size, so a choice looks the same on a 54 dp
 * thumbnail and a full-width cover; ROUNDED follows the Appearance corner roundness.
 */
@Composable
fun artShape(shape: ArtShape): Shape {
    val scale = ReGx.config.appearance.cornerScale
    return when (shape) {
        ArtShape.SQUARE -> RectangleShape
        ArtShape.ROUNDED -> remember(scale) { RoundedCornerShape(percent = (7 * scale).roundToInt().coerceIn(0, 50)) }
        ArtShape.SQUIRCLE -> SquircleShape
        ArtShape.CIRCLE -> CircleShape
    }
}

/** Superellipse (|x|^n + |y|^n = 1, n = 4): the iOS-icon "squircle", clearly different from a rounded square. */
object SquircleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val a = size.width / 2f
        val b = size.height / 2f
        val steps = 96
        for (i in 0..steps) {
            val t = i * (2 * PI / steps)
            val ct = cos(t); val st = sin(t)
            val x = a + a * sign(ct) * abs(ct).pow(0.5)
            val y = b + b * sign(st) * abs(st).pow(0.5)
            if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Cover art. Requests an image sized for [size] (YouTube serves many sizes), shows a gradient
 * monogram tile when there is none, and an accent-gradient tile with [solid].
 */
@Composable
fun Artwork(
    uri: String?,
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = ReGxShapes.sm,
    size: Dp = 56.dp,
    solid: Boolean = false,
    icon: ImageVector? = null,
) {
    val c = ReGx.colors
    val px = with(LocalDensity.current) { size.roundToPx() }
    val sized = remember(uri, px) { YouTubeParsing.sized(uri, (px * 1.25f).toInt().coerceIn(120, 1200)) }
    val fallback: @Composable () -> Unit = {
        Box(
            // Flat colour: the accent for the one "solid" tile (Liked Songs), a soft tint otherwise.
            Modifier.fillMaxSize().background(if (solid) c.accent else c.accentSubtle),
            contentAlignment = Alignment.Center,
        ) {
            if (icon != null) Icon(icon, null, tint = if (solid) c.onAccent else c.accent, modifier = Modifier.fillMaxSize(0.42f))
            else Text(monogram(label), style = ReGxType.mono11, color = if (solid) c.onAccent else c.accent)
        }
    }
    Box(modifier.clip(shape)) {
        if (sized == null || solid) fallback()
        else SubcomposeAsyncImage(
            model = sized, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = { Box(Modifier.fillMaxSize().background(c.surface)) },
            error = { fallback() },
        )
    }
}

/** 2×2 cover mosaic for playlists (falls back to a single cover or the monogram tile). */
@Composable
fun Mosaic(urls: List<String?>, label: String, modifier: Modifier = Modifier, shape: Shape = ReGxShapes.sm, size: Dp = 56.dp) {
    val distinct = urls.filterNotNull().distinct()
    if (distinct.size < 4) { Artwork(distinct.firstOrNull(), label, modifier, shape, size); return }
    Column(modifier.clip(shape)) {
        for (row in 0..1) Row(Modifier.weight(1f)) {
            for (col in 0..1) Artwork(distinct[row * 2 + col], label, Modifier.weight(1f).fillMaxHeight(), RoundedCornerShape(0.dp), size / 2)
        }
    }
}

/** The three-bar equaliser that marks the playing track (static when animations are off or paused). */
@Composable
fun EqualizerBars(playing: Boolean, color: Color, modifier: Modifier = Modifier.size(14.dp)) {
    val motion = ReGx.motion
    val anim = motion.equalizer && playing
    val t = rememberInfiniteTransition(label = "eq")
    val bars = listOf(520, 380, 640).mapIndexed { i, d ->
        if (anim) t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(d), RepeatMode.Reverse), label = "eq$i").value
        else listOf(0.55f, 0.9f, 0.4f)[i]
    }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
        bars.forEach { h -> Box(Modifier.weight(1f).fillMaxHeight(h).clip(RoundedCornerShape(1.dp)).background(color)) }
    }
}

@Composable
/**
 * Small metadata line ("Playlist · 24 songs", "Recent searches"): sentence case in the UI font.
 * (It used to be forced capitals in a monospaced face; the mono font now stays where it is honest:
 * durations and other tabular numbers.)
 */
fun MonoLabel(text: String, modifier: Modifier = Modifier, color: Color = ReGx.colors.textMuted, style: TextStyle = ReGxType.meta) =
    Text(text, style = style, color = color, modifier = modifier, maxLines = 1, overflow = TextOverflow.Ellipsis)

// ---- Buttons ------------------------------------------------------------------------------------

/** Small accent-subtle button (replaces bare text links). */
@Composable
fun TintButton(label: String, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = ReGx.colors
    Row(
        Modifier.clip(ReGxShapes.md).background(c.accentSubtle).tappable(onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.accent, modifier = Modifier.size(16.dp))
        Text(label, style = ReGxType.label13, color = c.accent)
    }
}

@Composable
fun PrimaryButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Row(
        modifier.clip(ReGxShapes.full).background(c.accent).tappable(onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(18.dp))
        Text(label, style = ReGxType.label14.copy(fontWeight = FontWeight.SemiBold), color = c.onAccent)
    }
}

@Composable
fun SecondaryButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Row(
        modifier.clip(ReGxShapes.full).background(c.accentSubtle).tappable(onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.accent, modifier = Modifier.size(18.dp))
        Text(label, style = ReGxType.label14, color = c.accent)
    }
}

/** The big round play button of album/playlist headers. */
@Composable
fun PlayCircle(playing: Boolean, onClick: () -> Unit, size: Dp = 56.dp, color: Color = ReGx.colors.accent, iconColor: Color = ReGx.colors.onAccent) {
    Box(Modifier.size(size).clip(CircleShape).background(color).tappable(onClick), contentAlignment = Alignment.Center) {
        PlayPauseIcon(playing, iconColor, Modifier.size(size * 0.5f))
    }
}

/** Play/pause glyph; morphs (scale + fade) when Animations › play button is on. */
@Composable
fun PlayPauseIcon(playing: Boolean, tint: Color, modifier: Modifier = Modifier) {
    val motion = ReGx.motion
    if (!motion.playButtonMorph) {
        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", tint = tint, modifier = modifier)
        return
    }
    androidx.compose.animation.AnimatedContent(
        targetState = playing,
        transitionSpec = {
            (androidx.compose.animation.scaleIn(motion.spring(), initialScale = 0.6f) + androidx.compose.animation.fadeIn(motion.tween(150))) togetherWith
                (androidx.compose.animation.scaleOut(motion.tween(120), targetScale = 0.6f) + androidx.compose.animation.fadeOut(motion.tween(120)))
        },
        label = "playpause",
    ) { p -> Icon(if (p) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (p) "Pause" else "Play", tint = tint, modifier = modifier) }
}

// ---- Chips, tabs, fields ------------------------------------------------------------------------

@Composable
fun Tag(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = ReGx.colors
    Box(
        Modifier.clip(ReGxShapes.full).background(if (selected) c.accent else c.surface).tappable(onClick).padding(horizontal = 14.dp, vertical = 8.dp)
    ) { Text(label, style = ReGxType.label13, color = if (selected) c.onAccent else c.text) }
}

@Composable
fun TagRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(modifier, contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(labels.size) { i -> Tag(labels[i], i == selected) { onSelect(i) } }
    }
}

@Composable
fun UnderlineTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Row(modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        labels.forEachIndexed { i, l ->
            Column(Modifier.clickable { onSelect(i) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(l, style = ReGxType.label14, color = if (i == selected) c.accent else c.textMuted, modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp))
                Box(Modifier.height(2.dp).width(if (i == selected) 40.dp else 0.dp).background(c.accent, ReGxShapes.full))
            }
        }
    }
}

/** Spotify-style search box: high-contrast fill (light on dark themes) with dark text. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val c = ReGx.colors
    val fill = if (c.isDark) Color(0xFFF2F2F5) else c.surface
    val ink = Color(0xFF16161B)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).height(48.dp).clip(ReGxShapes.md).background(fill).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Rounded.Search, null, tint = ink, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text(placeholder, style = ReGxType.label14, color = ink.copy(alpha = 0.6f))
            BasicTextField(
                value = value, onValueChange = onValueChange, singleLine = true,
                textStyle = ReGxType.label14.copy(color = ink), cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
        }
        if (value.isNotEmpty()) Icon(Icons.Rounded.Close, "Clear", tint = ink, modifier = Modifier.size(20.dp).clickable { onValueChange("") })
    }
}

// ---- Bars & headers ---------------------------------------------------------------------------

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}, modifier: Modifier = Modifier, subtitle: String? = null) {
    val c = ReGx.colors
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.heading, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            // A quiet line under the title (no shouty mono eyebrow above it).
            if (subtitle != null) Text(subtitle, style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (action != null) Row(
            Modifier.clip(ReGxShapes.sm).clickable(onClick = onAction).padding(start = 8.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(action, style = ReGxType.label14, color = c.accent)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.text) }
        Text(title, style = ReGxType.label14, color = c.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        actions()
    }
}

// ---- Tracks -----------------------------------------------------------------------------------

/** Actions offered on a track (long-press or ⋮ menu). */
data class TrackActions(
    val onPlayNext: (Track) -> Unit,
    val onAddToQueue: (Track) -> Unit,
    val onToggleLike: (Track) -> Unit,
    val onAddToPlaylist: (Track) -> Unit,
    val onStartRadio: ((Track) -> Unit)? = null,
    val onGoToAlbum: ((Track) -> Unit)? = null,
    val onGoToArtist: ((Track) -> Unit)? = null,
    val onRemove: ((Track) -> Unit)? = null,
    val isLiked: (Track) -> Boolean,
    /** Offline downloads: null status = not downloaded. */
    val downloadStatus: (Track) -> com.regx.playback.Downloads.Status? = { null },
    val canDownload: (Track) -> Boolean = { false },
    val onDownload: (Track) -> Unit = {},
    val onRemoveDownload: (Track) -> Unit = {},
    /** Copy a downloaded song to the phone's Music folder. */
    val onSaveFile: (Track) -> Unit = {},
)

/**
 * Track row: [index] or art · title/artist · duration · ⋮. The playing row shows the equaliser in
 * accent. Swipe right to play next; long-press or ⋮ for more.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    playing: Boolean,
    onClick: () -> Unit,
    actions: TrackActions?,
    index: Int? = null,
    showArt: Boolean = true,
    isPlayingNow: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val c = ReGx.colors
    var menu by remember { mutableStateOf(false) }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    Box(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        if (offset.value > 4f) Row(
            Modifier.matchParentSize().clip(ReGxShapes.md).background(c.accentSubtle).padding(start = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.SkipNext, null, tint = c.accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp)); Text("Play next", style = ReGxType.label13, color = c.accent)
        }
        Row(
            Modifier
                .graphicsLayer { translationX = offset.value }
                .pressScale(interaction)
                .clip(ReGxShapes.md)
                .background(if (offset.value > 4f) c.bg else Color.Transparent)
                .combinedClickable(interactionSource = interaction, indication = null, onClick = onClick, onLongClick = {
                    if (actions != null) { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true }
                })
                .pointerInput(actions) {
                    if (actions == null) return@pointerInput
                    val threshold = 72.dp.toPx()
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (offset.value > threshold) { actions.onPlayNext(track); haptics.performHapticFeedback(HapticFeedbackType.Confirm) }
                                offset.animateTo(0f)
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    ) { _, drag -> scope.launch { offset.snapTo((offset.value + drag).coerceIn(0f, threshold * 1.4f)) } }
                }
                .padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (index != null) {
                Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
                    if (playing) EqualizerBars(isPlayingNow, c.accent)
                    else Text("$index", style = ReGxType.mono13, color = c.textDim)
                }
            }
            if (showArt) Box {
                Artwork(track.artworkUri, track.title, Modifier.size(48.dp), size = 48.dp)
                if (playing && index == null) Box(Modifier.matchParentSize().clip(ReGxShapes.sm).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                    EqualizerBars(isPlayingNow, Color.White)
                }
            }
            Column(Modifier.weight(1f)) {
                Text(track.title, style = ReGxType.label14, color = if (playing) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (actions?.downloadStatus?.invoke(track)) {
                        com.regx.playback.Downloads.Status.DONE ->
                            Icon(Icons.Rounded.DownloadForOffline, "Downloaded", tint = c.accent, modifier = Modifier.padding(end = 4.dp).size(14.dp))
                        com.regx.playback.Downloads.Status.DOWNLOADING, com.regx.playback.Downloads.Status.QUEUED ->
                            CircularProgressIndicator(color = c.accent, strokeWidth = 1.5.dp, modifier = Modifier.padding(end = 6.dp).size(11.dp))
                        else -> if (track.source == com.regx.model.Source.LOCAL)
                            Icon(Icons.Rounded.PhoneAndroid, "On this phone", tint = c.textDim, modifier = Modifier.padding(end = 4.dp).size(14.dp))
                    }
                    Text(track.artist, style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Text(formatDuration(track.durationMs), style = ReGxType.mono11, color = c.textDim)
            if (actions != null) Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.size(44.dp)) { Icon(Icons.Rounded.MoreVert, "More options for ${track.title}", tint = c.textDim, modifier = Modifier.size(20.dp)) }
                TrackMenu(track, menu, { menu = false }, actions)
            } else Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
fun TrackMenu(track: Track, expanded: Boolean, onDismiss: () -> Unit, actions: TrackActions) {
    val c = ReGx.colors
    DropdownMenu(expanded, onDismiss, shape = ReGxShapes.md, containerColor = c.surfaceStrong) {
        @Composable
        fun item(label: String, icon: ImageVector, act: () -> Unit) = DropdownMenuItem(
            text = { Text(label, style = ReGxType.label14, color = c.text) },
            leadingIcon = { Icon(icon, null, tint = c.textMuted) },
            onClick = { onDismiss(); act() },
        )
        // Grouped, so the list reads as three short sets instead of one long one:
        // play it · keep it · go somewhere.
        item("Play next", Icons.Rounded.SkipNext) { actions.onPlayNext(track) }
        item("Add to queue", Icons.AutoMirrored.Rounded.QueueMusic) { actions.onAddToQueue(track) }
        if (track.source == com.regx.model.Source.YOUTUBE) actions.onStartRadio?.let { radio -> item("Start radio", Icons.Rounded.Radio) { radio(track) } }
        HorizontalDivider(color = c.border)
        val liked = actions.isLiked(track)
        item(if (liked) "Remove from Liked" else "Like", if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder) { actions.onToggleLike(track) }
        item("Add to playlist", Icons.AutoMirrored.Rounded.PlaylistAdd) { actions.onAddToPlaylist(track) }
        if (actions.canDownload(track)) when (actions.downloadStatus(track)) {
            com.regx.playback.Downloads.Status.DONE -> {
                item("Remove download", Icons.Rounded.DownloadForOffline) { actions.onRemoveDownload(track) }
                item("Save to phone as file", Icons.Rounded.SaveAlt) { actions.onSaveFile(track) }
            }
            com.regx.playback.Downloads.Status.DOWNLOADING, com.regx.playback.Downloads.Status.QUEUED -> item("Cancel download", Icons.Rounded.Close) { actions.onRemoveDownload(track) }
            else -> item("Download", Icons.Rounded.Download) { actions.onDownload(track) }
        }
        val toArtist = if (track.source == com.regx.model.Source.YOUTUBE && track.artist.isNotBlank()) actions.onGoToArtist else null
        val toAlbum = if (track.albumId != null) actions.onGoToAlbum else null
        if (toArtist != null || toAlbum != null) HorizontalDivider(color = c.border)
        toArtist?.let { go -> item("Go to artist", Icons.Rounded.Person) { go(track) } }
        toAlbum?.let { go -> item("Go to album", Icons.Rounded.Album) { go(track) } }
        actions.onRemove?.let { rm -> HorizontalDivider(color = c.border); item("Remove", Icons.Rounded.Close) { rm(track) } }
    }
}

// ---- Cards & rows -------------------------------------------------------------------------------

@Composable
fun ListRow(
    title: String,
    subtitle: String,
    artUri: String?,
    onClick: () -> Unit,
    solidArt: Boolean = false,
    artIcon: ImageVector? = null,
    artShape: Shape = ReGxShapes.sm,
    artSize: Dp = 56.dp,
    mosaic: List<String?>? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val c = ReGx.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(ReGxShapes.md).tappable(onClick).padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (mosaic != null) Mosaic(mosaic, title, Modifier.size(artSize), artShape, artSize)
        else Artwork(artUri, title, Modifier.size(artSize), artShape, artSize, solid = solidArt, icon = artIcon)
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.label14, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = ReGxType.body14, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

/** Shelf card: square cover with bold title and a muted line under it. */
@Composable
fun AlbumCard(
    title: String,
    meta: String,
    artUri: String?,
    onClick: () -> Unit,
    width: Dp = 140.dp,
    shape: Shape = ReGxShapes.md,
    overlay: @Composable (BoxScope.() -> Unit)? = null,
    mosaic: List<String?>? = null,
) {
    val c = ReGx.colors
    Column(Modifier.width(width).tappable(onClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(width)) {
            if (mosaic != null) Mosaic(mosaic, title, Modifier.fillMaxSize(), shape, width)
            else Artwork(artUri, title, Modifier.fillMaxSize(), shape, width)
            overlay?.invoke(this)
        }
        Column {
            Text(title, style = ReGxType.label13.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (meta.isNotBlank()) Text(meta, style = ReGxType.body14.copy(fontSize = ReGxType.caption.fontSize * 1.15f), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Compact shortcut tile for the Home grid. */
@Composable
fun QuickTile(title: String, artUri: String?, onClick: () -> Unit, modifier: Modifier = Modifier, solid: Boolean = false, icon: ImageVector? = null, background: Color = ReGx.colors.surface, mosaic: List<String?>? = null) {
    val c = ReGx.colors
    Row(
        modifier.height(56.dp).clip(ReGxShapes.sm).background(background).tappable(onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (mosaic != null) Mosaic(mosaic, title, Modifier.size(56.dp), RoundedCornerShape(0.dp), 56.dp)
        else Artwork(artUri, title, Modifier.size(56.dp), RoundedCornerShape(0.dp), 56.dp, solid = solid, icon = icon)
        Text(title, style = ReGxType.label13.copy(fontWeight = FontWeight.SemiBold), color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 10.dp))
    }
}

@Composable
fun EmptyState(title: String, body: String? = null, action: Pair<String, () -> Unit>? = null) {
    val c = ReGx.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = ReGxType.subhead, color = c.text, textAlign = TextAlign.Center)
        if (body != null) Text(body, style = ReGxType.body14, color = c.textMuted, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(8.dp)); TintButton(action.first, onClick = action.second) }
    }
}

/** Placeholder card while a shelf loads. */
@Composable
fun SkeletonCard(width: Dp) {
    val c = ReGx.colors
    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(width).clip(ReGxShapes.md).background(c.surface))
        Box(Modifier.width(width * 0.8f).height(12.dp).clip(ReGxShapes.sm).background(c.surface))
        Box(Modifier.width(width * 0.5f).height(10.dp).clip(ReGxShapes.sm).background(c.surface))
    }
}

fun Modifier.horizontalSwipe(onLeft: () -> Unit, onRight: () -> Unit, threshold: Dp = 64.dp): Modifier = pointerInput(Unit) {
    var total = 0f
    val t = threshold.toPx()
    detectHorizontalDragGestures(
        onDragStart = { total = 0f },
        onDragEnd = { if (total < -t) onLeft() else if (total > t) onRight() },
    ) { _, d -> total += d }
}

/** Square box helper. */
fun Modifier.square() = aspectRatio(1f)
