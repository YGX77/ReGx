package com.regx.ui.setup

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.regx.customization.ArtShape
import com.regx.customization.CardLayout
import com.regx.customization.MiniLayout
import com.regx.customization.NavLabels
import com.regx.customization.NpLayout
import com.regx.customization.ThemeConfig
import com.regx.ui.components.artShape
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxColors
import com.regx.ui.theme.buildColors
import kotlin.math.PI
import kotlin.math.sin

/*
 * Miniature drawings for the setup pages. They are made of plain shapes in the colours of the
 * current theme (or of the preset being shown), so every option shows what it will look like
 * rather than describing it.
 */

/** A rounded bar standing in for a line of text or a control. */
@Composable
internal fun Line(width: Dp, height: Dp = 6.dp, color: Color = ReGx.colors.text.copy(alpha = 0.75f), modifier: Modifier = Modifier) =
    Box(modifier.size(width, height).clip(CircleShape).background(color))

/** A tiny "cover": a gradient in the accent's family. */
@Composable
internal fun Cover(size: Dp, shape: Shape = RoundedCornerShape(size / 6), modifier: Modifier = Modifier, colors: ReGxColors = ReGx.colors) =
    Box(modifier.size(size).clip(shape).background(Brush.linearGradient(listOf(colors.accent, lerp(colors.accent, Color(0xFF1B1B2A), 0.55f)))))

/** A phone outline holding a miniature screen. */
@Composable
internal fun Phone(modifier: Modifier = Modifier, bg: Color = ReGx.colors.bg, content: @Composable BoxScope.() -> Unit) {
    val c = ReGx.colors
    Box(
        modifier.aspectRatio(0.52f).clip(RoundedCornerShape(14.dp)).border(1.5.dp, c.borderStrong, RoundedCornerShape(14.dp)).background(bg),
        content = content,
    )
}

// ---- Look ------------------------------------------------------------------------------------

/** A whole theme in miniature: background, gradient, greeting, tiles, a row, mini player, nav. */
@Composable
internal fun ThemeMock(config: ThemeConfig, modifier: Modifier = Modifier) {
    val k = remember(config.appearance) { buildColors(config.appearance, null) }
    Phone(modifier, bg = k.bg) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(k.gradient, Color.Transparent))))
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Line(38.dp, 7.dp, k.text)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(2) { Box(Modifier.weight(1f).height(16.dp).clip(RoundedCornerShape(4.dp)).background(k.surface)) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Cover(14.dp, colors = k)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Line(30.dp, 4.dp, k.text); Line(20.dp, 3.dp, k.textMuted) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(3) { Cover(18.dp, colors = k) } }
        }
        Column(Modifier.align(Alignment.BottomCenter).padding(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(5.dp)).background(k.surfaceStrong).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Cover(9.dp, colors = k); Spacer(Modifier.width(4.dp)); Line(22.dp, 3.dp, k.text); Spacer(Modifier.weight(1f))
                Box(Modifier.size(8.dp).clip(CircleShape).background(k.accent))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                repeat(3) { i -> Box(Modifier.size(7.dp).clip(CircleShape).background(if (i == 0) k.accent else k.textDim)) }
            }
        }
    }
}

/** A swatch for an accent colour, or the artwork rainbow for "follow the artwork". */
@Composable
internal fun AccentDot(color: Color?, selected: Boolean, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    val fill = if (color != null) Brush.linearGradient(listOf(color, color)) else Brush.sweepGradient(listOf(Color(0xFFFF7A59), Color(0xFFFFD166), Color(0xFF3CC8C8), Color(0xFF6D6FE3), Color(0xFFF48FB1), Color(0xFFFF7A59)))
    Box(
        modifier.size(44.dp).clip(CircleShape).border(if (selected) 3.dp else 1.dp, if (selected) c.text else c.border, CircleShape).padding(5.dp).clip(CircleShape).background(fill),
    )
}

// ---- Player ----------------------------------------------------------------------------------

/** The Now Playing screen in each layout. */
@Composable
internal fun PlayerLayoutMock(layout: NpLayout, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    val dark = Color(0xFF0B0B12)
    val white = Color.White
    Phone(modifier, bg = dark) {
        when (layout) {
            NpLayout.LYRICS_FIRST -> Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(14.dp); Spacer(Modifier.width(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Line(28.dp, 4.dp, white); Line(18.dp, 3.dp, white.copy(alpha = 0.5f)) }
                }
                Spacer(Modifier.height(2.dp))
                Line(56.dp, 6.dp, white.copy(alpha = 0.35f))
                Line(62.dp, 7.dp, white)
                Line(48.dp, 6.dp, white.copy(alpha = 0.35f))
                Line(54.dp, 6.dp, white.copy(alpha = 0.25f))
            }
            NpLayout.CLASSIC -> Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Spacer(Modifier.height(6.dp))
                Cover(56.dp)
                Spacer(Modifier.height(2.dp))
                Line(44.dp, 5.dp, white); Line(30.dp, 4.dp, white.copy(alpha = 0.5f))
            }
            NpLayout.IMMERSIVE -> Box(Modifier.fillMaxWidth().fillMaxHeight(0.68f)) {
                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c.accent, lerp(c.accent, Color(0xFFB06DE3), 0.6f)))))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to dark)))
                Column(Modifier.align(Alignment.BottomStart).padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) { Line(40.dp, 6.dp, white); Line(26.dp, 4.dp, white.copy(alpha = 0.6f)) }
            }
            NpLayout.MINIMAL -> Column(Modifier.fillMaxWidth().padding(top = 34.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Line(54.dp, 8.dp, white); Line(30.dp, 4.dp, white.copy(alpha = 0.6f))
                Spacer(Modifier.height(6.dp))
                Line(44.dp, 5.dp, white.copy(alpha = 0.9f)); Line(36.dp, 4.dp, white.copy(alpha = 0.4f))
            }
        }
        // Seek bar and controls, common to every layout.
        Column(Modifier.align(Alignment.BottomCenter).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(white.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(0.4f).fillMaxHeight().clip(CircleShape).background(white))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(white.copy(alpha = 0.7f)))
                Box(Modifier.size(16.dp).clip(CircleShape).background(white))
                Box(Modifier.size(7.dp).clip(CircleShape).background(white.copy(alpha = 0.7f)))
            }
        }
    }
}

/** A cover in one of the artwork shapes. */
@Composable
internal fun ArtShapeMock(shape: ArtShape, modifier: Modifier = Modifier) {
    Box(modifier.size(56.dp), contentAlignment = Alignment.Center) { Cover(48.dp, artShape(shape)) }
}

// ---- Mini player & navigation -------------------------------------------------------------------

/** The bottom of the app: a list above, the mini player in each layout, and the tab bar. */
@Composable
internal fun MiniPlayerMock(layout: MiniLayout, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Phone(modifier) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            repeat(4) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(12.dp); Spacer(Modifier.width(4.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Line(34.dp, 4.dp); Line(22.dp, 3.dp, c.textMuted) }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter)) {
            when (layout) {
                MiniLayout.FLOATING -> MiniBar(Modifier.padding(horizontal = 5.dp).fillMaxWidth().height(18.dp), RoundedCornerShape(6.dp))
                MiniLayout.BAR -> MiniBar(Modifier.fillMaxWidth().height(18.dp), RoundedCornerShape(0.dp), progressOnTop = true)
                MiniLayout.PILL -> MiniBar(Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(15.dp), CircleShape)
                MiniLayout.MINIMAL -> Row(Modifier.padding(horizontal = 8.dp).fillMaxWidth().height(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Line(30.dp, 4.dp); Spacer(Modifier.weight(1f)); Box(Modifier.size(8.dp).clip(CircleShape).background(c.text))
                }
            }
            Spacer(Modifier.height(4.dp))
            NavMock(NavLabels.NEVER, Modifier.fillMaxWidth().height(16.dp))
        }
    }
}

@Composable
private fun MiniBar(modifier: Modifier, shape: Shape, progressOnTop: Boolean = false) {
    val c = ReGx.colors
    Box(modifier.clip(shape).background(c.surfaceStrong)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(10.dp); Spacer(Modifier.width(4.dp)); Line(24.dp, 4.dp); Spacer(Modifier.weight(1f))
            Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent))
        }
        Box(Modifier.align(if (progressOnTop) Alignment.TopStart else Alignment.BottomStart).fillMaxWidth(0.45f).height(1.5.dp).background(c.accent))
    }
}

/** The tab bar with icons only, labels on the active tab, or labels everywhere. */
@Composable
internal fun NavMock(labels: NavLabels, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Row(modifier.background(c.bgAlt), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val active = i == 0
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(if (active) c.accent else c.textDim))
                if (labels == NavLabels.ALWAYS || (labels == NavLabels.ACTIVE && active)) Line(12.dp, 2.5.dp, if (active) c.accent else c.textDim)
            }
        }
    }
}

// ---- Home ------------------------------------------------------------------------------------

/** A Home shelf drawn as cards, large cards, a list or compact tiles. */
@Composable
internal fun HomeLayoutMock(layout: CardLayout, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Phone(modifier) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Line(36.dp, 6.dp, c.text)
            Line(24.dp, 4.dp, c.textMuted)
            when (layout) {
                CardLayout.CARDS -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(3) { Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Cover(22.dp); Line(18.dp, 3.dp) } }
                }
                CardLayout.LARGE_CARDS -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) { Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Cover(34.dp); Line(26.dp, 3.dp) } }
                }
                CardLayout.LIST -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(4) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Cover(12.dp); Spacer(Modifier.width(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Line(32.dp, 4.dp); Line(20.dp, 3.dp, c.textMuted) }
                        }
                    }
                }
                CardLayout.COMPACT -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) { Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(4) { Cover(14.dp) } } }
                }
            }
            Line(28.dp, 5.dp, c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { repeat(3) { Cover(16.dp) } }
        }
    }
}

// ---- Sound -----------------------------------------------------------------------------------

/** Two songs as waveforms; with crossfade the end of one overlaps the start of the next. */
@Composable
internal fun CrossfadeMock(seconds: Int, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    val overlap = (seconds / 12f) * 0.32f
    Canvas(modifier.fillMaxWidth().height(56.dp)) {
        val w = size.width; val h = size.height
        fun wave(x0: Float, x1: Float, fadeIn: Float, fadeOut: Float, color: Color, mid: Float) {
            val path = Path()
            val steps = 60
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = x0 + (x1 - x0) * t
                var amp = (0.55f + 0.45f * sin(t * 26f)) * h * 0.32f
                if (fadeIn > 0f && t < fadeIn) amp *= t / fadeIn
                if (fadeOut > 0f && t > 1 - fadeOut) amp *= (1 - t) / fadeOut
                val y = mid - amp
                if (i == 0) path.moveTo(x, mid) else path.lineTo(x, y)
            }
            path.lineTo(x1, mid)
            drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
        }
        val firstEnd = w * (0.55f + overlap / 2)
        val secondStart = w * (0.45f - overlap / 2).coerceAtLeast(0f) + (if (seconds == 0) w * 0.1f else 0f)
        val frac1 = if (seconds == 0) 0f else (overlap / 0.55f).coerceAtMost(0.6f)
        wave(0f, firstEnd, 0f, frac1, c.textMuted, h * 0.55f)
        wave(secondStart, w, frac1, 0f, c.accent, h * 0.55f)
        drawLine(c.border, Offset(0f, h * 0.55f), Offset(w, h * 0.55f), 1.dp.toPx())
    }
}

/** Signal bars: tall for Best, short for Data saver. */
@Composable
internal fun QualityMock(best: Boolean, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Row(modifier.height(44.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(0.3f, 0.5f, 0.7f, 0.9f, 1f).forEachIndexed { i, f ->
            val on = best || i < 2
            Box(Modifier.width(8.dp).fillMaxHeight(f).clip(RoundedCornerShape(2.dp)).background(if (on) c.accent else c.border))
        }
    }
}

// ---- Motion & glass --------------------------------------------------------------------------

/** A bouncing dot: still for Off, a little for Subtle, more for Expressive. */
@Composable
internal fun MotionMock(intensity: Float, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    val t = rememberInfiniteTransition(label = "motion")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(if (intensity >= 1.5f) 700 else 1000, easing = LinearEasing), RepeatMode.Restart), label = "p")
    val lift = if (intensity <= 0f) 0f else (sin(p * PI).toFloat() * 18f * (intensity / 1.5f))
    val squash = if (intensity <= 0f) 1f else 1f + 0.15f * (intensity / 1.5f) * (1 - sin(p * PI).toFloat())
    Box(modifier.height(56.dp).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.padding(bottom = 6.dp).offset(y = (-lift).dp).size((16 * squash).dp, (16 / squash).dp).clip(CircleShape).background(c.accent))
        Box(Modifier.width(40.dp).height(2.dp).clip(CircleShape).background(c.border))
    }
}

/** A card over coloured shapes: frosted with glass, solid without. */
@Composable
internal fun GlassMock(glass: Boolean, modifier: Modifier = Modifier) {
    val c = ReGx.colors
    Box(modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(12.dp)).background(c.bgAlt)) {
        Box(Modifier.offset(10.dp, 8.dp).size(44.dp).clip(CircleShape).background(c.accent))
        Box(Modifier.offset(60.dp, 30.dp).size(38.dp).clip(CircleShape).background(Color(0xFFFF7A59)))
        Box(
            Modifier.align(Alignment.BottomCenter).padding(8.dp).fillMaxWidth().height(30.dp).clip(RoundedCornerShape(8.dp))
                .then(if (glass) Modifier.background(c.surface.copy(alpha = 0.45f)).border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(8.dp)) else Modifier.background(c.surfaceStrong)),
        ) {
            if (glass) Box(Modifier.matchParentSize().blur(6.dp).background(c.surface.copy(alpha = 0.25f)))
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(16.dp); Spacer(Modifier.width(6.dp)); Line(40.dp, 5.dp)
            }
        }
    }
}
