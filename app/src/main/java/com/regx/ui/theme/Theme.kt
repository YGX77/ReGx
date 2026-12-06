package com.regx.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.regx.R

/** Colour tokens, mirroring the "Color" collection in the ReGx Figma file. */
@Immutable
data class ReGxColors(
    val bg: Color,
    val bgAlt: Color,
    val surface: Color,
    val surfaceStrong: Color,
    val text: Color,
    val textMuted: Color,
    val textDim: Color,
    val border: Color,
    val borderStrong: Color,
    val accent: Color,
    val accentHover: Color,
    val accentSubtle: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

val DarkColors = ReGxColors(
    bg = Color(0xFF0F0F14), bgAlt = Color(0xFF14141A), surface = Color(0xFF1A1A20), surfaceStrong = Color(0xFF26262E),
    text = Color(0xFFF4F4F5), textMuted = Color(0xFFA0A0AB), textDim = Color(0xFF6B6B76),
    border = Color(0xFF26262E), borderStrong = Color(0xFF34343D),
    accent = Color(0xFF8385EA), accentHover = Color(0xFF6D6FE3), accentSubtle = Color(0xFF202042), onAccent = Color.White,
    isDark = true,
)

val LightColors = ReGxColors(
    bg = Color(0xFFFFFFFF), bgAlt = Color(0xFFFAFAFA), surface = Color(0xFFF4F4F5), surfaceStrong = Color(0xFFE4E4E7),
    text = Color(0xFF0F0F14), textMuted = Color(0xFF6B6B76), textDim = Color(0xFFA0A0AB),
    border = Color(0xFFE4E4E7), borderStrong = Color(0xFFD4D4D8),
    accent = Color(0xFF6D6FE3), accentHover = Color(0xFF5B5DD6), accentSubtle = Color(0xFFEEEEFC), onAccent = Color.White,
    isDark = false,
)

val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)
val Mono = FontFamily(
    Font(R.font.geist_mono_regular, FontWeight.Normal),
    Font(R.font.geist_mono_medium, FontWeight.Medium),
)

/** Text styles, mirroring the Figma text styles. */
object ReGxType {
    private fun inter(size: Int, weight: FontWeight, line: Int, tracking: Double = 0.0) =
        TextStyle(fontFamily = Inter, fontSize = size.sp, fontWeight = weight, lineHeight = line.sp, letterSpacing = tracking.em)

    val title = inter(28, FontWeight.SemiBold, 34, -0.005)
    val heading = inter(22, FontWeight.SemiBold, 28, -0.005)
    val subhead = inter(18, FontWeight.Medium, 24, -0.0025)
    val body16 = inter(16, FontWeight.Normal, 24)
    val body14 = inter(14, FontWeight.Normal, 20)
    val label14 = inter(14, FontWeight.Medium, 20)
    val label13 = inter(13, FontWeight.Medium, 16)
    val caption = inter(11, FontWeight.Medium, 14, 0.002)
    val lyric = inter(30, FontWeight.Bold, 36, -0.015)
    val lyricActive = inter(34, FontWeight.Bold, 40, -0.015)
    val mono11 = TextStyle(fontFamily = Mono, fontSize = 11.sp, fontWeight = FontWeight.Normal, lineHeight = 16.sp)
    val mono13 = TextStyle(fontFamily = Mono, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 18.sp)
}

/** Radius tokens (8 / 12 / 16). */
object ReGxShapes {
    val sm = RoundedCornerShape(8.dp)
    val md = RoundedCornerShape(12.dp)
    val lg = RoundedCornerShape(16.dp)
    val full = RoundedCornerShape(50)
}

val LocalReGxColors = staticCompositionLocalOf { DarkColors }

object ReGx {
    val colors: ReGxColors @Composable get() = LocalReGxColors.current
}

@Composable
fun ReGxTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSubtle, onPrimaryContainer = c.accent,
            background = c.bg, onBackground = c.text, surface = c.bg, onSurface = c.text,
            surfaceVariant = c.surface, onSurfaceVariant = c.textMuted, outline = c.border, outlineVariant = c.border,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceStrong, surfaceContainerLow = c.bgAlt,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSubtle, onPrimaryContainer = c.accent,
            background = c.bg, onBackground = c.text, surface = c.bg, onSurface = c.text,
            surfaceVariant = c.surface, onSurfaceVariant = c.textMuted, outline = c.border, outlineVariant = c.border,
            surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceStrong, surfaceContainerLow = c.bgAlt,
        )
    }
    CompositionLocalProvider(LocalReGxColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
