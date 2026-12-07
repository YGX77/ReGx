package com.regx.customization

/** A built-in starting point in the Studio. */
data class Preset(val id: String, val name: String, val description: String, val config: ThemeConfig)

object Presets {
    val regx = Preset("regx", "ReGx", "Indigo, artwork colours, glass bars. The default.", ThemeConfig())

    val amoled = Preset(
        "amoled", "AMOLED Black", "Pure black for OLED screens, colour only where it counts.",
        ThemeConfig(
            appearance = Appearance(base = BaseTheme.AMOLED, accent = "#8385EA", gradientStrength = 0.35f),
            glass = Glass(cards = SurfaceGlass(blur = false, opacity = 1f), navigation = SurfaceGlass(true, 20f, 0.85f), miniPlayer = SurfaceGlass(true, 24f, 0.9f)),
            navigation = NavigationConfig(background = NavBackground.SOLID),
        ),
    )

    val midnightGlass = Preset(
        "midnight", "Midnight Glass", "Heavy frosted glass over deep indigo.",
        ThemeConfig(
            appearance = Appearance(gradientSource = GradientSource.ACCENT, gradientStrength = 0.85f, cornerScale = 1.25f),
            glass = Glass(
                intensity = 1.6f, tintStrength = 0.18f, borderOpacity = 0.16f,
                cards = SurfaceGlass(blur = true, blurRadius = 20f, opacity = 0.55f),
                navigation = SurfaceGlass(true, 32f, 0.5f), miniPlayer = SurfaceGlass(true, 36f, 0.55f),
            ),
            miniPlayer = MiniPlayerConfig(color = MiniColor.GLASS, cornerRadius = 22),
            navigation = NavigationConfig(background = NavBackground.GLASS, indicator = NavIndicator.GLOW),
        ),
    )

    val artwork = Preset(
        "artwork", "Artwork", "Every colour follows the song that is playing.",
        ThemeConfig(
            appearance = Appearance(dynamicAccent = true, dynamicColors = true, gradientStrength = 0.9f),
            nowPlaying = NowPlayingConfig(background = NpBackground.ART_GRADIENT, lyrics = LyricsLook(activeColor = LyricsColor.ARTWORK)),
            miniPlayer = MiniPlayerConfig(color = MiniColor.ARTWORK, progress = ProgressStyle.FILL),
        ),
    )

    val sunset = Preset(
        "sunset", "Sunset", "Warm coral on plum, rounder type.",
        ThemeConfig(
            appearance = Appearance(
                base = BaseTheme.CUSTOM, customBackground = "#170C12", accent = "#FF7A59",
                gradientSource = GradientSource.CUSTOM, gradientColor = "#FF5E62", gradientSecondColor = "#2B0F2E", gradientStrength = 0.7f,
            ),
            glass = Glass(tint = "#FF7A59"),
            nowPlaying = NowPlayingConfig(playButton = PlayButton.CIRCLE_ACCENT, background = NpBackground.ART_GRADIENT),
            typography = TypographyConfig(font = FontChoice.OUTFIT, headingWeight = 600, letterSpacing = 0f),
        ),
    )

    val neon = Preset(
        "neon", "Neon", "Cyan on black, glowing indicators, moving backgrounds.",
        ThemeConfig(
            appearance = Appearance(
                base = BaseTheme.AMOLED, accent = "#00E5C3",
                gradientSource = GradientSource.CUSTOM, gradientColor = "#7B2FF7", gradientSecondColor = "#00131A", gradientStrength = 0.75f,
            ),
            glass = Glass(tint = "#00E5C3", tintStrength = 0.16f, borderOpacity = 0.2f),
            nowPlaying = NowPlayingConfig(background = NpBackground.ANIMATED, seek = SeekStyle.WAVE, lyrics = LyricsLook(activeColor = LyricsColor.ACCENT)),
            navigation = NavigationConfig(indicator = NavIndicator.GLOW),
            typography = TypographyConfig(font = FontChoice.SPACE_GROTESK, letterSpacing = -0.02f),
        ),
    )

    val paper = Preset(
        "paper", "Paper", "Light and calm, for daytime.",
        ThemeConfig(
            appearance = Appearance(base = BaseTheme.LIGHT, accent = "#5B5DD6", gradientSource = GradientSource.ACCENT, gradientStrength = 0.3f),
            glass = Glass(navigation = SurfaceGlass(true, 24f, 0.82f), miniPlayer = SurfaceGlass(true, 24f, 0.9f)),
            miniPlayer = MiniPlayerConfig(color = MiniColor.SURFACE),
            typography = TypographyConfig(font = FontChoice.JAKARTA),
        ),
    )

    val mono = Preset(
        "mono", "Mono", "Swiss minimal: no colour, square corners, mono labels.",
        ThemeConfig(
            appearance = Appearance(accent = "#EDEDED", dynamicColors = false, gradient = false, cornerScale = 0.35f),
            glass = Glass(enabled = false),
            miniPlayer = MiniPlayerConfig(layout = MiniLayout.BAR, color = MiniColor.SURFACE, progress = ProgressStyle.LINE_TOP),
            nowPlaying = NowPlayingConfig(background = NpBackground.SOLID, playButton = PlayButton.CIRCLE_WHITE, seek = SeekStyle.LINE),
            navigation = NavigationConfig(background = NavBackground.SOLID, indicator = NavIndicator.UNDERLINE, labels = NavLabels.ALWAYS),
            typography = TypographyConfig(headingWeight = 600, letterSpacing = -0.02f),
        ),
    )

    val ocean = Preset(
        "ocean", "Ocean", "Deep navy, sea-glass teal, soft glass.",
        ThemeConfig(
            appearance = Appearance(
                base = BaseTheme.CUSTOM, customBackground = "#07131C", accent = "#3CC8C8",
                gradientSource = GradientSource.CUSTOM, gradientColor = "#0E5C7A", gradientSecondColor = "#04202B", gradientStrength = 0.7f, cornerScale = 1.15f,
            ),
            glass = Glass(intensity = 1.2f, tintStrength = 0.12f, borderOpacity = 0.12f, cards = SurfaceGlass(blur = true, blurRadius = 18f, opacity = 0.7f)),
            nowPlaying = NowPlayingConfig(background = NpBackground.BLURRED_ART, playButton = PlayButton.CIRCLE_ACCENT, lyrics = LyricsLook(activeColor = LyricsColor.ACCENT)),
            miniPlayer = MiniPlayerConfig(color = MiniColor.GLASS),
            navigation = NavigationConfig(background = NavBackground.GLASS),
            typography = TypographyConfig(font = FontChoice.MANROPE),
        ),
    )

    val rose = Preset(
        "rose", "Rosé", "Dusty rose and wine, gentle and warm.",
        ThemeConfig(
            appearance = Appearance(
                base = BaseTheme.CUSTOM, customBackground = "#160B10", accent = "#F48FB1",
                gradientSource = GradientSource.CUSTOM, gradientColor = "#8E3B5B", gradientSecondColor = "#2A0E1A", gradientStrength = 0.65f, cornerScale = 1.3f,
            ),
            nowPlaying = NowPlayingConfig(background = NpBackground.ART_GRADIENT, playButton = PlayButton.SQUIRCLE_ACCENT, lyrics = LyricsLook(activeColor = LyricsColor.ARTWORK)),
            miniPlayer = MiniPlayerConfig(color = MiniColor.ARTWORK, progress = ProgressStyle.RING, cornerRadius = 20),
            navigation = NavigationConfig(indicator = NavIndicator.DOT),
            typography = TypographyConfig(font = FontChoice.OUTFIT, headingWeight = 600),
        ),
    )

    val all: List<Preset> = listOf(regx, amoled, midnightGlass, artwork, sunset, neon, ocean, rose, paper, mono)

    fun byId(id: String) = all.firstOrNull { it.id == id }
}
