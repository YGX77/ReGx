package com.regx.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.regx.model.Album
import com.regx.model.Source
import com.regx.source.archive.ArchiveShelf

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
    data class ShelfPage(val shelf: ArchiveShelf) : Screen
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

    val current: Screen get() = stacks[tab]?.lastOrNull() ?: tab.root()
    val canGoBack: Boolean get() = playerOpen || queueOpen || (stacks[tab]?.size ?: 0) > 0 || tab != Tab.HOME

    fun select(t: Tab) {
        if (t == tab) stacks[t] = emptyList() else tab = t
    }

    fun push(s: Screen) { stacks[tab] = (stacks[tab] ?: emptyList()) + s }

    fun openAlbum(a: Album) = push(Screen.AlbumPage(a.source, a.id, a.title))

    fun back(): Boolean {
        when {
            queueOpen -> queueOpen = false
            playerOpen -> playerOpen = false
            (stacks[tab]?.size ?: 0) > 0 -> stacks[tab] = stacks[tab]!!.dropLast(1)
            tab != Tab.HOME -> tab = Tab.HOME
            else -> return false
        }
        return true
    }
}

/** In-memory results that survive navigation (not process death). */
class UiCache {
    val shelves = mutableStateMapOf<ArchiveShelf, List<Album>>()
    var selectedShelf by mutableStateOf(ArchiveShelf.LIVE)
    var searchQuery by mutableStateOf("")
    var searchTab by mutableStateOf(0)
    var libraryTab by mutableStateOf(0)
    val recentSearches = mutableStateListOf<String>()
    /** Phone music, loaded once permission is granted (null = not loaded yet). */
    var localTracks by mutableStateOf<List<com.regx.model.Track>?>(null)
    /** Home "From YouTube Music" shelf (null = not loaded). */
    var ytShelf by mutableStateOf<List<com.regx.model.Track>?>(null)
}
