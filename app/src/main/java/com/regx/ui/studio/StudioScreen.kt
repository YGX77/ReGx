package com.regx.ui.studio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SpaceDashboard
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ViewDay
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.regx.customization.Appearance
import com.regx.customization.ArtPosition
import com.regx.customization.ArtShape
import com.regx.customization.BaseTheme
import com.regx.customization.CardLayout
import com.regx.customization.ControlLayout
import com.regx.customization.FontChoice
import com.regx.customization.GradientSource
import com.regx.customization.HomeSection
import com.regx.customization.IconStyle
import com.regx.customization.LyricsAlign
import com.regx.customization.LyricsColor
import com.regx.customization.MiniColor
import com.regx.customization.MiniLayout
import com.regx.customization.NavBackground
import com.regx.customization.NavIndicator
import com.regx.customization.NavLabels
import com.regx.customization.NavTab
import com.regx.customization.NpBackground
import com.regx.customization.NpLayout
import com.regx.customization.PlayButton
import com.regx.customization.Preset
import com.regx.customization.Presets
import com.regx.customization.ProgressStyle
import com.regx.customization.SavedTheme
import com.regx.customization.SeekStyle
import com.regx.customization.StudioSection
import com.regx.customization.SurfaceGlass
import com.regx.customization.ThemeConfig
import com.regx.model.Source
import com.regx.model.Track
import com.regx.playback.PlayerState
import com.regx.ui.LocalScreenEnv
import com.regx.ui.MiniPlayer
import com.regx.ui.NavBar
import com.regx.ui.ScreenGradient
import com.regx.ui.Tab
import com.regx.ui.components.Artwork
import com.regx.ui.components.MonoLabel
import com.regx.ui.components.artShape
import com.regx.ui.components.QuickTile
import com.regx.ui.components.TintButton
import com.regx.ui.components.tappable
import com.regx.ui.theme.LocalNowPlayingPalette
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxShapes
import com.regx.ui.theme.ReGxType
import com.regx.ui.theme.buildColors
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private fun StudioSection.icon(): ImageVector = when (this) {
    StudioSection.APPEARANCE -> Icons.Rounded.Palette
    StudioSection.GLASS -> Icons.Rounded.BlurOn
    StudioSection.HOME -> Icons.Rounded.Home
    StudioSection.MINI_PLAYER -> Icons.Rounded.ViewDay
    StudioSection.NOW_PLAYING -> Icons.Rounded.Lyrics
    StudioSection.NAVIGATION -> Icons.Rounded.SpaceDashboard
    StudioSection.ANIMATIONS -> Icons.Rounded.Animation
    StudioSection.TYPOGRAPHY -> Icons.Rounded.TextFields
}

private fun StudioSection.blurb(): String = when (this) {
    StudioSection.APPEARANCE -> "Theme, accent, background, gradients, artwork colours, corners"
    StudioSection.GLASS -> "Blur, transparency, tint, borders, dimming, saturation"
    StudioSection.HOME -> "Section order, visibility, card layout, artwork size"
    StudioSection.MINI_PLAYER -> "Layout, artwork, buttons, progress, colour, size"
    StudioSection.NOW_PLAYING -> "Layout, artwork shape, background, controls, lyrics, seek bar"
    StudioSection.NAVIGATION -> "Tab order, hidden tabs, icons, labels, indicator"
    StudioSection.ANIMATIONS -> "Intensity, speed, and each animation on or off"
    StudioSection.TYPOGRAPHY -> "Font, size, weight, letter spacing"
}

/**
 * The Customization Studio. Every change applies live across the app (and is saved shortly
 * after); each category page keeps a live preview pinned above its controls.
 */
@Composable
fun StudioScreen(initialPage: String? = null) {
    var page by rememberSaveable { mutableStateOf(initialPage) }
    // Opened at a page from Settings: Back leaves the Studio from there instead of going to its home.
    BackHandler(enabled = page != null && page != initialPage) { page = null }
    val env = LocalScreenEnv.current
    when (val p = page) {
        null -> StudioHome(onOpen = { page = it })
        "themes" -> ThemesPage(onBack = { if (initialPage != null) env.nav.back() else page = null })
        else -> CategoryPage(StudioSection.valueOf(p), onBack = { if (initialPage != null) env.nav.back() else page = null })
    }
}

// ---- Studio home --------------------------------------------------------------------------------

@Composable
private fun StudioHome(onOpen: (String) -> Unit) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val repo = env.container.customization
    val cfg = ReGx.config
    val saved by repo.saved.collectAsState()
    var saveDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { StudioTopBar("Customization Studio", onBack = { env.nav.back() }) }
        item { LivePreview(Modifier.padding(16.dp)) }
        item {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Themes", style = ReGxType.heading, color = c.text, modifier = Modifier.weight(1f))
                TintButton("Manage") { onOpen("themes") }
            }
        }
        item {
            LazyRow(contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(Presets.all, key = { "p" + it.id }) { p -> ThemeSwatch(p.name, p.config, cfg == cfg.withLookOf(p.config)) { repo.apply(cfg.withLookOf(p.config)) } }
                items(saved, key = { "s" + it.id }) { t -> ThemeSwatch(t.name, t.config, cfg == t.config) { repo.apply(t.config) } }
            }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TintButton("Save as theme", Icons.Rounded.Save) { saveDialog = true }
                TintButton("Reset everything", Icons.Rounded.RestartAlt) { confirmReset = true }
            }
        }
        item {
            Group("Performance", Modifier.padding(top = 10.dp)) {
                SwitchRow("Performance mode", cfg.performanceMode, "Turns off blur, moving backgrounds and most animation. Use on slower phones or to save battery.") { v -> repo.update { it.copy(performanceMode = v) } }
            }
        }
        item { Text("Categories", style = ReGxType.heading, color = c.text, modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)) }
        items(StudioSection.entries, key = { it.name }) { s ->
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(ReGxShapes.md).background(c.surface).tappable({ onOpen(s.name) }).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(Modifier.size(40.dp).clip(ReGxShapes.md).background(c.accentSubtle), contentAlignment = Alignment.Center) { Icon(s.icon(), null, tint = c.accent) }
                Column(Modifier.weight(1f)) {
                    Text(s.label, style = ReGxType.label14, color = c.text)
                    Text(s.blurb(), style = ReGxType.body14, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.textDim)
            }
        }
    }

    if (saveDialog) NameDialog("Save as theme", "My theme", "Save", onDismiss = { saveDialog = false }) { name ->
        saveDialog = false; repo.saveAs(name); env.toast("Saved “$name”")
    }
    if (confirmReset) ConfirmDialog("Reset everything?", "Every setting goes back to the ReGx default look. Your saved themes are kept.", "Reset", onDismiss = { confirmReset = false }) {
        confirmReset = false; repo.resetAll()
    }
}

@Composable
private fun StudioTopBar(title: String, onBack: () -> Unit, onReset: (() -> Unit)? = null) {
    val c = ReGx.colors
    Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.text) }
        Text(title, style = ReGxType.subhead, color = c.text, modifier = Modifier.weight(1f))
        if (onReset != null) TextButton(onClick = onReset) { Text("Reset section", style = ReGxType.label13, color = c.accent) }
    }
}

/** A theme as a little card drawn in its own colours. */
@Composable
private fun ThemeSwatch(name: String, config: ThemeConfig, active: Boolean, onClick: () -> Unit) {
    val colors = remember(config.appearance) { buildColors(config.appearance, null) }
    val c = ReGx.colors
    Column(Modifier.width(112.dp).tappable(onClick), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(112.dp, 140.dp).clip(ReGxShapes.lg).background(colors.bg)
                .then(if (active) Modifier.border(2.dp, c.accent, ReGxShapes.lg) else Modifier.border(1.dp, c.border, ReGxShapes.lg))
        ) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(colors.gradient, Color.Transparent))))
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(50.dp, 8.dp).clip(CircleShape).background(colors.text.copy(alpha = 0.8f)))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) { Box(Modifier.size(42.dp, 18.dp).clip(ReGxShapes.sm).background(colors.surface)) }
                }
                Box(Modifier.size(88.dp, 18.dp).clip(ReGxShapes.sm).background(colors.surfaceStrong))
            }
            Box(Modifier.align(Alignment.BottomCenter).padding(10.dp).fillMaxWidth().height(22.dp).clip(ReGxShapes.sm).background(colors.accentSubtle)) {
                Box(Modifier.align(Alignment.CenterEnd).padding(4.dp).size(14.dp).clip(CircleShape).background(colors.accent))
            }
        }
        Text(name, style = ReGxType.label13, color = if (active) c.accent else c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

// ---- Live previews --------------------------------------------------------------------------------

private val SampleTrack = Track("yt:preview", Source.YOUTUBE, "Signal Fires", "The Low Lanterns", null, null, 238_000, "ytm://preview", null)

/** A miniature of the app (gradient, header, tiles, mini player, nav) in the current settings. */
@Composable
private fun LivePreview(modifier: Modifier = Modifier, showNav: Boolean = true) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val cfg = ReGx.config
    val state = env.player.let { if (it.current != null) it else PlayerState(current = SampleTrack, positionMs = 92_000, durationMs = 238_000, isPlaying = true) }
    Box(modifier.fillMaxWidth().height(if (showNav) 300.dp else 200.dp).clip(ReGxShapes.xl).border(1.dp, c.border, ReGxShapes.xl).background(c.bg)) {
        ScreenGradient(Modifier.fillMaxSize())
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (cfg.home.greeting) "Good evening" else "Home", style = ReGxType.title, color = c.text)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickTile("Liked Songs", null, {}, Modifier.weight(1f), solid = true, icon = androidx.compose.material.icons.Icons.Rounded.Lyrics)
                QuickTile(state.current?.title ?: "Mix", state.current?.artworkUri, {}, Modifier.weight(1f))
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            MiniPlayer(state, liked = true, cfg = cfg, palette = LocalNowPlayingPalette.current, haze = null, onOpen = {}, onToggle = {}, onNext = {}, onPrevious = {}, onLike = {})
            if (showNav) Box(Modifier.background(if (cfg.navigation.background == NavBackground.GRADIENT_FADE) Color.Transparent else c.bg)) { NavBar(cfg.navigation, Tab.HOME) {} }
        }
    }
}

/** Now Playing miniature: background, lyrics in the chosen look, seek bar and play button. */
@Composable
private fun NowPlayingPreview() {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val cfg = ReGx.config
    val np = cfg.nowPlaying
    val palette = LocalNowPlayingPalette.current
    val art = env.player.current?.artworkUri
    val activeColor = when (np.lyrics.activeColor) { LyricsColor.WHITE -> Color.White; LyricsColor.ACCENT -> c.accent; LyricsColor.ARTWORK -> palette?.vibrant ?: Color.White }
    Box(Modifier.padding(16.dp).fillMaxWidth().height(260.dp).clip(ReGxShapes.xl).background(palette?.deep ?: Color(0xFF101018))) {
        if (np.background == NpBackground.BLURRED_ART && art != null) AsyncImage(art, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(40.dp) else Modifier))
        if (np.background == NpBackground.ART_GRADIENT || np.background == NpBackground.ANIMATED) Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(palette?.vibrant?.copy(alpha = 0.6f) ?: c.accent.copy(alpha = 0.5f), Color.Transparent))))
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = cfg.glass.dimming * 0.8f)))
        Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Artwork(art, env.player.current?.title ?: "ReGx", Modifier.size(56.dp), artShape(np.artShape), 56.dp)
            val align = if (np.lyrics.align == LyricsAlign.CENTER) TextAlign.Center else TextAlign.Start
            Text("for the ones still on the road", style = ReGxType.lyric((np.lyrics.size * 0.7f).toInt()), color = Color.White.copy(alpha = np.lyrics.inactiveOpacity), textAlign = align, modifier = Modifier.fillMaxWidth())
            Text("Every window is a signal fire", style = ReGxType.lyric((np.lyrics.size * 0.7f).toInt()).copy(shadow = if (np.lyrics.glow) Shadow(activeColor.copy(alpha = 0.4f), blurRadius = 24f) else null), color = activeColor, textAlign = align, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(when (np.seek) { SeekStyle.LINE -> 2.dp; SeekStyle.THICK -> 5.dp; SeekStyle.WAVE -> 3.dp }).clip(CircleShape).background(Color.White.copy(alpha = 0.25f))) {
                Box(Modifier.fillMaxWidth(0.4f).height(6.dp).background(Color.White))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                val size = when (np.controls) { ControlLayout.COMPACT -> 44.dp; ControlLayout.LARGE -> 64.dp; else -> 54.dp }
                val bg = if (np.playButton == PlayButton.CIRCLE_WHITE) Color.White else c.accent
                Box(Modifier.size(size).clip(if (np.playButton == PlayButton.SQUIRCLE_ACCENT) ReGxShapes.lg else CircleShape).background(bg))
            }
        }
    }
}

// ---- Category pages ---------------------------------------------------------------------------------

@Composable
private fun CategoryPage(section: StudioSection, onBack: () -> Unit) {
    val env = LocalScreenEnv.current
    val repo = env.container.customization
    val cfg = ReGx.config
    val list = rememberLazyListState()
    val update: ((ThemeConfig) -> ThemeConfig) -> Unit = { repo.update(it) }
    var confirmReset by remember { mutableStateOf(false) }
    // Essentials first; the fine-tuning controls are one tap away.
    var all by androidx.compose.runtime.saveable.rememberSaveable(section) { mutableStateOf(false) }

    // Drag-and-drop for the Home section and nav tab lists (keys "home:X" / "nav:X").
    val reorder = rememberReorderableLazyListState(list) { from, to ->
        val f = from.key as? String ?: return@rememberReorderableLazyListState
        val t = to.key as? String ?: return@rememberReorderableLazyListState
        if (f.startsWith("home:") && t.startsWith("home:")) update { c ->
            val order = c.home.order.toMutableList()
            val a = order.indexOf(HomeSection.valueOf(f.removePrefix("home:"))); val b = order.indexOf(HomeSection.valueOf(t.removePrefix("home:")))
            if (a >= 0 && b >= 0) order.add(b, order.removeAt(a))
            c.copy(home = c.home.copy(order = order))
        }
        if (f.startsWith("nav:") && t.startsWith("nav:")) update { c ->
            val order = c.navigation.order.toMutableList()
            val a = order.indexOf(NavTab.valueOf(f.removePrefix("nav:"))); val b = order.indexOf(NavTab.valueOf(t.removePrefix("nav:")))
            if (a >= 0 && b >= 0) order.add(b, order.removeAt(a))
            c.copy(navigation = c.navigation.copy(order = order))
        }
    }

    Column(Modifier.fillMaxSize().padding(top = env.contentPadding.calculateTopPadding())) {
        StudioTopBar(section.label, onBack, onReset = { confirmReset = true })
        // Pinned live preview.
        when (section) {
            StudioSection.NOW_PLAYING -> NowPlayingPreview()
            StudioSection.TYPOGRAPHY -> TypePreview()
            else -> LivePreview(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), showNav = section != StudioSection.MINI_PLAYER)
        }
        LazyColumn(state = list, modifier = Modifier.weight(1f), contentPadding = PaddingValues(bottom = env.contentPadding.calculateBottomPadding())) {
            when (section) {
                StudioSection.APPEARANCE -> appearance(cfg, update, all)
                StudioSection.GLASS -> glass(cfg, update, all)
                StudioSection.HOME -> home(cfg, update, reorder, all)
                StudioSection.MINI_PLAYER -> miniPlayer(cfg, update, all)
                StudioSection.NOW_PLAYING -> nowPlaying(cfg, update, all)
                StudioSection.NAVIGATION -> navigation(cfg, update, reorder, all)
                StudioSection.ANIMATIONS -> animations(cfg, update, all)
                StudioSection.TYPOGRAPHY -> typography(cfg, update, all)
            }
            item {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    TintButton(if (all) "Show fewer options" else "Show all options") { all = !all }
                }
            }
        }
    }
    if (confirmReset) ConfirmDialog("Reset ${section.label}?", "Only this section goes back to its defaults.", "Reset", onDismiss = { confirmReset = false }) {
        confirmReset = false; repo.resetSection(section)
    }
}

private typealias Update = ((ThemeConfig) -> ThemeConfig) -> Unit

private fun LazyListScope.appearance(cfg: ThemeConfig, update: Update, all: Boolean) {
    val a = cfg.appearance
    fun set(f: (Appearance) -> Appearance) = update { it.copy(appearance = f(it.appearance)) }
    item {
        Group("Theme") {
            ChoiceRow("Base", BaseTheme.entries, a.base, ::pretty) { v -> set { it.copy(base = v) } }
            if (a.base == BaseTheme.CUSTOM) ColorRow("Background colour", a.customBackground) { v -> set { it.copy(customBackground = v) } }
        }
    }
    item {
        Group("Accent") {
            ColorRow("Accent colour", a.accent) { v -> set { it.copy(accent = v) } }
            SwitchRow("Accent follows the artwork", a.dynamicAccent, "The accent changes with every song.") { v -> set { it.copy(dynamicAccent = v) } }
            if (all) SwitchRow("Artwork colours", a.dynamicColors, "Tint the player, mini player and album headers with the cover's colours.") { v -> set { it.copy(dynamicColors = v) } }
        }
    }
    if (all) item {
        Group("Background gradient") {
            SwitchRow("Gradient", a.gradient) { v -> set { it.copy(gradient = v) } }
            if (a.gradient) {
                ChoiceRow("Colour from", GradientSource.entries, a.gradientSource, ::pretty) { v -> set { it.copy(gradientSource = v) } }
                if (a.gradientSource == GradientSource.CUSTOM) {
                    ColorRow("First colour", a.gradientColor) { v -> set { it.copy(gradientColor = v) } }
                    ColorRow("Second colour", a.gradientSecondColor) { v -> set { it.copy(gradientSecondColor = v) } }
                }
                SliderRow("Strength", a.gradientStrength, 0f..1f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(gradientStrength = v) } }
                SliderRow("Angle", a.gradientAngle.toFloat(), 0f..359f, format = { "${it.toInt()}°" }) { v -> set { it.copy(gradientAngle = v.toInt()) } }
            }
        }
    }
    if (all) item {
        Group("Shape") {
            SliderRow("Corner roundness", a.cornerScale, 0f..1.6f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(cornerScale = v) } }
        }
    }
}

@Composable
private fun SurfaceControls(title: String, s: SurfaceGlass, onChange: (SurfaceGlass) -> Unit) {
    Group(title) {
        SwitchRow("Blur", s.blur) { onChange(s.copy(blur = it)) }
        if (s.blur) SliderRow("Blur radius", s.blurRadius, 0f..80f, format = { "${it.toInt()} dp" }) { onChange(s.copy(blurRadius = it)) }
        SliderRow("Opacity", s.opacity, 0f..1f, format = { "${(it * 100).toInt()}%" }) { onChange(s.copy(opacity = it)) }
    }
}

private fun LazyListScope.glass(cfg: ThemeConfig, update: Update, all: Boolean) {
    val g = cfg.glass
    fun set(f: (com.regx.customization.Glass) -> com.regx.customization.Glass) = update { it.copy(glass = f(it.glass)) }
    item {
        Group("Glass") {
            SwitchRow("Glass effects", g.enabled, if (Build.VERSION.SDK_INT < 31) "Real blur needs Android 12 or newer; you'll get translucency instead." else null) { v -> set { it.copy(enabled = v) } }
            SliderRow("Blur intensity", g.intensity, 0f..2f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(intensity = v) } }
            SwitchRow("Light rim", g.specular, "The glass edge catches light along the top, like real glass") { v -> set { it.copy(specular = v) } }
        }
    }
    if (all) {
        item {
            Group("Tint and edges") {
                SwitchRow("Tint follows accent", g.tintFollowsAccent) { v -> set { it.copy(tintFollowsAccent = v) } }
                if (!g.tintFollowsAccent) ColorRow("Glass tint", g.tint) { v -> set { it.copy(tint = v) } }
                SliderRow("Tint strength", g.tintStrength, 0f..0.6f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(tintStrength = v) } }
                SliderRow("Border opacity", g.borderOpacity, 0f..0.6f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(borderOpacity = v) } }
                SliderRow("Background dimming", g.dimming, 0f..0.9f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(dimming = v) } }
                SliderRow("Saturation", g.saturation, 0f..2f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(saturation = v) } }
            }
        }
        item { SurfaceControls("Cards", g.cards) { s -> set { it.copy(cards = s) } } }
        item { SurfaceControls("Navigation bar", g.navigation) { s -> set { it.copy(navigation = s) } } }
        item { SurfaceControls("Mini-player", g.miniPlayer) { s -> set { it.copy(miniPlayer = s) } } }
    }
}

private fun LazyListScope.home(cfg: ThemeConfig, update: Update, reorder: sh.calvin.reorderable.ReorderableLazyListState, all: Boolean) {
    val h = cfg.home
    fun set(f: (com.regx.customization.HomeConfig) -> com.regx.customization.HomeConfig) = update { it.copy(home = f(it.home)) }
    item { MonoLabel("Drag to reorder, tap the eye to hide", Modifier.padding(start = 32.dp, top = 12.dp, bottom = 4.dp)) }
    items(h.order, key = { "home:${it.name}" }) { s ->
        ReorderableItem(reorder, key = "home:${s.name}") { dragging ->
            val c = ReGx.colors
            val hidden = s in h.hidden
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 3.dp).fillMaxWidth().clip(ReGxShapes.md).background(if (dragging) c.surfaceStrong else c.surface).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.DragHandle, "Reorder", tint = c.textDim, modifier = Modifier.draggableHandle().padding(6.dp))
                Text(s.label, style = ReGxType.label14, color = if (hidden) c.textDim else c.text, modifier = Modifier.weight(1f).padding(start = 6.dp))
                IconButton(onClick = { set { it.copy(hidden = if (hidden) it.hidden - s else it.hidden + s) } }) {
                    Icon(if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (hidden) "Show" else "Hide", tint = if (hidden) c.textDim else c.accent)
                }
            }
        }
    }
    item {
        Group("Layout", Modifier.padding(top = 8.dp)) {
            SwitchRow("Greeting", h.greeting, "“Good evening” instead of “Home”.") { v -> set { it.copy(greeting = v) } }
            ChoiceRow("Shortcuts", listOf(4, 6, 8), h.shortcutCount, { "$it" }) { v -> set { it.copy(shortcutCount = v) } }
            ChoiceRow("Card layout", CardLayout.entries, h.cardLayout, ::pretty) { v -> set { it.copy(cardLayout = v) } }
            if (all) SliderRow("Artwork size", h.artworkSize.toFloat(), 96f..200f, format = { "${it.toInt()} dp" }) { v -> set { it.copy(artworkSize = v.toInt()) } }
        }
    }
    if (all) item {
        Group("Recently played") {
            SwitchRow("Show as a list", h.recentAsList) { v -> set { it.copy(recentAsList = v) } }
            SliderRow("How many", h.recentCount.toFloat(), 3f..30f, steps = 26, format = { "${it.toInt()}" }) { v -> set { it.copy(recentCount = v.toInt()) } }
        }
    }
    if (all) item {
        Group("Recommendations") {
            SliderRow("Quick picks", h.quickPicksCount.toFloat(), 4f..24f, steps = 19, format = { "${it.toInt()}" }) { v -> set { it.copy(quickPicksCount = v.toInt()) } }
            SliderRow("Mixes", h.mixesCount.toFloat(), 1f..12f, steps = 10, format = { "${it.toInt()}" }) { v -> set { it.copy(mixesCount = v.toInt()) } }
            SliderRow("Trending", h.trendingCount.toFloat(), 4f..40f, steps = 35, format = { "${it.toInt()}" }) { v -> set { it.copy(trendingCount = v.toInt()) } }
        }
    }
}

private fun LazyListScope.miniPlayer(cfg: ThemeConfig, update: Update, all: Boolean) {
    val m = cfg.miniPlayer
    fun set(f: (com.regx.customization.MiniPlayerConfig) -> com.regx.customization.MiniPlayerConfig) = update { it.copy(miniPlayer = f(it.miniPlayer)) }
    item {
        Group("Layout") {
            ChoiceRow("Style", MiniLayout.entries, m.layout, ::pretty) { v -> set { it.copy(layout = v) } }
            ChoiceRow("Colour", MiniColor.entries, m.color, ::pretty) { v -> set { it.copy(color = v) } }
            ChoiceRow("Progress", ProgressStyle.entries, m.progress, ::pretty) { v -> set { it.copy(progress = v) } }
        }
    }
    if (all) item {
        Group("Artwork") {
            ChoiceRow("Position", ArtPosition.entries, m.artPosition, ::pretty) { v -> set { it.copy(artPosition = v) } }
            ChoiceRow("Shape", ArtShape.entries, m.artShape, ::pretty) { v -> set { it.copy(artShape = v) } }
            SliderRow("Size", m.artSize.toFloat(), 28f..60f, format = { "${it.toInt()} dp" }) { v -> set { it.copy(artSize = v.toInt()) } }
        }
    }
    item {
        Group("Buttons") {
            SwitchRow("Like", m.showLike) { v -> set { it.copy(showLike = v) } }
            if (all) SwitchRow("Previous", m.showPrevious) { v -> set { it.copy(showPrevious = v) } }
            if (all) SwitchRow("Play / pause", m.showPlayPause) { v -> set { it.copy(showPlayPause = v) } }
            SwitchRow("Next", m.showNext) { v -> set { it.copy(showNext = v) } }
            if (all) SwitchRow("Swipe gestures", m.swipeGestures, "Swipe sideways to skip, up to open.") { v -> set { it.copy(swipeGestures = v) } }
        }
    }
    if (all) item {
        Group("Size & spacing") {
            SliderRow("Height", m.height.toFloat(), 48f..84f, format = { "${it.toInt()} dp" }) { v -> set { it.copy(height = v.toInt()) } }
            SliderRow("Margin", m.margin.toFloat(), 0f..24f, format = { "${it.toInt()} dp" }) { v -> set { it.copy(margin = v.toInt()) } }
            SliderRow("Corner radius", m.cornerRadius.toFloat(), 0f..40f, format = { "${it.toInt()} dp" }) { v -> set { it.copy(cornerRadius = v.toInt()) } }
        }
    }
    if (all) item { SurfaceControls("Transparency & blur", cfg.glass.miniPlayer) { s -> update { it.copy(glass = it.glass.copy(miniPlayer = s)) } } }
}

private fun LazyListScope.nowPlaying(cfg: ThemeConfig, update: Update, all: Boolean) {
    val n = cfg.nowPlaying
    fun set(f: (com.regx.customization.NowPlayingConfig) -> com.regx.customization.NowPlayingConfig) = update { it.copy(nowPlaying = f(it.nowPlaying)) }
    fun lyr(f: (com.regx.customization.LyricsLook) -> com.regx.customization.LyricsLook) = set { it.copy(lyrics = f(it.lyrics)) }
    item {
        Group("Layout") {
            ChoiceRow("Layout", NpLayout.entries, n.layout, ::pretty) { v -> set { it.copy(layout = v) } }
            ChoiceRow("Artwork shape", ArtShape.entries, n.artShape, ::pretty) { v -> set { it.copy(artShape = v) } }
            ChoiceRow("Background", NpBackground.entries, n.background, ::pretty) { v -> set { it.copy(background = v) } }
        }
    }
    if (all) item {
        Group("Controls") {
            ChoiceRow("Arrangement", ControlLayout.entries, n.controls, ::pretty) { v -> set { it.copy(controls = v) } }
            ChoiceRow("Play button", PlayButton.entries, n.playButton, ::pretty) { v -> set { it.copy(playButton = v) } }
            ChoiceRow("Seek bar", SeekStyle.entries, n.seek, ::pretty) { v -> set { it.copy(seek = v) } }
            SwitchRow("Shuffle & repeat buttons", n.showShuffleRepeat) { v -> set { it.copy(showShuffleRepeat = v) } }
        }
    }
    item {
        Group("Lyrics") {
            SliderRow("Size", n.lyrics.size.toFloat(), 18f..44f, format = { "${it.toInt()} sp" }) { v -> lyr { it.copy(size = v.toInt()) } }
            ChoiceRow("Alignment", LyricsAlign.entries, n.lyrics.align, ::pretty) { v -> lyr { it.copy(align = v) } }
            ChoiceRow("Active line colour", LyricsColor.entries, n.lyrics.activeColor, ::pretty) { v -> lyr { it.copy(activeColor = v) } }
            if (all) SliderRow("Other lines", n.lyrics.inactiveOpacity, 0.1f..0.9f, format = { "${(it * 100).toInt()}%" }) { v -> lyr { it.copy(inactiveOpacity = v) } }
            if (all) {
                SwitchRow("Glow", n.lyrics.glow) { v -> lyr { it.copy(glow = v) } }
                SwitchRow("Blur neighbouring lines", n.lyrics.blurNeighbours) { v -> lyr { it.copy(blurNeighbours = v) } }
                SwitchRow("Word-by-word fill", n.lyrics.wordFill) { v -> lyr { it.copy(wordFill = v) } }
            }
        }
    }
}

private fun LazyListScope.navigation(cfg: ThemeConfig, update: Update, reorder: sh.calvin.reorderable.ReorderableLazyListState, all: Boolean) {
    val n = cfg.navigation
    fun set(f: (com.regx.customization.NavigationConfig) -> com.regx.customization.NavigationConfig) = update { it.copy(navigation = f(it.navigation)) }
    item { MonoLabel("Drag to reorder, tap the eye to hide (Home always stays)", Modifier.padding(start = 32.dp, top = 12.dp, bottom = 4.dp)) }
    items(n.order, key = { "nav:${it.name}" }) { t ->
        ReorderableItem(reorder, key = "nav:${t.name}") { dragging ->
            val c = ReGx.colors
            val hidden = t in n.hidden
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 3.dp).fillMaxWidth().clip(ReGxShapes.md).background(if (dragging) c.surfaceStrong else c.surface).padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.DragHandle, "Reorder", tint = c.textDim, modifier = Modifier.draggableHandle().padding(6.dp))
                Text(t.label, style = ReGxType.label14, color = if (hidden) c.textDim else c.text, modifier = Modifier.weight(1f).padding(start = 6.dp))
                if (t != NavTab.HOME) IconButton(onClick = { set { it.copy(hidden = if (hidden) it.hidden - t else it.hidden + t) } }) {
                    Icon(if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, if (hidden) "Show" else "Hide", tint = if (hidden) c.textDim else c.accent)
                }
            }
        }
    }
    item {
        Group("Look", Modifier.padding(top = 8.dp)) {
            if (all) ChoiceRow("Icons", IconStyle.entries, n.icons, ::pretty) { v -> set { it.copy(icons = v) } }
            ChoiceRow("Labels", NavLabels.entries, n.labels, ::pretty) { v -> set { it.copy(labels = v) } }
            ChoiceRow("Active indicator", NavIndicator.entries, n.indicator, ::pretty) { v -> set { it.copy(indicator = v) } }
            ChoiceRow("Background", NavBackground.entries, n.background, ::pretty) { v -> set { it.copy(background = v) } }
            if (all) SliderRow("Height", n.height.toFloat(), 52f..84f, format = { "${it.toInt()} dp" }) { v -> set { it.copy(height = v.toInt()) } }
        }
    }
}

private fun LazyListScope.animations(cfg: ThemeConfig, update: Update, all: Boolean) {
    val a = cfg.animations
    fun set(f: (com.regx.customization.AnimationConfig) -> com.regx.customization.AnimationConfig) = update { it.copy(animations = f(it.animations)) }
    item {
        Group("Global") {
            SliderRow("Intensity", a.intensity, 0f..1.5f, format = { when { it <= 0.01f -> "Off"; it < 0.75f -> "Subtle"; it < 1.25f -> "Normal"; else -> "Expressive" } }) { v -> set { it.copy(intensity = v) } }
            if (all) SliderRow("Duration", a.durationScale, 0.5f..2f, format = { "${"%.1f".format(it)}×" }) { v -> set { it.copy(durationScale = v) } }
        }
    }
    if (all) item {
        Group("Individual animations") {
            SwitchRow("Press feedback", a.pressFeedback, "Cards and buttons shrink slightly when touched.") { v -> set { it.copy(pressFeedback = v) } }
            SwitchRow("Screen transitions", a.screenTransitions) { v -> set { it.copy(screenTransitions = v) } }
            SwitchRow("Artwork transitions", a.artworkTransitions, "The cover flies from the mini player into the player.") { v -> set { it.copy(artworkTransitions = v) } }
            SwitchRow("Play button morph", a.playButtonMorph) { v -> set { it.copy(playButtonMorph = v) } }
            SwitchRow("Lyrics motion", a.lyricsMotion) { v -> set { it.copy(lyricsMotion = v) } }
            SwitchRow("Equaliser bars", a.equalizer) { v -> set { it.copy(equalizer = v) } }
            SwitchRow("Moving backgrounds", a.backgroundMotion, "Animated player background and spinning circle covers.") { v -> set { it.copy(backgroundMotion = v) } }
        }
    }
}

@Composable
private fun TypePreview() {
    val c = ReGx.colors
    Column(Modifier.padding(16.dp).fillMaxWidth().clip(ReGxShapes.xl).background(c.surface).padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Good evening", style = ReGxType.title, color = c.text)
        Text("Recently played", style = ReGxType.heading, color = c.text)
        Text("Signal Fires — The Low Lanterns", style = ReGxType.label14, color = c.text)
        Text("Every window is a signal fire, every street a way back home.", style = ReGxType.body14, color = c.textMuted)
        MonoLabel("Playlist · 24 songs · 1:32:10")
    }
}

private fun LazyListScope.typography(cfg: ThemeConfig, update: Update, all: Boolean) {
    val t = cfg.typography
    fun set(f: (com.regx.customization.TypographyConfig) -> com.regx.customization.TypographyConfig) = update { it.copy(typography = f(it.typography)) }
    item {
        Group("Font") {
            ChoiceRow("Typeface", FontChoice.entries, t.font, { it.label }) { v -> set { it.copy(font = v) } }
            if (all) SwitchRow("Mono metadata", t.monoMetadata, "Durations, counts and labels in Geist Mono.") { v -> set { it.copy(monoMetadata = v) } }
        }
    }
    item {
        Group("Size & weight") {
            SliderRow("Text size", t.scale, 0.85f..1.3f, format = { "${(it * 100).toInt()}%" }) { v -> set { it.copy(scale = v) } }
            ChoiceRow("Heading weight", listOf(500, 600, 700), t.headingWeight, { when (it) { 500 -> "Medium"; 600 -> "Semibold"; else -> "Bold" } }) { v -> set { it.copy(headingWeight = v) } }
            if (all) ChoiceRow("Body weight", listOf(400, 500), t.bodyWeight, { if (it == 400) "Regular" else "Medium" }) { v -> set { it.copy(bodyWeight = v) } }
            if (all) SliderRow("Letter spacing", t.letterSpacing, -0.05f..0.08f, format = { "%+.2f em".format(it) }) { v -> set { it.copy(letterSpacing = v) } }
        }
    }
}

// ---- Themes manager ---------------------------------------------------------------------------------

@Composable
private fun ThemesPage(onBack: () -> Unit) {
    val env = LocalScreenEnv.current
    val c = ReGx.colors
    val context = LocalContext.current
    val repo = env.container.customization
    val cfg = ReGx.config
    val saved by repo.saved.collectAsState()
    var saveDialog by remember { mutableStateOf(false) }
    var pasteDialog by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SavedTheme?>(null) }
    var exporting by remember { mutableStateOf<Pair<String, ThemeConfig>?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val e = exporting; exporting = null
        if (uri != null && e != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.use { it.write(repo.export(e.first, e.second).toByteArray()) }
        }.onSuccess { env.toast("Theme exported") }.onFailure { env.toast("Couldn't save the file") }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() } }.getOrNull()
            repo.import(text ?: "", applyNow = true).onSuccess { env.toast("Imported “${it.name}”") }.onFailure { env.toast(it.message ?: "Couldn't import") }
        }
    }
    fun export(name: String, config: ThemeConfig) { exporting = name to config; exportLauncher.launch("${name.replace(Regex("[^A-Za-z0-9 _-]"), "")}.regx-theme.json") }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = env.contentPadding) {
        item { StudioTopBar("Themes", onBack) }
        item {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TintButton("Save current", Icons.Rounded.Save) { saveDialog = true }
                TintButton("Import", Icons.Rounded.FileDownload) { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }
                Box {
                    var more by remember { mutableStateOf(false) }
                    IconButton(onClick = { more = true }) { Icon(Icons.Rounded.MoreVert, "More theme actions", tint = c.textMuted) }
                    DropdownMenu(more, { more = false }, shape = ReGxShapes.md, containerColor = c.surfaceStrong) {
                        DropdownMenuItem({ Text("Paste theme code", color = c.text) }, { more = false; pasteDialog = true }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Export current", color = c.text) }, { more = false; export("My theme", cfg) }, leadingIcon = { Icon(Icons.Rounded.FileUpload, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Copy current as code", color = c.text) }, { more = false; copy(context, repo.export("My theme", cfg)); env.toast("Theme copied") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = c.textMuted) })
                    }
                }
            }
        }
        item { Text("Saved", style = ReGxType.heading, color = c.text, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp)) }
        if (saved.isEmpty()) item { Text("Nothing saved yet. Save the current look, or import a theme file.", style = ReGxType.body14, color = c.textMuted, modifier = Modifier.padding(horizontal = 16.dp)) }
        items(saved, key = { it.id }) { t ->
            var menu by remember { mutableStateOf(false) }
            ThemeRow(t.name, t.config, cfg == t.config, onApply = { repo.apply(t.config) }) {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More", tint = c.textMuted) }
                    DropdownMenu(menu, { menu = false }, shape = ReGxShapes.md, containerColor = c.surfaceStrong) {
                        DropdownMenuItem({ Text("Overwrite with current", color = c.text) }, { menu = false; repo.overwrite(t.id); env.toast("Updated “${t.name}”") }, leadingIcon = { Icon(Icons.Rounded.Save, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Rename", color = c.text) }, { menu = false; renaming = t }, leadingIcon = { Icon(Icons.Rounded.Edit, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Duplicate", color = c.text) }, { menu = false; repo.duplicate(t.id) }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Export file", color = c.text) }, { menu = false; export(t.name, t.config) }, leadingIcon = { Icon(Icons.Rounded.FileUpload, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Copy as code", color = c.text) }, { menu = false; copy(context, repo.export(t.name, t.config)); env.toast("Theme copied") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = c.textMuted) })
                        DropdownMenuItem({ Text("Delete", color = c.text) }, { menu = false; repo.delete(t.id) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = c.textMuted) })
                    }
                }
            }
        }
        item { Text("Presets", style = ReGxType.heading, color = c.text, modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp)) }
        items(Presets.all, key = { "p" + it.id }) { p: Preset ->
            ThemeRow(p.name, p.config, cfg == cfg.withLookOf(p.config), subtitle = p.description, onApply = { repo.apply(cfg.withLookOf(p.config)) }) {}
        }
    }

    if (saveDialog) NameDialog("Save as theme", "My theme", "Save", onDismiss = { saveDialog = false }) { name -> saveDialog = false; repo.saveAs(name); env.toast("Saved “$name”") }
    renaming?.let { t -> NameDialog("Rename theme", t.name, "Rename", onDismiss = { renaming = null }) { name -> renaming = null; repo.rename(t.id, name) } }
    if (pasteDialog) PasteDialog(onDismiss = { pasteDialog = false }) { text ->
        repo.import(text, applyNow = true).onSuccess { pasteDialog = false; env.toast("Imported “${it.name}”") }.onFailure { env.toast(it.message ?: "Couldn't import") }
    }
}

@Composable
private fun ThemeRow(name: String, config: ThemeConfig, active: Boolean, subtitle: String? = null, onApply: () -> Unit, trailing: @Composable () -> Unit) {
    val c = ReGx.colors
    val colors = remember(config.appearance) { buildColors(config.appearance, null) }
    Row(
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth().clip(ReGxShapes.md).background(if (active) c.accentSubtle else c.surface).tappable(onApply).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(ReGxShapes.md).background(colors.bg).border(1.dp, c.border, ReGxShapes.md)) {
            Box(Modifier.align(Alignment.Center).size(18.dp).clip(CircleShape).background(colors.accent))
        }
        Column(Modifier.weight(1f)) {
            Text(name, style = ReGxType.label14, color = if (active) c.accent else c.text)
            Text(subtitle ?: (if (active) "In use" else "${pretty(config.appearance.base)} · ${config.typography.font.label}"), style = ReGxType.body14, color = c.textMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

private fun copy(context: Context, text: String) {
    context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("ReGx theme", text))
}

@Composable
private fun NameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    val c = ReGx.colors
    var name by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface, shape = ReGxShapes.lg,
        title = { Text(title, style = ReGxType.heading, color = c.text) },
        text = {
            OutlinedTextField(name, { name = it }, singleLine = true, shape = ReGxShapes.md, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.border, cursorColor = c.accent, focusedTextColor = c.text, unfocusedTextColor = c.text))
        },
        confirmButton = { TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirm, color = c.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) } },
    )
}

@Composable
private fun PasteDialog(onDismiss: () -> Unit, onImport: (String) -> Unit) {
    val c = ReGx.colors
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface, shape = ReGxShapes.lg,
        title = { Text("Paste a theme", style = ReGxType.heading, color = c.text) },
        text = {
            OutlinedTextField(text, { text = it }, minLines = 5, maxLines = 10, shape = ReGxShapes.md, modifier = Modifier.fillMaxWidth(), placeholder = { Text("{ \"format\": \"regx-theme\", … }", color = c.textDim) },
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.border, cursorColor = c.accent, focusedTextColor = c.text, unfocusedTextColor = c.text))
        },
        confirmButton = { TextButton(onClick = { onImport(text) }, enabled = text.isNotBlank()) { Text("Import", color = c.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) } },
    )
}

@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    val c = ReGx.colors
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface, shape = ReGxShapes.lg,
        title = { Text(title, style = ReGxType.heading, color = c.text) },
        text = { Text(body, style = ReGxType.body14, color = c.textMuted) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm, color = c.accent) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textMuted) } },
    )
}

