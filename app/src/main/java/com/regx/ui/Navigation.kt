package com.regx.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.regx.model.Album
import com.regx.model.Source

enum class Tab { HOME, SEARCH, LIBRARY }

sealed interface Screen {
    data object Home : Screen
    data object Search : Screen
    data object Library : Screen
    data class AlbumPage(val source: Source, val id: String, val title: String? = null) : Screen
    data class PlaylistPage(val playlistId: Long) : Screen
    data object Liked : Screen
    data object History : Screen
    data object Settings : Screen
    data object Diagnostics : Screen
    data object Studio : Screen
    /** The Studio opened straight at one page ("themes", or a StudioSection name). */
    data class StudioAt(val page: String) : Screen
    data object SignIn : Screen
    data class Genre(val genre: com.regx.ui.screens.Genre) : Screen
    /** Import a Spotify playlist or album (optionally with a link shared into ReGx). */
    data class SpotifyImport(val link: String? = null) : Screen
    /** A YouTube Music artist, by name (looked up) or id. */
    data class Artist(val name: String, val browseId: String? = null) : Screen
}

private fun Tab.root(): Screen = when (this) { Tab.HOME -> Screen.Home; Tab.SEARCH -> Screen.Search; Tab.LIBRARY -> Screen.Library }

/** Tiny back stack per tab (no navigation library needed). */
@Stable
class Navigator {
    var tab by mutableStateOf(Tab.HOME)
        private set
    private val stacks = mutableStateMapOf<Tab, List<Screen>>()
    var playerOpen by mutableStateOf(false)
    var queueOpen by mutableStateOf(false)
    /** The setup pages (first run, or opened again from Settings). */
    var setupOpen by mutableStateOf(false)
    /** Page the setup opens on. */
    var setupStartPage by mutableStateOf(0)
        private set

    /**
     * Set while a screen opened from the setup's last page (sign-in, Spotify import, phone music)
     * is showing: Back from it returns to the setup instead of Home.
     */
    private data class SetupReturn(val tab: Tab, val depth: Int, val pushed: Boolean)
    private var setupReturn by mutableStateOf<SetupReturn?>(null)

    val current: Screen get() = stacks[tab]?.lastOrNull() ?: tab.root()
    val canGoBack: Boolean get() = playerOpen || queueOpen || (stacks[tab]?.size ?: 0) > 0 || tab != Tab.HOME || setupReturn != null

    fun select(t: Tab) {
        if (setupReturn?.tab != t) setupReturn = null
        if (t == tab) stacks[t] = emptyList() else tab = t
    }

    /** Opens the setup from its first page (Settings › Run setup). */
    fun openSetup() { setupReturn = null; setupStartPage = 0; setupOpen = true }

    /** Leaves the setup for [screen] on [tab]; Back from there comes back to the setup. */
    fun openFromSetup(tab: Tab, screen: Screen?, returnPage: Int) {
        setupOpen = false
        this.tab = tab
        if (screen != null) push(screen)
        setupStartPage = returnPage
        setupReturn = SetupReturn(tab, stacks[tab]?.size ?: 0, screen != null)
    }

    /** The setup closed normally (Start listening or Skip). */
    fun setupFinished() { setupOpen = false; setupReturn = null; setupStartPage = 0 }

    fun push(s: Screen) { stacks[tab] = (stacks[tab] ?: emptyList()) + s }

    fun openAlbum(a: Album) = push(Screen.AlbumPage(a.source, a.id, a.title))

    fun back(): Boolean {
        val ret = setupReturn
        when {
            queueOpen -> queueOpen = false
            playerOpen -> playerOpen = false
            // Back from the screen the setup opened: return to the setup page it came from.
            ret != null && tab == ret.tab && (stacks[tab]?.size ?: 0) == ret.depth -> {
                if (ret.pushed) stacks[tab] = stacks[tab]!!.dropLast(1)
                setupReturn = null
                setupOpen = true
            }
            (stacks[tab]?.size ?: 0) > 0 -> stacks[tab] = stacks[tab]!!.dropLast(1)
            tab != Tab.HOME -> tab = Tab.HOME
            else -> return false
        }
        return true
    }
}

/** In-memory results that survive navigation (not process death). */
class UiCache {
    var searchQuery by mutableStateOf("")
    var searchTab by mutableStateOf(0)
    /** -1 everything, 0 Playlists, 1 Albums, 2 Downloads, 3 Local (on this phone). */
    var libraryTab by mutableStateOf(-1)
    val recentSearches = mutableStateListOf<String>()
    /** Phone music, loaded once permission is granted (null = not loaded yet). */
    var localTracks by mutableStateOf<List<com.regx.model.Track>?>(null)
    /** Home shows every section (after "Show more"). */
    var homeExpanded by mutableStateOf(false)
    /** Home "From YouTube Music" shelf (null = not loaded). */
    var ytShelf by mutableStateOf<List<com.regx.model.Track>?>(null)
}
