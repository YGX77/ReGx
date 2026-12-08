package com.regx.ui

import kotlinx.coroutines.flow.map

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.regx.AppContainer
import com.regx.customization.MiniLayout
import com.regx.customization.NavBackground
import com.regx.customization.ThemeConfig
import com.regx.model.Track
import com.regx.ui.color.rememberArtworkPalette
import com.regx.ui.components.TrackActions
import com.regx.ui.screens.AddToPlaylistDialog
import com.regx.ui.screens.AlbumScreen
import com.regx.ui.screens.DiagnosticsScreen
import com.regx.ui.screens.GenreScreen
import com.regx.ui.screens.HomeScreen
import com.regx.ui.screens.LibraryScreen
import com.regx.ui.screens.NowPlayingScreen
import com.regx.ui.screens.QueueSheet
import com.regx.ui.screens.SearchScreen
import com.regx.ui.screens.SettingsScreen
import com.regx.ui.screens.TrackListKind
import com.regx.ui.screens.TrackListScreen
import com.regx.ui.studio.StudioScreen
import com.regx.ui.theme.LocalNowPlayingPalette
import com.regx.ui.theme.ReGx
import com.regx.ui.theme.ReGxTheme
import com.regx.ui.theme.glassSurface
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/** Haze captured from the background layer, so cards can blur what's behind them. */
val LocalBackgroundHaze = staticCompositionLocalOf<HazeState?> { null }

/** Theme + palette + app chrome. */
@Composable
fun ReGxRoot(container: AppContainer, nav: Navigator, cache: UiCache) {
    val cfg by container.customization.config.collectAsStateWithLifecycle()
    val player by container.player.state.collectAsStateWithLifecycle()
    val palette = rememberArtworkPalette(player.current?.artworkUri)
    val setupDone by remember { container.settings.settings.map { it.setupDone } }.collectAsState(initial = null)
    ReGxTheme(cfg, palette) {
        when {
            // Settings not read yet: just the background, so the setup never flashes for returning users.
            setupDone == null -> Box(Modifier.fillMaxSize().background(ReGx.colors.bg))
            setupDone == false || nav.setupOpen -> com.regx.ui.setup.SetupFlow(container, nav.setupStartPage) { exit, page ->
                when (exit) {
                    com.regx.ui.setup.SetupExit.HOME -> { nav.setupFinished(); nav.select(Tab.HOME) }
                    com.regx.ui.setup.SetupExit.SIGN_IN -> nav.openFromSetup(Tab.HOME, Screen.SignIn, page)
                    com.regx.ui.setup.SetupExit.LOCAL -> { cache.libraryTab = 3; nav.openFromSetup(Tab.LIBRARY, null, page) }
                    com.regx.ui.setup.SetupExit.SPOTIFY -> nav.openFromSetup(Tab.LIBRARY, Screen.SpotifyImport(), page)
                }
            }
            else -> RootContent(container, nav, cache, cfg)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun RootContent(container: AppContainer, nav: Navigator, cache: UiCache, cfg: ThemeConfig) {
    val c = ReGx.colors
    val motion = ReGx.motion
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val player by container.player.state.collectAsStateWithLifecycle()
    val liked by container.library.likedIds.collectAsState(emptySet())
    val downloads by container.downloads.items.collectAsState()
    val downloadStatus = downloads.mapValues { it.value.status }
    var addToPlaylist by remember { mutableStateOf<List<Track>?>(null) }
    val toast = remember { makeToast(context) }
    val contentHaze = remember { HazeState() }
    val backgroundHaze = remember { HazeState() }
    val saveable = rememberSaveableStateHolder()

    val actions = remember(liked, downloadStatus) {
        TrackActions(
            onPlayNext = { container.player.playNext(it); toast("Playing next") },
            onAddToQueue = { container.player.addToQueue(it); toast("Added to queue") },
            onToggleLike = { t -> container.setLiked(t, t.id !in liked) { toast("Saved in ReGx; couldn't update YouTube Music") } },
            onAddToPlaylist = { addToPlaylist = listOf(it) },
            onStartRadio = { container.player.startRadio(it); toast("Starting radio") },
            onGoToAlbum = { t -> t.albumId?.let { nav.playerOpen = false; nav.push(Screen.AlbumPage(t.source, it, t.album)) } },
            onGoToArtist = { t -> nav.playerOpen = false; nav.push(Screen.Artist(t.artist.substringBefore(",").substringBefore(" & ").trim())) },
            isLiked = { it.id in liked },
            downloadStatus = { downloadStatus[it.id] },
            canDownload = container.downloads::canDownload,
            onDownload = { container.downloads.download(listOf(it)); toast("Downloading") },
            onRemoveDownload = { container.downloads.remove(it); toast("Download removed") },
            onSaveFile = { t ->
                scope.launch {
                    runCatching { container.downloads.saveAsFile(t) }
                        .onSuccess { toast("Saved to Music/ReGx") }
                        .onFailure { toast(it.message ?: "Couldn't save the file") }
                }
            },
        )
    }

    BackHandler(enabled = nav.canGoBack) { nav.back() }

    // If the selected tab gets hidden in the Studio, fall back to Home.
    LaunchedEffect(cfg.navigation.visibleTabs) {
        if (cfg.navigation.visibleTabs.none { it.toTab() == nav.tab }) nav.select(Tab.HOME)
    }

    val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val m = cfg.miniPlayer
    val miniHeight = if (player.current == null) 0.dp
    else (if (m.layout == MiniLayout.PILL) minOf(m.height, 58) else m.height).dp + (if (m.layout == MiniLayout.BAR) 0.dp else 8.dp)
    val bottomPad = navInset + cfg.navigation.height.dp + miniHeight + 16.dp
    val env = ScreenEnv(container, nav, cache, actions, player, liked, downloads, PaddingValues(top = topInset, bottom = bottomPad), toast)

    SharedTransitionLayout(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(c.bg)) {
            // Background layer: the theme gradient (also what glass cards blur).
            ScreenGradient(Modifier.fillMaxSize().hazeSource(backgroundHaze))

            Box(Modifier.fillMaxSize().hazeSource(contentHaze)) {
                CompositionLocalProvider(LocalScreenEnv provides env, LocalBackgroundHaze provides backgroundHaze) {
                    AnimatedContent(
                        targetState = nav.current,
                        transitionSpec = {
                            if (motion.screenTransitions) {
                                (fadeIn(motion.tween(260)) + slideInHorizontally(motion.tween(300)) { it / 12 }) togetherWith
                                    (fadeOut(motion.tween(180)) + slideOutHorizontally(motion.tween(300)) { -it / 16 })
                            } else fadeIn(motion.tween(0)) togetherWith fadeOut(motion.tween(0))
                        },
                        label = "screens",
                    ) { s ->
                        // Keeps each screen's scroll position when you come back to it.
                        saveable.SaveableStateProvider(s.toString()) {
                            when (s) {
                                Screen.Home -> HomeScreen()
                                Screen.Search -> SearchScreen()
                                Screen.Library -> LibraryScreen()
                                is Screen.AlbumPage -> AlbumScreen(s)
                                is Screen.PlaylistPage -> TrackListScreen(TrackListKind.Playlist(s.playlistId))
                                Screen.Liked -> TrackListScreen(TrackListKind.Liked)
                                Screen.History -> TrackListScreen(TrackListKind.History)
                                Screen.Settings -> SettingsScreen()
                                Screen.Diagnostics -> DiagnosticsScreen()
                                Screen.Studio -> StudioScreen()
                                is Screen.StudioAt -> StudioScreen(initialPage = s.page)
                                is Screen.Genre -> GenreScreen(s.genre)
                                is Screen.Artist -> com.regx.ui.screens.ArtistScreen(s)
                                is Screen.SpotifyImport -> com.regx.ui.screens.SpotifyImportScreen(s)
                                Screen.SignIn -> com.regx.ui.screens.SignInScreen()
                            }
                        }
                    }
                }
            }

            // Bottom chrome: mini player + navigation.
            val navBg = cfg.navigation.background
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().then(
                    if (navBg == NavBackground.GRADIENT_FADE) Modifier.background(Brush.verticalGradient(0f to Color.Transparent, 0.35f to c.bg.copy(alpha = 0.82f), 1f to c.bg))
                    else Modifier
                )
            ) {
                AnimatedVisibility(
                    visible = player.current != null && !nav.playerOpen,
                    enter = fadeIn(motion.tween(200)) + slideInVertically(motion.tween(260)) { it / 2 },
                    exit = fadeOut(motion.tween(150)),
                ) {
                    val t = player.current
                    MiniPlayer(
                        state = player, liked = t != null && t.id in liked, cfg = cfg, palette = LocalNowPlayingPalette.current, haze = contentHaze,
                        onOpen = { nav.playerOpen = true },
                        onToggle = { container.player.toggle() },
                        onNext = { container.player.next() },
                        onPrevious = { container.player.previous() },
                        onLike = { t?.let(actions.onToggleLike) },
                        artModifier = if (motion.artworkTransitions) Modifier.sharedElement(rememberSharedContentState("np-art"), this@AnimatedVisibility) else Modifier,
                    )
                }
                Box(
                    Modifier.fillMaxWidth().then(
                        when (navBg) {
                            NavBackground.GLASS -> Modifier.glassSurface(contentHaze, cfg, cfg.glass.navigation, c.bg, androidx.compose.foundation.shape.RoundedCornerShape(0.dp), c.isDark)
                            NavBackground.SOLID -> Modifier.background(c.bg)
                            NavBackground.GRADIENT_FADE -> Modifier
                        }
                    )
                ) {
                    Column {
                        NavBar(cfg.navigation, nav.tab) { nav.select(it) }
                        Box(Modifier.navigationBarsPadding())
                    }
                }
            }

            AnimatedVisibility(
                visible = nav.playerOpen && player.current != null,
                enter = slideInVertically(motion.tween(340)) { it } + fadeIn(motion.tween(200)),
                exit = slideOutVertically(motion.tween(300)) { it } + fadeOut(motion.tween(200)),
            ) {
                NowPlayingScreen(
                    container, player, liked, actions, cfg,
                    onClose = { nav.playerOpen = false },
                    onQueue = { nav.queueOpen = true },
                    onAddToPlaylist = { addToPlaylist = listOf(it) },
                    sharedArt = if (motion.artworkTransitions) Modifier.sharedElement(rememberSharedContentState("np-art"), this@AnimatedVisibility) else Modifier,
                )
            }
            if (nav.queueOpen) QueueSheet(player, container, onDismiss = { nav.queueOpen = false })
            addToPlaylist?.let { tracks -> AddToPlaylistDialog(container, tracks, onDone = { msg -> addToPlaylist = null; if (msg != null) toast(msg) }) }
        }
    }
}

/** The theme's background gradient (Appearance › gradient), at its angle and strength. */
@Composable
fun ScreenGradient(modifier: Modifier = Modifier) {
    val c = ReGx.colors
    val cfg = ReGx.config.appearance
    if (c.gradient.alpha <= 0f) { Box(modifier); return }
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val w = with(density) { maxWidth.toPx() }
        val h = with(density) { maxHeight.toPx() }
        val rad = Math.toRadians(cfg.gradientAngle.toDouble() - 90)
        val len = maxOf(w, h)
        val center = Offset(w / 2, h / 2)
        val dx = (cos(rad) * len / 2).toFloat()
        val dy = (sin(rad) * len / 2).toFloat()
        val second = if (c.gradientSecond.alpha > 0f) c.gradientSecond else Color.Transparent
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    0f to c.gradient, 0.42f to second.copy(alpha = second.alpha * 0.6f), 0.78f to Color.Transparent,
                    start = Offset(center.x - dx, center.y - dy), end = Offset(center.x + dx, center.y + dy),
                )
            )
        )
    }
}
