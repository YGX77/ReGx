package com.regx.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.regx.R
import com.regx.customization.Appearance
import com.regx.customization.BaseTheme
import com.regx.customization.ColorHex
import com.regx.customization.FontChoice
import com.regx.customization.Glass
import com.regx.customization.GradientSource
import com.regx.customization.SurfaceGlass
import com.regx.customization.ThemeConfig
import com.regx.customization.TypographyConfig
import com.regx.ui.color.ArtworkPalette
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

// ---- Colours ----------------------------------------------------------------------------------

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
    /** Colour of the gradient that sits behind screens (alpha = strength), or Transparent. */
    val gradient: Color,
    val gradientSecond: Color,
    val isDark: Boolean,
)

fun hexColor(hex: String, fallback: Color = Color.Magenta): Color = ColorHex.parse(hex)?.let { Color(it) } ?: fallback

private data class Base(val bg: Color, val bgAlt: Color, val surface: Color, val surfaceStrong: Color, val border: Color, val borderStrong: Color, val dark: Boolean)

private fun baseFor(a: Appearance): Base = when (a.base) {
    // Deep purple-black: cinematic, and it lets the violet accent glow without fighting it.
    BaseTheme.CINEMA -> Base(Color(0xFF0D0816), Color(0xFF120C1D), Color(0xFF1A1328), Color(0xFF241B36), Color(0xFF2A2140), Color(0xFF3A2F55), true)
    BaseTheme.DARK -> Base(Color(0xFF0E0E13), Color(0xFF141419), Color(0xFF1B1B22), Color(0xFF26262F), Color(0xFF24242C), Color(0xFF33333D), true)
    BaseTheme.OLED -> Base(Color(0xFF07070A), Color(0xFF0D0D11), Color(0xFF16161C), Color(0xFF212129), Color(0xFF1C1C23), Color(0xFF2A2A33), true)
    BaseTheme.AMOLED -> Base(Color(0xFF000000), Color(0xFF07070A), Color(0xFF111115), Color(0xFF1C1C22), Color(0xFF17171C), Color(0xFF26262D), true)
    BaseTheme.LIGHT -> Base(Color(0xFFFFFFFF), Color(0xFFF7F7F9), Color(0xFFF0F0F3), Color(0xFFE3E3E8), Color(0xFFE4E4E7), Color(0xFFD4D4D8), false)
    BaseTheme.CUSTOM -> {
        val bg = hexColor(a.customBackground, Color(0xFF12101C))
        val dark = bg.luminance() < 0.45f
        val toward = if (dark) Color.White else Color.Black
        Base(bg, lerp(bg, toward, 0.03f), lerp(bg, toward, if (dark) 0.07f else 0.05f), lerp(bg, toward, if (dark) 0.13f else 0.10f), lerp(bg, toward, 0.10f), lerp(bg, toward, 0.17f), dark)
    }
}

/** Keeps a colour readable on [bg]: lifts dark accents on dark backgrounds and vice versa. */
fun readableOn(color: Color, bg: Color): Color {
    val dark = bg.luminance() < 0.45f
    var c = color
    repeat(6) {
        val l = c.luminance()
        if (dark && l < 0.18f) c = lerp(c, Color.White, 0.2f)
        else if (!dark && l > 0.45f) c = lerp(c, Color.Black, 0.2f)
    }
    return c
}

/**
 * A colour to use as a wash behind text on a [dark] or light theme: bright artwork colours are
 * darkened on dark themes and dark ones lightened on light themes, so titles stay readable.
 */
fun backdropTone(color: Color, dark: Boolean): Color {
    var c = color
    repeat(8) {
        val l = c.luminance()
        if (dark && l > 0.16f) c = lerp(c, Color.Black, 0.18f)
        else if (!dark && l < 0.6f) c = lerp(c, Color.White, 0.2f)
    }
    return c
}

fun buildColors(a: Appearance, artwork: ArtworkPalette?): ReGxColors {
    val b = baseFor(a)
    val fixedAccent = hexColor(a.accent, Color(0xFF6D6FE3))
    val accent = readableOn(if (a.dynamicAccent && artwork != null) artwork.vibrant else fixedAccent, b.bg)
    val onAccent = if (accent.luminance() > 0.55f) Color(0xFF0E0E13) else Color.White
    val text = if (b.dark) Color(0xFFF5F5F7) else Color(0xFF0F0F14)
    val gradientBase = backdropTone(when (a.gradientSource) {
        GradientSource.ARTWORK -> artwork?.dominant ?: accent
        GradientSource.ACCENT -> accent
        GradientSource.CUSTOM -> hexColor(a.gradientColor, accent)
    }, b.dark)
    // A strong wash fights dark text on light themes; keep it gentler there.
    val strength = if (b.dark) a.gradientStrength else a.gradientStrength * 0.6f
    return ReGxColors(
        bg = b.bg, bgAlt = b.bgAlt, surface = b.surface, surfaceStrong = b.surfaceStrong,
        text = text,
        textMuted = if (b.dark) Color(0xFFA8A8B3) else Color(0xFF63636E),
        // Dimmest text still reads at 11 sp: #8A8A96 on #0E0E13 is 5.7:1, #6E6E7A on white 5.0:1
        // (the old #6F6F7B / #9C9CA8 were 3.9:1 and 2.7:1, under the 4.5:1 small-text minimum).
        textDim = if (b.dark) Color(0xFF8A8A96) else Color(0xFF6E6E7A),
        border = b.border, borderStrong = b.borderStrong,
        accent = accent,
        accentHover = lerp(accent, if (b.dark) Color.White else Color.Black, 0.12f),
        accentSubtle = lerp(b.bg, accent, if (b.dark) 0.2f else 0.12f),
        onAccent = onAccent,
        gradient = if (a.gradient) gradientBase.copy(alpha = strength) else Color.Transparent,
        gradientSecond = if (a.gradient && a.gradientSource == GradientSource.CUSTOM) backdropTone(hexColor(a.gradientSecondColor, b.bg), b.dark).copy(alpha = strength) else Color.Transparent,
        isDark = b.dark,
    )
}

// ---- Typography -------------------------------------------------------------------------------

private fun family(font: FontChoice): FontFamily = when (font) {
    FontChoice.INTER -> FontFamily(Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium), Font(R.font.inter_semibold, FontWeight.SemiBold), Font(R.font.inter_bold, FontWeight.Bold))
    FontChoice.MANROPE -> FontFamily(Font(R.font.manrope_regular, FontWeight.Normal), Font(R.font.manrope_medium, FontWeight.Medium), Font(R.font.manrope_semibold, FontWeight.SemiBold), Font(R.font.manrope_bold, FontWeight.Bold))
    FontChoice.SPACE_GROTESK -> FontFamily(Font(R.font.space_grotesk_regular, FontWeight.Normal), Font(R.font.space_grotesk_medium, FontWeight.Medium), Font(R.font.space_grotesk_semibold, FontWeight.SemiBold), Font(R.font.space_grotesk_bold, FontWeight.Bold))
    FontChoice.JAKARTA -> FontFamily(Font(R.font.jakarta_regular, FontWeight.Normal), Font(R.font.jakarta_medium, FontWeight.Medium), Font(R.font.jakarta_semibold, FontWeight.SemiBold), Font(R.font.jakarta_bold, FontWeight.Bold))
    FontChoice.OUTFIT -> FontFamily(Font(R.font.outfit_regular, FontWeight.Normal), Font(R.font.outfit_medium, FontWeight.Medium), Font(R.font.outfit_semibold, FontWeight.SemiBold), Font(R.font.outfit_bold, FontWeight.Bold))
    FontChoice.SYSTEM -> FontFamily.Default
}

val MonoFamily = FontFamily(Font(R.font.geist_mono_regular, FontWeight.Normal), Font(R.font.geist_mono_medium, FontWeight.Medium))

/** Text styles, built from the Typography settings (font, weights, size scale, letter spacing). */
@Immutable
class ReGxTypography(val config: TypographyConfig) {
    val family: FontFamily = family(config.font)
    private val headingW = FontWeight(config.headingWeight)
    private val bodyW = FontWeight(config.bodyWeight)
    private val medium = FontWeight(maxOf(500, config.bodyWeight))
    private val mono = if (config.monoMetadata) MonoFamily else family

    private fun s(size: Float, weight: FontWeight, line: Float, tracking: Float = 0f, fam: FontFamily = family) = TextStyle(
        fontFamily = fam, fontWeight = weight,
        fontSize = (size * config.scale).sp, lineHeight = (line * config.scale).sp,
        letterSpacing = (tracking + config.letterSpacing).em,
    )

    val display = s(32f, headingW, 38f, -0.02f)
    val title = s(26f, headingW, 32f, -0.015f)
    val heading = s(21f, headingW, 27f, -0.01f)
    val subhead = s(18f, FontWeight(maxOf(600, config.headingWeight - 100)), 24f, -0.005f)
    val body16 = s(16f, bodyW, 24f)
    val body14 = s(14f, bodyW, 20f)
    val label14 = s(14.5f, medium, 20f)
    val label13 = s(13f, medium, 17f)
    val caption = s(11f, medium, 14f, 0.02f)
    /** Small metadata in the UI font (counts, sources, hints beside values). */
    val meta = s(12.5f, bodyW, 17f)
    val mono11 = s(11f, FontWeight.Normal, 16f, 0f, mono)
    val mono13 = s(13f, FontWeight.Medium, 18f, 0f, mono)

    /** Lyrics at a chosen size (Now Playing settings). */
    fun lyric(size: Int) = s(size.toFloat(), FontWeight.Bold, size + 6f, -0.015f)
}

// ---- Shapes -----------------------------------------------------------------------------------

/** Radius tokens 8 / 12 / 16 / 22, scaled by Appearance › corner roundness. */
@Immutable
class ReGxShapeSet(scale: Float) {
    val sm = RoundedCornerShape((8 * scale).dp)
    val md = RoundedCornerShape((12 * scale).dp)
    val lg = RoundedCornerShape((16 * scale).dp)
    val xl = RoundedCornerShape((22 * scale).dp)
    val full = RoundedCornerShape(50)
    private val s = scale
    fun r(dp: Int): Shape = RoundedCornerShape((dp * s).dp)
}

// ---- Motion -----------------------------------------------------------------------------------

/** Animation settings turned into specs. Everything snaps when animations are off or in performance mode. */
@Immutable
class Motion(private val intensity: Float, private val durationScale: Float, perf: Boolean, flags: com.regx.customization.AnimationConfig) {
    val enabled = !perf && intensity > 0f
    val pressFeedback = enabled && flags.pressFeedback
    val screenTransitions = enabled && flags.screenTransitions
    val artworkTransitions = enabled && flags.artworkTransitions
    val playButtonMorph = enabled && flags.playButtonMorph
    val lyricsMotion = enabled && flags.lyricsMotion
    val equalizer = enabled && flags.equalizer
    val backgroundMotion = enabled && flags.backgroundMotion && !perf

    fun ms(base: Int): Int = if (!enabled) 0 else (base * durationScale).toInt()
    fun <T> tween(base: Int = 300): FiniteAnimationSpec<T> = if (!enabled) snap() else tween(ms(base), easing = FastOutSlowInEasing)
    fun <T> spring(): FiniteAnimationSpec<T> = if (!enabled) snap() else spring(
        dampingRatio = (1f - 0.3f * (intensity / 1.5f)).coerceIn(0.5f, 1f),
        stiffness = Spring.StiffnessMediumLow / durationScale,
    )
    /** Scale for pressed cards and buttons. */
    val pressScale: Float = if (pressFeedback) 1f - 0.035f * intensity else 1f
}

// ---- Locals & accessors -------------------------------------------------------------------------

val LocalReGxColors = staticCompositionLocalOf { buildColors(Appearance(), null) }
val LocalReGxType = staticCompositionLocalOf { ReGxTypography(TypographyConfig()) }
val LocalReGxShapes = staticCompositionLocalOf { ReGxShapeSet(1f) }
val LocalMotion = staticCompositionLocalOf { Motion(1f, 1f, false, com.regx.customization.AnimationConfig()) }
val LocalCustomization = staticCompositionLocalOf { ThemeConfig() }
/** Palette of the song that is playing (null when nothing plays or colours aren't ready). */
val LocalNowPlayingPalette = staticCompositionLocalOf<ArtworkPalette?> { null }

object ReGx {
    val colors: ReGxColors @Composable @ReadOnlyComposable get() = LocalReGxColors.current
    val config: ThemeConfig @Composable @ReadOnlyComposable get() = LocalCustomization.current
    val motion: Motion @Composable @ReadOnlyComposable get() = LocalMotion.current
}

val ReGxType: ReGxTypography @Composable @ReadOnlyComposable get() = LocalReGxType.current
val ReGxShapes: ReGxShapeSet @Composable @ReadOnlyComposable get() = LocalReGxShapes.current

@Composable
fun ReGxTheme(config: ThemeConfig, palette: ArtworkPalette?, content: @Composable () -> Unit) {
    val target = remember(config.appearance, palette) { buildColors(config.appearance, palette) }
    // Smoothly follow artwork-driven colours between songs.
    val animate = config.animations.intensity > 0f && !config.performanceMode
    val accent by animateColorAsState(target.accent, if (animate) tween(600) else snap(), label = "accent")
    val gradient by animateColorAsState(target.gradient, if (animate) tween(900) else snap(), label = "gradient")
    val colors = target.copy(accent = accent, accentSubtle = lerp(target.bg, accent, if (target.isDark) 0.2f else 0.12f), gradient = gradient)
    val type = remember(config.typography) { ReGxTypography(config.typography) }
    val shapes = remember(config.appearance.cornerScale) { ReGxShapeSet(config.appearance.cornerScale) }
    val motion = remember(config.animations, config.performanceMode) {
        Motion(config.animations.intensity, config.animations.durationScale, config.performanceMode, config.animations)
    }
    val c = colors
    val scheme = if (c.isDark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSubtle, onPrimaryContainer = c.accent,
        background = c.bg, onBackground = c.text, surface = c.bg, onSurface = c.text,
        surfaceVariant = c.surface, onSurfaceVariant = c.textMuted, outline = c.border, outlineVariant = c.border,
        surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceStrong, surfaceContainerLow = c.bgAlt,
        surfaceContainerHighest = c.surfaceStrong, secondaryContainer = c.accentSubtle, onSecondaryContainer = c.accent,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.accentSubtle, onPrimaryContainer = c.accent,
        background = c.bg, onBackground = c.text, surface = c.bg, onSurface = c.text,
        surfaceVariant = c.surface, onSurfaceVariant = c.textMuted, outline = c.border, outlineVariant = c.border,
        surfaceContainer = c.surface, surfaceContainerHigh = c.surfaceStrong, surfaceContainerLow = c.bgAlt,
        surfaceContainerHighest = c.surfaceStrong, secondaryContainer = c.accentSubtle, onSecondaryContainer = c.accent,
    )
    CompositionLocalProvider(
        LocalReGxColors provides colors,
        LocalReGxType provides type,
        LocalReGxShapes provides shapes,
        LocalMotion provides motion,
        LocalCustomization provides config,
        LocalNowPlayingPalette provides palette,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

// ---- Glass ------------------------------------------------------------------------------------

/** True when real backdrop blur is available and wanted for [surface]. */
fun blurActive(cfg: ThemeConfig, surface: SurfaceGlass): Boolean =
    cfg.glass.enabled && !cfg.performanceMode && surface.blur && cfg.glass.intensity > 0f && Build.VERSION.SDK_INT >= 31

/**
 * A glass surface: [base] colour at the surface's opacity, tinted by the glass tint, with a
 * hairline border, blurring whatever [haze] captured behind it (when blur is on and available).
 */
fun Modifier.glassSurface(
    haze: HazeState?,
    cfg: ThemeConfig,
    surface: SurfaceGlass,
    base: Color,
    shape: Shape,
    dark: Boolean,
): Modifier {
    val glass: Glass = cfg.glass
    val tint = hexColor(if (glass.tintFollowsAccent) cfg.appearance.accent else glass.tint, base)
    val tinted = if (glass.enabled) lerp(base, tint, glass.tintStrength) else base
    val opacity = if (glass.enabled) surface.opacity else 1f
    val fill = tinted.copy(alpha = opacity)
    val blur = haze != null && blurActive(cfg, surface)
    val bordered = when {
        !glass.enabled || glass.borderOpacity <= 0f -> Modifier
        // Light rim: bright along the top edge, fading out toward the bottom.
        glass.specular -> Modifier.border(
            1.dp,
            androidx.compose.ui.graphics.Brush.verticalGradient(
                0f to Color.White.copy(alpha = (glass.borderOpacity * 2.2f).coerceAtMost(0.7f)),
                0.45f to Color.White.copy(alpha = glass.borderOpacity * 0.5f),
                1f to (if (dark) Color.White.copy(alpha = glass.borderOpacity * 0.35f) else Color.Black.copy(alpha = glass.borderOpacity * 0.5f)),
            ),
            shape,
        )
        else -> Modifier.border(1.dp, (if (dark) Color.White else Color.Black).copy(alpha = glass.borderOpacity), shape)
    }
    return this
        .clip(shape)
        .then(
            if (blur) Modifier.hazeEffect(
                haze,
                HazeStyle(backgroundColor = base, tint = HazeTint(fill), blurRadius = (surface.blurRadius * glass.intensity).dp, noiseFactor = 0.04f),
            ) else Modifier.background(fill)
        )
        .then(bordered)
}

/** Converts a Glass blur radius (dp) with the global intensity applied. */
fun Glass.radius(surface: SurfaceGlass): Dp = (surface.blurRadius * intensity).dp
