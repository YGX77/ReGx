package com.regx.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.regx.AppContainer
import com.regx.customization.ArtShape
import com.regx.customization.CardLayout
import com.regx.customization.MiniLayout
import com.regx.customization.NavLabels
import com.regx.customization.NpLayout
import com.regx.customization.Presets
import com.regx.customization.ThemeConfig
import com.regx.data.AudioQuality
import com.regx.data.Settings
import com.regx.ui.components.PrimaryButton
import com.regx.ui.components.SecondaryButton
import com.regx.ui.components.TintButton
import com.regx.ui.components.tappable
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxType
import com.regx.ui.theme.hexColor
import kotlinx.coroutines.launch

/** Where to go when the setup ends from the last page. */
enum class SetupExit { HOME, SIGN_IN, LOCAL, SPOTIFY }

/**
 * First-run setup: a welcome, seven pages of choices with a picture of each option (look, accent,
 * player, mini player and tabs, Home, sound, motion and glass), then "bring your music". Every choice is
 * applied at once, so the app (and these pages) change colour as you pick. Skip keeps what is set.
 * Open again any time from Settings.
 */
@Composable
fun SetupFlow(container: AppContainer, startPage: Int = 0, onDone: (exit: SetupExit, page: Int) -> Unit) {
    val c = ReGx.colors
    val scope = rememberCoroutineScope()
    val cfg = ReGx.config
    val settings by container.settings.settings.collectAsState(Settings())
    val repo = container.customization
    val pages = 9
    // Coming back from a screen opened on the last page reopens that page.
    val pager = rememberPagerState(initialPage = startPage.coerceIn(0, pages - 1)) { pages }
    fun go(page: Int) = scope.launch { pager.animateScrollToPage(page.coerceIn(0, pages - 1)) }
    fun finish(exit: SetupExit) = scope.launch { container.settings.setSetupDone(true); onDone(exit, pager.currentPage) }
    fun set(f: (ThemeConfig) -> ThemeConfig) = repo.update(f)

    BackHandler(enabled = pager.currentPage > 0) { go(pager.currentPage - 1) }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.gradient, Color.Transparent))))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Progress and Skip.
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(pages) { i ->
                        val w by animateDpAsState(if (i == pager.currentPage) 22.dp else 7.dp, label = "dot")
                        val col by animateColorAsState(if (i <= pager.currentPage) c.accent else c.border, label = "dotc")
                        Box(Modifier.size(w, 7.dp).clip(CircleShape).background(col))
                    }
                }
                if (pager.currentPage < pages - 1) TintButton("Skip") { finish(SetupExit.HOME) }
            }

            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1) { page ->
                when (page) {
                    0 -> Welcome()
                    1 -> Page("Pick a look", "Colours, glass and type in one tap. Change any detail later in the Studio.") {
                        Grid(Presets.all.size) { i ->
                            val p = Presets.all[i]
                            Option(p.name, p.description, cfg == cfg.withLookOf(p.config), { repo.apply(cfg.withLookOf(p.config)) }) {
                                ThemeMock(p.config, Modifier.height(170.dp))
                            }
                        }
                    }
                    2 -> Page("Your colour", "The accent used for buttons, the playing song and highlights.") {
                        val accents = listOf("#6D6FE3", "#3CC8C8", "#1DB954", "#FF7A59", "#F48FB1", "#FFD166", "#B06DE3", "#EDEDED")
                        Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) { ThemeMock(cfg, Modifier.height(220.dp)) }
                        Grid(accents.size + 1, columns = 5) { i ->
                            val hex = accents.getOrNull(i)
                            val selected = if (hex == null) cfg.appearance.dynamicAccent else !cfg.appearance.dynamicAccent && cfg.appearance.accent.equals(hex, true)
                            Column(Modifier.tappable({
                                set { it.copy(appearance = if (hex == null) it.appearance.copy(dynamicAccent = true) else it.appearance.copy(accent = hex, dynamicAccent = false)) }
                            }), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                AccentDot(hex?.let { hexColor(it) }, selected)
                                Text(if (hex == null) "Artwork" else " ", style = ReGxType.caption, color = c.textMuted)
                            }
                        }
                        Hint("“Artwork” takes the accent from the cover of the song that is playing.")
                    }
                    3 -> Page("The player", "How Now Playing looks while a song plays.") {
                        val layouts = listOf(
                            Triple(NpLayout.LYRICS_FIRST, "Lyrics first", "Synced lyrics fill the screen"),
                            Triple(NpLayout.CLASSIC, "Classic", "Big cover, lyrics below"),
                            Triple(NpLayout.IMMERSIVE, "Immersive", "Edge-to-edge artwork"),
                            Triple(NpLayout.MINIMAL, "Minimal", "Just the words"),
                        )
                        Grid(layouts.size) { i ->
                            val (l, name, desc) = layouts[i]
                            Option(name, desc, cfg.nowPlaying.layout == l, { set { it.copy(nowPlaying = it.nowPlaying.copy(layout = l)) } }) {
                                PlayerLayoutMock(l, Modifier.height(170.dp))
                            }
                        }
                        Section("Cover shape")
                        Grid(ArtShape.entries.size, columns = 4) { i ->
                            val s = ArtShape.entries[i]
                            SmallOption(s.name.lowercase().replaceFirstChar { it.uppercase() }, cfg.nowPlaying.artShape == s, {
                                set { it.copy(nowPlaying = it.nowPlaying.copy(artShape = s), miniPlayer = it.miniPlayer.copy(artShape = s)) }
                            }) { ArtShapeMock(s) }
                        }
                    }
                    4 -> Page("Mini player and tabs", "What sits at the bottom of every screen.") {
                        val minis = listOf(
                            Triple(MiniLayout.FLOATING, "Floating", "A card above the tabs"),
                            Triple(MiniLayout.BAR, "Bar", "Full width, flat"),
                            Triple(MiniLayout.PILL, "Pill", "Small and rounded"),
                            Triple(MiniLayout.MINIMAL, "Minimal", "Title and play only"),
                        )
                        Grid(minis.size) { i ->
                            val (l, name, desc) = minis[i]
                            Option(name, desc, cfg.miniPlayer.layout == l, { set { it.copy(miniPlayer = it.miniPlayer.copy(layout = l)) } }) {
                                MiniPlayerMock(l, Modifier.height(170.dp))
                            }
                        }
                        Section("Tab labels")
                        val labels = listOf(NavLabels.NEVER to "Icons only", NavLabels.ACTIVE to "Active tab", NavLabels.ALWAYS to "Always")
                        Grid(labels.size, columns = 3) { i ->
                            val (l, name) = labels[i]
                            SmallOption(name, cfg.navigation.labels == l, { set { it.copy(navigation = it.navigation.copy(labels = l)) } }) {
                                NavMock(l, Modifier.fillMaxWidth().height(30.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)))
                            }
                        }
                    }
                    5 -> Page("Your Home", "How shelves of songs, albums and mixes are laid out.") {
                        val layouts = listOf(
                            Triple(CardLayout.CARDS, "Cards", "Rows of covers"),
                            Triple(CardLayout.LARGE_CARDS, "Large cards", "Bigger artwork"),
                            Triple(CardLayout.LIST, "List", "Compact rows with text"),
                            Triple(CardLayout.COMPACT, "Compact", "More covers, less text"),
                        )
                        Grid(layouts.size) { i ->
                            val (l, name, desc) = layouts[i]
                            Option(name, desc, cfg.home.cardLayout == l, { set { it.copy(home = it.home.copy(cardLayout = l)) } }) {
                                HomeLayoutMock(l, Modifier.height(170.dp))
                            }
                        }
                        ToggleRow("Greeting", "“Good evening” at the top of Home", cfg.home.greeting) { v -> set { it.copy(home = it.home.copy(greeting = v)) } }
                    }
                    6 -> Page("Sound", "How songs stream and flow into each other.") {
                        Section("Audio quality")
                        Grid(2) { i ->
                            val best = i == 0
                            Option(if (best) "Best" else "Data saver", if (best) "Highest bitrate (≈160 kbps)" else "Smallest stream, less data",
                                (settings.audioQuality == AudioQuality.BEST) == best,
                                { scope.launch { container.settings.setAudioQuality(if (best) AudioQuality.BEST else AudioQuality.DATA_SAVER) } }) {
                                Box(Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) { QualityMock(best) }
                            }
                        }
                        Section("Crossfade")
                        val fades = listOf(0, 3, 6, 12)
                        Grid(fades.size, columns = 2) { i ->
                            val s = fades[i]
                            Option(if (s == 0) "Off" else "$s seconds", if (s == 0) "One song, then the next" else "Songs overlap and fade",
                                settings.crossfadeSec == s, { scope.launch { container.settings.setCrossfade(s) } }) {
                                CrossfadeMock(s, Modifier.padding(8.dp))
                            }
                        }
                        ToggleRow("Autoplay", "When the queue ends, keep going with similar songs", settings.autoplay) { v -> scope.launch { container.settings.setAutoplay(v) } }
                    }
                    7 -> Page("Motion and glass", "How lively the app feels.") {
                        Section("Animations")
                        val levels = listOf(0f to "Off", 0.5f to "Subtle", 1f to "Normal", 1.5f to "Expressive")
                        Grid(levels.size, columns = 2) { i ->
                            val (v, name) = levels[i]
                            Option(name, null, !cfg.performanceMode && cfg.animations.intensity == v, {
                                set { it.copy(animations = it.animations.copy(intensity = v), performanceMode = false) }
                            }) { MotionMock(v) }
                        }
                        Section("Glass")
                        Grid(2) { i ->
                            val on = i == 0
                            Option(if (on) "Frosted glass" else "Solid", if (on) "Bars blur what's behind them" else "Plain, a little faster",
                                cfg.glass.enabled == on && !cfg.performanceMode, { set { it.copy(glass = it.glass.copy(enabled = on), performanceMode = false) } }) {
                                GlassMock(on, Modifier.padding(6.dp))
                            }
                        }
                        ToggleRow("Performance mode", "No blur and minimal motion, for older phones", cfg.performanceMode) { v -> set { it.copy(performanceMode = v) } }
                    }
                    8 -> Page("Bring your music", "All optional. Tap one to finish the setup and open it, or start listening.") {
                        ActionCard(Icons.Rounded.Person, "Sign in to YouTube Music", "Your playlists, albums, likes and personal mixes") { finish(SetupExit.SIGN_IN) }
                        ActionCard(Icons.Rounded.Link, "Import from Spotify", "Paste a playlist or album link; ReGx finds the songs") { finish(SetupExit.SPOTIFY) }
                        ActionCard(Icons.Rounded.PhoneAndroid, "Music on this phone", "Play the audio files stored on your phone") { finish(SetupExit.LOCAL) }
                        ActionCard(Icons.Rounded.Download, "Downloads", "Later: tap the arrow on any album, or Download in a song's menu, to listen offline") {}
                    }
                }
            }

            // Last page has its own buttons; the rest get Back / Next.
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (pager.currentPage > 0) SecondaryButton("Back", null, { go(pager.currentPage - 1) })
                Spacer(Modifier.weight(1f))
                if (pager.currentPage < pages - 1) PrimaryButton(if (pager.currentPage == 0) "Let's go" else "Next", null, { go(pager.currentPage + 1) })
                else PrimaryButton("Start listening", null, { finish(SetupExit.HOME) })
            }
        }
    }
}

// ---- Page building blocks ---------------------------------------------------------------------

@Composable
private fun Welcome() {
    val c = ReGx.colors
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(96.dp).clip(CircleShape).background(Brush.linearGradient(listOf(c.accent, lerp(c.accent, Color(0xFFB06DE3), 0.7f)))),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.GraphicEq, null, tint = c.onAccent, modifier = Modifier.size(52.dp)) }
        Spacer(Modifier.height(24.dp))
        Text("Welcome to ReGx", style = ReGxType.display, color = c.text, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            "A few quick choices to make it yours: the look, the player, Home, sound and motion. Each option shows how it looks, and everything changes as you tap. You can change it all later in the Studio.",
            style = ReGxType.body16, color = c.textMuted, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Page(title: String, subtitle: String, content: @Composable () -> Unit) {
    val c = ReGx.colors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, style = ReGxType.title, color = c.text)
        Text(subtitle, style = ReGxType.body14, color = c.textMuted)
        Spacer(Modifier.height(4.dp))
        content()
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Section(title: String) {
    Text(title, style = ReGxType.subhead, color = ReGx.colors.text, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun Hint(text: String) = Text(text, style = ReGxType.body14, color = ReGx.colors.textDim)

/** Options laid out [columns] per row. */
@Composable
private fun Grid(count: Int, columns: Int = 2, cell: @Composable (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        (0 until count).chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { i -> Box(Modifier.weight(1f)) { cell(i) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A choice with a picture, a name, a line of explanation and a check when selected. */
@Composable
private fun Option(name: String, description: String?, selected: Boolean, onClick: () -> Unit, preview: @Composable BoxScope.() -> Unit) {
    val c = ReGx.colors
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) c.accentSubtle else c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.border, shape)
            .tappable(onClick).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            preview()
            if (selected) Box(Modifier.align(Alignment.TopEnd).size(22.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, "Selected", tint = c.onAccent, modifier = Modifier.size(15.dp))
            }
        }
        Text(name, style = ReGxType.label14, color = if (selected) c.accent else c.text)
        description?.let { Text(it, style = ReGxType.caption, color = c.textMuted) }
    }
}

@Composable
private fun SmallOption(name: String, selected: Boolean, onClick: () -> Unit, preview: @Composable () -> Unit) {
    val c = ReGx.colors
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(if (selected) c.accentSubtle else c.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) c.accent else c.border, shape).tappable(onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        preview()
        Text(name, style = ReGxType.label13, color = if (selected) c.accent else c.text)
    }
}

@Composable
private fun ToggleRow(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.label14, color = c.text)
            Text(description, style = ReGxType.caption, color = c.textMuted)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent))
    }
}

/** A large action row on the "Your music" page. */
@Composable
internal fun ActionCard(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    val c = ReGx.colors
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(c.surface).border(1.dp, c.border, shape).tappable(onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(c.accentSubtle), contentAlignment = Alignment.Center) { Icon(icon, null, tint = c.accent) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = ReGxType.label14, color = c.text)
            Text(description, style = ReGxType.body14, color = c.textMuted)
        }
    }
}
