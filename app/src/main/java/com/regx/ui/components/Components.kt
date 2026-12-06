package com.regx.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.SubcomposeAsyncImage
import com.regx.model.Track
import com.regx.model.formatDuration
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import kotlinx.coroutines.launch

/** Two-letter monogram for the no-cover fallback tile. */
fun monogram(text: String): String {
    val words = text.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    return when {
        words.size >= 2 -> "${words[0][0]}${words[1][0]}"
        words.size == 1 -> words[0].take(2)
        else -> "♪"
    }.uppercase()
}

/** Cover art with the design's fallback: an accent-subtle tile with a mono monogram (or solid accent when [solid]). */
@Composable
fun Artwork(
    uri: String?,
    label: String,
    modifier: Modifier = Modifier,
    shape: Shape = ReGxShapes.sm,
    solid: Boolean = false,
) {
    val c = ReGx.colors
    val fallback: @Composable () -> Unit = {
        Box(
            Modifier.fillMaxSize().background(if (solid) c.accent else c.accentSubtle),
            contentAlignment = Alignment.Center,
        ) { Text(monogram(label), style = ReGxType.mono11, color = if (solid) c.onAccent else c.accent) }
    }
    Box(modifier.clip(shape)) {
        if (uri == null) fallback()
        else SubcomposeAsyncImage(
            model = uri, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = { Box(Modifier.fillMaxSize().background(c.surface)) },
            error = { fallback() },
        )
    }
}

@Composable
fun SectionHeader(title: String, action: String? = null, onAction: () -> Unit = {}, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = ReGxType.subhead, color = c.text, modifier = Modifier.weight(1f))
        if (action != null) TintButton(action, onClick = onAction)
    }
}

/** Small accent-subtle button (the design's replacement for bare text links). */
@Composable
fun TintButton(label: String, icon: ImageVector? = null, onClick: () -> Unit) {
    val c = ReGx.colors
    Row(
        Modifier.clip(ReGxShapes.md).background(c.accentSubtle).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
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
        modifier.clip(ReGxShapes.md).background(c.accent).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.onAccent, modifier = Modifier.size(18.dp))
        Text(label, style = ReGxType.label14.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), color = c.onAccent)
    }
}

@Composable
fun SecondaryButton(label: String, icon: ImageVector?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Row(
        modifier.clip(ReGxShapes.md).background(c.accentSubtle).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = c.accent, modifier = Modifier.size(18.dp))
        Text(label, style = ReGxType.label14, color = c.accent)
    }
}

@Composable
fun Tag(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = ReGx.colors
    Box(
        Modifier.clip(ReGxShapes.md).background(if (selected) c.accent else c.surface).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp)
    ) { Text(label, style = ReGxType.label13, color = if (selected) c.onAccent else c.textMuted) }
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
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    // Focus ring: 2px accent, 2px offset (from the design system).
    Box(
        modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .then(if (focused) Modifier.border(2.dp, c.accent, ReGxShapes.lg) else Modifier)
            .padding(4.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().height(44.dp).clip(ReGxShapes.md).background(if (focused) c.bg else c.surface).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Search, null, tint = c.textDim, modifier = Modifier.size(18.dp))
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text(placeholder, style = ReGxType.body14, color = c.textDim)
                BasicTextField(
                    value = value, onValueChange = onValueChange, singleLine = true,
                    textStyle = ReGxType.body14.copy(color = c.text), cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch() }),
                    interactionSource = interaction,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
                )
            }
            if (value.isNotEmpty()) Icon(Icons.Rounded.Close, "Clear", tint = c.textDim, modifier = Modifier.size(18.dp).clickable { onValueChange("") })
        }
    }
}

@Composable
fun AppBar(title: String, actionIcon: ImageVector? = null, actionLabel: String? = null, onAction: () -> Unit = {}) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().height(56.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = ReGxType.title, color = c.text, modifier = Modifier.weight(1f))
        if (actionIcon != null) IconButton(onClick = onAction) { Icon(actionIcon, actionLabel, tint = c.text) }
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

/** Actions offered on a track (long-press menu). */
data class TrackActions(
    val onPlayNext: (Track) -> Unit,
    val onAddToQueue: (Track) -> Unit,
    val onToggleLike: (Track) -> Unit,
    val onAddToPlaylist: (Track) -> Unit,
    val onStartRadio: ((Track) -> Unit)? = null,
    val onGoToAlbum: ((Track) -> Unit)? = null,
    val onRemove: ((Track) -> Unit)? = null,
    val isLiked: (Track) -> Boolean,
)

/**
 * Dense track row: [index] · art · title/artist · duration. Playing = accent-subtle row and accent title.
 * Swipe right to play next; long-press for more.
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
    modifier: Modifier = Modifier,
) {
    val c = ReGx.colors
    var menu by remember { mutableStateOf(false) }
    val offset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    Box(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        // Revealed behind the row while swiping.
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
                .clip(ReGxShapes.md)
                .background(if (playing) c.accentSubtle else if (offset.value > 4f) c.bg else Color.Transparent)
                .combinedClickable(onClick = onClick, onLongClick = { if (actions != null) { haptics.performHapticFeedback(HapticFeedbackType.LongPress); menu = true } })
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
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (index != null) {
                Box(Modifier.width(18.dp), contentAlignment = Alignment.CenterStart) {
                    if (playing) Icon(Icons.Rounded.PlayArrow, null, tint = c.accent, modifier = Modifier.size(16.dp))
                    else Text("%02d".format(index), style = ReGxType.mono11, color = c.textDim)
                }
            }
            if (showArt) Artwork(track.artworkUri, track.title, Modifier.size(40.dp))
            Column(Modifier.weight(1f)) {
                Text(track.title, style = ReGxType.label14, color = if (playing) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, style = ReGxType.label13.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(formatDuration(track.durationMs), style = ReGxType.mono11, color = if (playing) c.accent else c.textDim)
        }
        if (actions != null) TrackMenu(track, menu, { menu = false }, actions)
    }
}

@Composable
fun TrackMenu(track: Track, expanded: Boolean, onDismiss: () -> Unit, actions: TrackActions) {
    val c = ReGx.colors
    DropdownMenu(expanded, onDismiss, shape = ReGxShapes.md, containerColor = c.surface) {
        @Composable
        fun item(label: String, icon: ImageVector, act: () -> Unit) = DropdownMenuItem(
            text = { Text(label, style = ReGxType.label14, color = c.text) },
            leadingIcon = { Icon(icon, null, tint = c.textMuted) },
            onClick = { onDismiss(); act() },
        )
        actions.onStartRadio?.let { radio -> item("Start radio", Icons.Rounded.Radio) { radio(track) } }
        item("Play next", Icons.Rounded.SkipNext) { actions.onPlayNext(track) }
        item("Add to queue", Icons.AutoMirrored.Rounded.QueueMusic) { actions.onAddToQueue(track) }
        val liked = actions.isLiked(track)
        item(if (liked) "Remove from Liked" else "Like", if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder) { actions.onToggleLike(track) }
        item("Add to playlist", Icons.AutoMirrored.Rounded.PlaylistAdd) { actions.onAddToPlaylist(track) }
        actions.onGoToAlbum?.let { go -> if (track.albumId != null) item("Go to album", Icons.Rounded.Album) { go(track) } }
        actions.onRemove?.let { rm -> HorizontalDivider(color = c.border); item("Remove", Icons.Rounded.Close) { rm(track) } }
    }
}

@Composable
fun ListRow(title: String, subtitle: String, artUri: String?, onClick: () -> Unit, solidArt: Boolean = false, trailing: @Composable (() -> Unit)? = null) {
    val c = ReGx.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp).clip(ReGxShapes.md).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(artUri, title, Modifier.size(48.dp), solid = solidArt)
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.label14, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = ReGxType.label13.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal), color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

@Composable
fun AlbumCard(title: String, meta: String, artUri: String?, onClick: () -> Unit, width: Dp = 132.dp) {
    val c = ReGx.colors
    Column(Modifier.width(width).clip(ReGxShapes.md).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Artwork(artUri, title, Modifier.size(width), shape = ReGxShapes.lg)
        Column {
            Text(title, style = ReGxType.label13, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = ReGxType.caption, color = c.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun QuickTile(title: String, artUri: String?, onClick: () -> Unit, modifier: Modifier = Modifier, solid: Boolean = false) {
    val c = ReGx.colors
    Row(
        modifier.height(52.dp).clip(ReGxShapes.lg).background(c.surface).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Artwork(artUri, title, Modifier.size(52.dp), shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp), solid = solid)
        Text(title, style = ReGxType.label13, color = c.text, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp))
    }
}

@Composable
fun EmptyState(title: String, body: String? = null, action: Pair<String, () -> Unit>? = null) {
    val c = ReGx.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = ReGxType.subhead, color = c.text)
        if (body != null) Text(body, style = ReGxType.body14, color = c.textMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(8.dp)); TintButton(action.first, onClick = action.second) }
    }
}

@Composable
fun MonoLabel(text: String, modifier: Modifier = Modifier, color: Color = ReGx.colors.textDim, style: TextStyle = ReGxType.mono11) =
    Text(text.uppercase(), style = style, color = color, modifier = modifier)

fun Modifier.horizontalSwipe(onLeft: () -> Unit, onRight: () -> Unit, threshold: Dp = 64.dp): Modifier = pointerInput(Unit) {
    var total = 0f
    val t = threshold.toPx()
    detectHorizontalDragGestures(
        onDragStart = { total = 0f },
        onDragEnd = { if (total < -t) onLeft() else if (total > t) onRight() },
    ) { _, d -> total += d }
}
