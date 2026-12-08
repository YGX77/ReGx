package com.regx.customization

import kotlinx.serialization.Serializable

/**
 * Everything the Customization Studio can change, as one serializable, versioned value.
 * Colours are "#RRGGBB" strings and sizes are plain numbers, so this file has no Android or
 * Compose dependencies and can be unit-tested and exported/imported as JSON.
 *
 * Decoding is lenient (see [ThemeJson]): unknown keys are ignored, missing keys take the defaults
 * below, and [sanitized] clamps everything into range — so old, partial or hand-edited theme files
 * always load.
 */
@Serializable
data class ThemeConfig(
    val version: Int = CURRENT_VERSION,
    val appearance: Appearance = Appearance(),
    val glass: Glass = Glass(),
    val home: HomeConfig = HomeConfig(),
    val miniPlayer: MiniPlayerConfig = MiniPlayerConfig(),
    val nowPlaying: NowPlayingConfig = NowPlayingConfig(),
    val navigation: NavigationConfig = NavigationConfig(),
    val animations: AnimationConfig = AnimationConfig(),
    val typography: TypographyConfig = TypographyConfig(),
    /** Master switch: no blur, no background motion, minimal animation. */
    val performanceMode: Boolean = false,
) {
    /** Values clamped into range and lists completed, whatever the source. */
    fun sanitized(): ThemeConfig = copy(
        version = CURRENT_VERSION,
        appearance = appearance.sanitized(),
        glass = glass.sanitized(),
        home = home.sanitized(),
        miniPlayer = miniPlayer.sanitized(),
        nowPlaying = nowPlaying.sanitized(),
        navigation = navigation.sanitized(),
        animations = animations.sanitized(),
        typography = typography.sanitized(),
    )

    /**
     * This config with the look of [preset] (colours, glass, type, player and bar styles) but
     * your own layout kept: Home sections, tab order and hidden tabs, mini-player buttons and
     * sizes, player layout, lyrics size, animations and performance mode.
     */
    fun withLookOf(preset: ThemeConfig): ThemeConfig {
        val p = preset.sanitized()
        return copy(
            appearance = p.appearance,
            glass = p.glass,
            typography = p.typography,
            nowPlaying = nowPlaying.copy(
                background = p.nowPlaying.background, playButton = p.nowPlaying.playButton, seek = p.nowPlaying.seek, artShape = p.nowPlaying.artShape,
                lyrics = nowPlaying.lyrics.copy(activeColor = p.nowPlaying.lyrics.activeColor, glow = p.nowPlaying.lyrics.glow),
            ),
            miniPlayer = miniPlayer.copy(layout = p.miniPlayer.layout, color = p.miniPlayer.color, progress = p.miniPlayer.progress, cornerRadius = p.miniPlayer.cornerRadius, artShape = p.miniPlayer.artShape),
            navigation = navigation.copy(icons = p.navigation.icons, labels = p.navigation.labels, indicator = p.navigation.indicator, background = p.navigation.background),
        ).sanitized()
    }

    companion object {
        const val CURRENT_VERSION = 1
    }
}

// ---- Appearance -------------------------------------------------------------------------------

/** CINEMA: deep purple-black, ReGx's default dark look. */
@Serializable enum class BaseTheme { CINEMA, DARK, OLED, AMOLED, LIGHT, CUSTOM }

/** Where the gradient behind screens takes its colour from. */
@Serializable enum class GradientSource { ARTWORK, ACCENT, CUSTOM }

@Serializable
data class Appearance(
    val base: BaseTheme = BaseTheme.CINEMA,
    val accent: String = "#8B5CF6",
    /** The accent follows the current song's artwork. */
    val dynamicAccent: Boolean = false,
    /** Artwork colours tint the player, mini player and album headers. */
    val dynamicColors: Boolean = true,
    /** Background when [base] is CUSTOM. */
    val customBackground: String = "#12101C",
    val gradient: Boolean = true,
    val gradientSource: GradientSource = GradientSource.ACCENT,
    val gradientColor: String = "#3A3A9E",
    val gradientSecondColor: String = "#000000",
    /** 0 = invisible, 1 = strong. */
    val gradientStrength: Float = 0.3f,
    /** Degrees; 180 = top to bottom. */
    val gradientAngle: Int = 180,
    /** Multiplies every corner radius (0 = square, 1 = default, 1.6 = very round). */
    val cornerScale: Float = 1.2f,
) {
    fun sanitized() = copy(
        accent = ColorHex.normalize(accent, "#8B5CF6"),
        customBackground = ColorHex.normalize(customBackground, "#12101C"),
        gradientColor = ColorHex.normalize(gradientColor, "#3A3A9E"),
        gradientSecondColor = ColorHex.normalize(gradientSecondColor, "#000000"),
        gradientStrength = gradientStrength.coerceIn(0f, 1f),
        gradientAngle = ((gradientAngle % 360) + 360) % 360,
        cornerScale = cornerScale.coerceIn(0f, 1.6f),
    )
}

// ---- Glass & blur -----------------------------------------------------------------------------

/** One surface's glass: blur on/off, blur radius (dp) and how opaque its fill is (0..1). */
@Serializable
data class SurfaceGlass(val blur: Boolean = true, val blurRadius: Float = 24f, val opacity: Float = 0.75f) {
    fun sanitized() = copy(blurRadius = blurRadius.coerceIn(0f, 80f), opacity = opacity.coerceIn(0f, 1f))
}

@Serializable
data class Glass(
    val enabled: Boolean = true,
    /** Scales every blur radius (0..2). */
    val intensity: Float = 1f,
    val tint: String = "#6D6FE3",
    /** Use the accent colour as the tint (until a tint is picked by hand). */
    val tintFollowsAccent: Boolean = true,
    val tintStrength: Float = 0.10f,
    val borderOpacity: Float = 0.08f,
    /**
     * Light rim: the glass edge is brighter at the top and fades toward the bottom, like light
     * catching real glass, instead of an even hairline.
     */
    val specular: Boolean = false,
    /** Darkens what is behind the player and overlays (0..0.9). */
    val dimming: Float = 0.40f,
    /** Saturation of blurred artwork backgrounds (0 = grey, 1 = as is, 2 = vivid). */
    val saturation: Float = 1.25f,
    val cards: SurfaceGlass = SurfaceGlass(blur = false, blurRadius = 16f, opacity = 1f),
    val navigation: SurfaceGlass = SurfaceGlass(blur = true, blurRadius = 24f, opacity = 0.70f),
    val miniPlayer: SurfaceGlass = SurfaceGlass(blur = true, blurRadius = 28f, opacity = 0.82f),
) {
    fun sanitized() = copy(
        intensity = intensity.coerceIn(0f, 2f),
        tint = ColorHex.normalize(tint, "#6D6FE3"),
        tintStrength = tintStrength.coerceIn(0f, 0.6f),
        borderOpacity = borderOpacity.coerceIn(0f, 0.6f),
        dimming = dimming.coerceIn(0f, 0.9f),
        saturation = saturation.coerceIn(0f, 2f),
        cards = cards.sanitized(), navigation = navigation.sanitized(), miniPlayer = miniPlayer.sanitized(),
    )
}

// ---- Home ---------------------------------------------------------------------------------------

@Serializable enum class HomeSection(val label: String) {
    SHORTCUTS("Shortcuts"), RECENT("Recently played"), QUICK_PICKS("Quick picks"),
    /** Your personal YouTube Music home shelves (shown when signed in). */
    FOR_YOU("From your YouTube Music"),
    MIXES("Your mixes"),
    TRENDING("Trending"), PLAYLISTS("Your playlists"), SAVED_ALBUMS("Saved albums"),
}

@Serializable enum class CardLayout { CARDS, LARGE_CARDS, LIST, COMPACT }

@Serializable
data class HomeConfig(
    val order: List<HomeSection> = HomeSection.entries.toList(),
    val hidden: Set<HomeSection> = emptySet(),
    val greeting: Boolean = true,
    /** 4, 6 or 8. */
    val shortcutCount: Int = 6,
    val cardLayout: CardLayout = CardLayout.CARDS,
    /** Card artwork size in dp. */
    val artworkSize: Int = 140,
    /** Recently played as a list instead of cards. */
    val recentAsList: Boolean = false,
    val recentCount: Int = 12,
    val quickPicksCount: Int = 12,
    val mixesCount: Int = 6,
    val trendingCount: Int = 16,
) {
    /** Sections in display order (every section exactly once), without hidden ones. */
    val visibleSections: List<HomeSection> get() = order.filter { it !in hidden }

    fun sanitized() = copy(
        order = (order.distinct() + HomeSection.entries.filter { it !in order }),
        shortcutCount = listOf(4, 6, 8).minBy { kotlin.math.abs(it - shortcutCount) },
        artworkSize = artworkSize.coerceIn(96, 200),
        recentCount = recentCount.coerceIn(3, 30),
        quickPicksCount = quickPicksCount.coerceIn(4, 24),
        mixesCount = mixesCount.coerceIn(1, 12),
        trendingCount = trendingCount.coerceIn(4, 40),
    )
}

// ---- Mini player ----------------------------------------------------------------------------------

@Serializable enum class MiniLayout { FLOATING, BAR, PILL, MINIMAL }
@Serializable enum class ArtPosition { LEFT, RIGHT, HIDDEN }
@Serializable enum class ProgressStyle { LINE_BOTTOM, LINE_TOP, RING, FILL, NONE }
@Serializable enum class MiniColor { ARTWORK, GLASS, ACCENT, SURFACE }
@Serializable enum class ArtShape { SQUARE, ROUNDED, SQUIRCLE, CIRCLE }

@Serializable
data class MiniPlayerConfig(
    val layout: MiniLayout = MiniLayout.FLOATING,
    val artPosition: ArtPosition = ArtPosition.LEFT,
    val artSize: Int = 48,
    val artShape: ArtShape = ArtShape.ROUNDED,
    val showPrevious: Boolean = true,
    val showPlayPause: Boolean = true,
    val showNext: Boolean = true,
    val showLike: Boolean = false,
    val progress: ProgressStyle = ProgressStyle.LINE_BOTTOM,
    val color: MiniColor = MiniColor.SURFACE,
    val height: Int = 64,
    /** Gap to the screen edges (FLOATING and PILL). */
    val margin: Int = 12,
    val cornerRadius: Int = 16,
    val swipeGestures: Boolean = true,
) {
    fun sanitized() = copy(
        artSize = artSize.coerceIn(28, 60),
        height = height.coerceIn(48, 84).coerceAtLeast(artSize + 8),
        margin = margin.coerceIn(0, 24),
        cornerRadius = cornerRadius.coerceIn(0, 40),
    )
}

// ---- Now playing ------------------------------------------------------------------------------------

@Serializable enum class NpLayout { LYRICS_FIRST, CLASSIC, IMMERSIVE, MINIMAL }
@Serializable enum class NpBackground { BLURRED_ART, ART_GRADIENT, SOLID, ANIMATED }
@Serializable enum class ControlLayout { STANDARD, COMPACT, LARGE }
@Serializable enum class PlayButton { CIRCLE_WHITE, CIRCLE_ACCENT, SQUIRCLE_ACCENT }
@Serializable enum class SeekStyle { LINE, THICK, WAVE }
@Serializable enum class LyricsAlign { LEFT, CENTER }
@Serializable enum class LyricsColor { WHITE, ACCENT, ARTWORK }

@Serializable
data class LyricsLook(
    val size: Int = 30,
    val align: LyricsAlign = LyricsAlign.LEFT,
    val glow: Boolean = true,
    val blurNeighbours: Boolean = true,
    val wordFill: Boolean = true,
    val activeColor: LyricsColor = LyricsColor.WHITE,
    /** Opacity of lines that are not playing. */
    val inactiveOpacity: Float = 0.45f,
) {
    fun sanitized() = copy(size = size.coerceIn(18, 44), inactiveOpacity = inactiveOpacity.coerceIn(0.1f, 0.9f))
}

@Serializable
data class NowPlayingConfig(
    val layout: NpLayout = NpLayout.LYRICS_FIRST,
    val artShape: ArtShape = ArtShape.ROUNDED,
    val background: NpBackground = NpBackground.BLURRED_ART,
    val controls: ControlLayout = ControlLayout.STANDARD,
    val playButton: PlayButton = PlayButton.CIRCLE_WHITE,
    val seek: SeekStyle = SeekStyle.THICK,
    val showShuffleRepeat: Boolean = true,
    val lyrics: LyricsLook = LyricsLook(),
) {
    fun sanitized() = copy(lyrics = lyrics.sanitized())
}

// ---- Navigation -------------------------------------------------------------------------------------

@Serializable enum class NavTab(val label: String) { HOME("Home"), SEARCH("Search"), LIBRARY("Library") }
@Serializable enum class IconStyle { ROUNDED, OUTLINED, SHARP }
@Serializable enum class NavLabels { NEVER, ACTIVE, ALWAYS }
@Serializable enum class NavIndicator { PILL, DOT, UNDERLINE, GLOW, NONE }
@Serializable enum class NavBackground { GRADIENT_FADE, GLASS, SOLID }

@Serializable
data class NavigationConfig(
    val order: List<NavTab> = NavTab.entries.toList(),
    /** HOME can never be hidden. */
    val hidden: Set<NavTab> = emptySet(),
    val icons: IconStyle = IconStyle.ROUNDED,
    /** The selected tab shows its name, so the bar is never just three unlabelled icons. */
    val labels: NavLabels = NavLabels.ALWAYS,
    val indicator: NavIndicator = NavIndicator.PILL,
    val background: NavBackground = NavBackground.SOLID,
    val height: Int = 64,
) {
    val visibleTabs: List<NavTab> get() = order.filter { it !in hidden }

    fun sanitized() = copy(
        order = order.distinct() + NavTab.entries.filter { it !in order },
        hidden = hidden - NavTab.HOME,
        height = height.coerceIn(52, 84),
    )
}

// ---- Animations -------------------------------------------------------------------------------------

@Serializable
data class AnimationConfig(
    /** 0 = off, 0.5 = subtle, 1 = normal, 1.5 = expressive. */
    val intensity: Float = 1f,
    /** Multiplies every duration (0.5 = twice as fast, 2 = half speed). */
    val durationScale: Float = 1f,
    val pressFeedback: Boolean = true,
    val screenTransitions: Boolean = true,
    val artworkTransitions: Boolean = true,
    val playButtonMorph: Boolean = true,
    val lyricsMotion: Boolean = true,
    val equalizer: Boolean = true,
    val backgroundMotion: Boolean = true,
) {
    fun sanitized() = copy(intensity = intensity.coerceIn(0f, 1.5f), durationScale = durationScale.coerceIn(0.5f, 2f))
}

// ---- Typography -------------------------------------------------------------------------------------

@Serializable enum class FontChoice(val label: String) {
    INTER("Inter"), MANROPE("Manrope"), SPACE_GROTESK("Space Grotesk"), JAKARTA("Plus Jakarta Sans"), OUTFIT("Outfit"), SYSTEM("System"),
}

@Serializable
data class TypographyConfig(
    val font: FontChoice = FontChoice.INTER,
    /** 500, 600 or 700. */
    val headingWeight: Int = 700,
    /** 400 or 500. */
    val bodyWeight: Int = 400,
    /** Multiplies every text size. */
    val scale: Float = 1f,
    /** Extra letter spacing in em, added to every style. */
    val letterSpacing: Float = -0.01f,
    /** Durations, counts and labels in Geist Mono. */
    val monoMetadata: Boolean = true,
) {
    fun sanitized() = copy(
        headingWeight = listOf(500, 600, 700).minBy { kotlin.math.abs(it - headingWeight) },
        bodyWeight = listOf(400, 500).minBy { kotlin.math.abs(it - bodyWeight) },
        scale = scale.coerceIn(0.85f, 1.3f),
        letterSpacing = letterSpacing.coerceIn(-0.05f, 0.08f),
    )
}

// ---- Colours ----------------------------------------------------------------------------------------

/** "#RRGGBB" helpers (pure Kotlin). */
object ColorHex {
    /** ARGB int for "#RGB", "#RRGGBB" or "#AARRGGBB" (with or without #), or null. */
    fun parse(hex: String?): Int? {
        val h = hex?.trim()?.removePrefix("#") ?: return null
        val full = when (h.length) {
            3 -> h.map { "$it$it" }.joinToString("")
            6 -> h
            8 -> return h.toLongOrNull(16)?.toInt()
            else -> return null
        }
        return full.toIntOrNull(16)?.let { (0xFF shl 24) or it }
    }

    fun format(argb: Int): String = "#%06X".format(argb and 0xFFFFFF)

    /** A valid "#RRGGBB", or [fallback]. */
    fun normalize(hex: String?, fallback: String): String = parse(hex)?.let(::format) ?: fallback
}
