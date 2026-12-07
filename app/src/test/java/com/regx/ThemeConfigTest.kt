package com.regx

import com.regx.customization.Appearance
import com.regx.customization.AnimationConfig
import com.regx.customization.HomeConfig
import com.regx.customization.MiniPlayerConfig
import com.regx.customization.NavigationConfig
import com.regx.customization.NowPlayingConfig
import com.regx.customization.NpBackground
import com.regx.customization.NpLayout
import com.regx.customization.BaseTheme
import com.regx.customization.ColorHex
import com.regx.customization.HomeSection
import com.regx.customization.NavTab
import com.regx.customization.Presets
import com.regx.customization.StudioSection
import com.regx.customization.ThemeConfig
import com.regx.customization.ThemeJson
import com.regx.customization.TypographyConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ThemeConfigTest {
    @Test fun roundTripsEverySetting() {
        val custom = ThemeConfig(
            appearance = Appearance(base = BaseTheme.AMOLED, accent = "#00E5C3", gradientAngle = 45, cornerScale = 1.3f),
            typography = TypographyConfig(scale = 1.1f, headingWeight = 600),
        ).let { it.copy(home = it.home.copy(hidden = setOf(HomeSection.TRENDING), order = HomeSection.entries.reversed())) }
        val back = ThemeJson.decode(ThemeJson.encode(custom))
        assertEquals(custom.sanitized(), back)
    }

    @Test fun exportImportKeepsTheName() {
        val (name, cfg) = ThemeJson.import(ThemeJson.export("Night drive", Presets.neon.config))
        assertEquals("Night drive", name)
        assertEquals(Presets.neon.config.sanitized(), cfg)
    }

    @Test fun partialAndUnknownJsonFallsBackToDefaults() {
        val (_, cfg) = ThemeJson.import("""{"appearance":{"accent":"#FF0000","futureKey":1},"newSection":{"x":2},"miniPlayer":{"layout":"HOLOGRAM"}}""")
        assertEquals("#FF0000", cfg.appearance.accent)
        assertEquals(ThemeConfig().miniPlayer.layout, cfg.miniPlayer.layout) // unknown enum value → default
        assertEquals(ThemeConfig().glass, cfg.glass)
    }

    @Test fun clampsOutOfRangeValues() {
        val (_, cfg) = ThemeJson.import("""{"appearance":{"gradientStrength":7,"gradientAngle":-90,"accent":"not a colour"},"typography":{"scale":9,"headingWeight":950},"home":{"shortcutCount":5,"order":["MIXES"]}}""")
        assertEquals(1f, cfg.appearance.gradientStrength)
        assertEquals(270, cfg.appearance.gradientAngle)
        assertEquals("#6D6FE3", cfg.appearance.accent)
        assertEquals(1.3f, cfg.typography.scale)
        assertEquals(700, cfg.typography.headingWeight)
        assertTrue(cfg.home.shortcutCount in listOf(4, 6))
        assertEquals(HomeSection.MIXES, cfg.home.order.first())
        assertEquals(HomeSection.entries.toSet(), cfg.home.order.toSet()) // missing sections added back
    }

    @Test fun homeCanNeverBeHidden() {
        val cfg = ThemeConfig().let { it.copy(navigation = it.navigation.copy(hidden = setOf(NavTab.HOME, NavTab.SEARCH))) }.sanitized()
        assertEquals(setOf(NavTab.SEARCH), cfg.navigation.hidden)
        assertEquals(listOf(NavTab.HOME, NavTab.LIBRARY), cfg.navigation.visibleTabs)
    }

    @Test fun resetTouchesOnlyItsSection() {
        val changed = ThemeConfig(appearance = Appearance(accent = "#FF0000"), typography = TypographyConfig(scale = 1.2f))
        val reset = StudioSection.APPEARANCE.reset(changed)
        assertEquals(Appearance(), reset.appearance)
        assertEquals(1.2f, reset.typography.scale)
    }

    @Test fun rejectsNonThemes() {
        for (bad in listOf("hello", "[1,2,3]", """{"name":"x"}""")) {
            try { ThemeJson.import(bad); fail("accepted $bad") } catch (e: IllegalArgumentException) { assertNotNull(e.message) }
        }
    }

    @Test fun presetsAreValid() {
        assertEquals(Presets.all.size, Presets.all.map { it.id }.toSet().size)
        for (p in Presets.all) {
            val a = p.config.appearance
            for (hex in listOf(a.accent, a.customBackground, a.gradientColor, a.gradientSecondColor, p.config.glass.tint)) {
                assertNotNull("${p.name}: $hex", ColorHex.parse(hex))
            }
            assertEquals(p.config.sanitized(), ThemeJson.decode(ThemeJson.encode(p.config)))
        }
    }

    @Test fun parsesHexForms() {
        assertEquals(0xFFFF0000.toInt(), ColorHex.parse("#F00"))
        assertEquals(0xFF6D6FE3.toInt(), ColorHex.parse("6d6fe3"))
        assertEquals(0x806D6FE3.toInt(), ColorHex.parse("#806D6FE3"))
        assertEquals(null, ColorHex.parse("#12345"))
        assertEquals("#6D6FE3", ColorHex.format(0xFF6D6FE3.toInt()))
    }

    @Test fun presetsChangeTheLookButKeepYourLayout() {
        val mine = ThemeConfig(
            home = HomeConfig(order = HomeSection.entries.reversed(), hidden = setOf(HomeSection.TRENDING), shortcutCount = 4),
            navigation = NavigationConfig(order = listOf(NavTab.LIBRARY, NavTab.HOME, NavTab.SEARCH), hidden = setOf(NavTab.SEARCH)),
            miniPlayer = MiniPlayerConfig(showPrevious = true, showLike = false),
            nowPlaying = NowPlayingConfig(layout = NpLayout.CLASSIC),
            animations = AnimationConfig(intensity = 0.5f),
        ).sanitized()
        val after = mine.withLookOf(com.regx.customization.Presets.neon.config)
        assertEquals(mine.home, after.home)
        assertEquals(mine.navigation.order, after.navigation.order)
        assertEquals(mine.navigation.hidden, after.navigation.hidden)
        assertEquals(true, after.miniPlayer.showPrevious)
        assertEquals(false, after.miniPlayer.showLike)
        assertEquals(NpLayout.CLASSIC, after.nowPlaying.layout)
        assertEquals(0.5f, after.animations.intensity)
        assertEquals("#00E5C3", after.appearance.accent)
        assertEquals(NpBackground.ANIMATED, after.nowPlaying.background)
        assertEquals(after, after.withLookOf(com.regx.customization.Presets.neon.config))
    }

    /** Apple's Liquid Glass rules: glass on the floating layer only, untinted, labelled tabs. */
    @Test fun iosGlassFollowsTheLiquidGlassRules() {
        for (p in listOf(Presets.iosGlassDark, Presets.iosGlassLight)) {
            val g = p.config.sanitized().glass
            assertTrue(p.name, g.enabled && g.specular)
            assertEquals(p.name, false, g.cards.blur)                  // content layer stays solid
            assertTrue(p.name, g.navigation.blur && g.miniPlayer.blur)  // floating layer is glass
            assertTrue(p.name, g.navigation.opacity in 0.6f..0.8f && g.miniPlayer.opacity in 0.6f..0.8f)
            assertEquals(p.name, 0f, g.tintStrength)                   // no colour of its own
            assertEquals(p.name, com.regx.customization.NavLabels.ALWAYS, p.config.navigation.labels)
            // Round-trips through the theme file format.
            assertEquals(p.config.sanitized(), ThemeJson.decode(ThemeJson.encode(p.config)))
        }
        assertTrue(Presets.all.map { it.id }.toSet().size == Presets.all.size)
    }
}
