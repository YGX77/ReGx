package com.regx.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.regx.customization.ArtPosition
import com.regx.customization.ArtShape
import com.regx.customization.MiniColor
import com.regx.customization.MiniLayout
import com.regx.customization.ProgressStyle
import com.regx.customization.ThemeConfig
import com.regx.playback.PlayerState
import com.regx.ui.color.ArtworkPalette
import com.regx.ui.components.Artwork
import com.regx.ui.components.PlayPauseIcon
import com.regx.ui.components.artShape
import com.regx.ui.components.pressScale
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import com.regx.ui.theme.glassSurface
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch

/**
 * The mini player, in four layouts (Floating card, Full bar, Pill, Minimal), each shaped by the
 * Mini-player settings: art position/size/shape, buttons, progress style, colour source, glass,
 * height, margin and corner radius. Swipe ←/→ to skip, ↑ (or tap) to open the player.
 */
@Composable
fun MiniPlayer(
    state: PlayerState,
    liked: Boolean,
    cfg: ThemeConfig,
    palette: ArtworkPalette?,
    haze: HazeState?,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onLike: () -> Unit,
    artModifier: Modifier = Modifier,
) {
    val t = state.current ?: return
    val c = ReGx.colors
    val m = cfg.miniPlayer
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }

    val base = when (m.color) {
        MiniColor.ARTWORK -> if (cfg.appearance.dynamicColors) palette?.surface ?: c.surfaceStrong else c.surfaceStrong
        MiniColor.GLASS -> if (c.isDark) Color(0xFF15151C) else Color(0xFFF4F4F7)
        MiniColor.ACCENT -> c.accentSubtle
        MiniColor.SURFACE -> c.surfaceStrong
    }
    val ink = if (base.luminance() < 0.4f) Color.White else Color(0xFF111116)
    val inkMuted = ink.copy(alpha = 0.68f)
    val buttonTint = if (m.color == MiniColor.ACCENT) c.accent else ink

    val layout = m.layout
    val shape = when (layout) {
        MiniLayout.BAR -> RoundedCornerShape(0.dp)
        MiniLayout.PILL -> CircleShape
        else -> ReGxShapes.r(m.cornerRadius)
    }
    val outer = if (layout == MiniLayout.BAR) 0.dp else m.margin.dp
    val height = if (layout == MiniLayout.PILL) minOf(m.height, 58).dp else m.height.dp
    val progress = if (state.durationMs > 0) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    val showArt = layout != MiniLayout.MINIMAL && m.artPosition != ArtPosition.HIDDEN
    val art: @Composable () -> Unit = {
        Artwork(
            t.artworkUri, t.title,
            artModifier.size((if (layout == MiniLayout.PILL) minOf(m.artSize, 42) else m.artSize).dp),
            if (layout == MiniLayout.PILL) CircleShape else artShape(m.artShape).let { if (m.artShape == ArtShape.ROUNDED) ReGxShapes.sm else it },
            m.artSize.dp,
        )
    }

    Box(
        Modifier
            .padding(horizontal = outer, vertical = if (layout == MiniLayout.BAR) 0.dp else 4.dp)
            .fillMaxWidth()
            .height(height)
            .graphicsLayer { translationX = drag.value }
            .pressScale(interaction)
            .glassSurface(haze, cfg, cfg.glass.miniPlayer, base, shape, c.isDark)
            .clickable(interactionSource = interaction, indication = null, onClick = onOpen)
            .then(
                if (m.swipeGestures) Modifier.pointerInput(Unit) {
                    var dx = 0f; var dy = 0f
                    detectDragGestures(
                        onDragStart = { dx = 0f; dy = 0f },
                        onDragEnd = {
                            val limit = 64.dp.toPx()
                            when {
                                dy < -limit && kotlin.math.abs(dy) > kotlin.math.abs(dx) -> onOpen()
                                dx < -limit -> onNext()
                                dx > limit -> onPrevious()
                            }
                            scope.launch { drag.animateTo(0f) }
                        },
                        onDragCancel = { scope.launch { drag.animateTo(0f) } },
                    ) { _, d -> dx += d.x; dy += d.y; scope.launch { drag.snapTo((dx * 0.5f).coerceIn(-90f, 90f)) } }
                } else Modifier
            )
    ) {
        if (m.progress == ProgressStyle.FILL) Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(ink.copy(alpha = 0.09f)))

        Row(
            Modifier.fillMaxWidth().fillMaxHeight().padding(start = if (layout == MiniLayout.PILL) 8.dp else 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showArt && m.artPosition == ArtPosition.LEFT) art()
            Column(Modifier.weight(1f)) {
                if (layout == MiniLayout.MINIMAL) {
                    Text("${t.title}  ·  ${t.artist}", style = ReGxType.label13, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Text(t.title, style = ReGxType.label14, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (state.buffering && !state.isPlaying) "Loading…" else t.artist,
                        style = ReGxType.body14.copy(fontSize = ReGxType.label13.fontSize), color = inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (m.showLike) IconButton(onClick = onLike, modifier = Modifier.size(40.dp)) {
                Icon(if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (liked) "Unlike" else "Like", tint = if (liked) c.accent else buttonTint, modifier = Modifier.size(22.dp))
            }
            if (m.showPrevious) IconButton(onClick = onPrevious, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = buttonTint, modifier = Modifier.size(26.dp)) }
            if (m.showPlayPause) Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
                if (m.progress == ProgressStyle.RING) CircularProgressIndicator(
                    progress = { progress }, color = buttonTint, trackColor = buttonTint.copy(alpha = 0.18f), strokeWidth = 2.dp, modifier = Modifier.size(38.dp),
                )
                IconButton(onClick = onToggle, modifier = Modifier.size(42.dp)) {
                    if (state.buffering && !state.isPlaying) CircularProgressIndicator(color = buttonTint, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                    else PlayPauseIcon(state.isPlaying, buttonTint, Modifier.size(28.dp))
                }
            }
            if (m.showNext) IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) { Icon(Icons.Rounded.SkipNext, "Next", tint = buttonTint, modifier = Modifier.size(26.dp)) }
            if (showArt && m.artPosition == ArtPosition.RIGHT) { art(); Spacer(Modifier.width(6.dp)) }
        }

        when (m.progress) {
            ProgressStyle.LINE_BOTTOM, ProgressStyle.LINE_TOP -> {
                val inset = if (layout == MiniLayout.BAR) 0.dp else (m.cornerRadius / 2).coerceAtMost(12).dp
                BoxWithConstraints(
                    Modifier.align(if (m.progress == ProgressStyle.LINE_TOP) Alignment.TopCenter else Alignment.BottomCenter)
                        .padding(horizontal = inset).fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(ink.copy(alpha = 0.12f))
                ) { Box(Modifier.width(maxWidth * progress).fillMaxHeight().background(c.accent)) }
            }
            else -> Unit
        }
    }
}
