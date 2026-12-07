package com.regx.account

import com.regx.data.LibraryRepository
import com.regx.model.Album
import com.regx.model.Source
import com.regx.model.Track
import com.regx.source.youtube.InnerTube
import com.regx.source.youtube.InnerTubeParser
import com.regx.source.youtube.YouTubeParsing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.io.File

/**
 * Your YouTube Music account in ReGx: sign-in state, profile, library playlists and albums,
 * personal home shelves, and two-way sync of liked songs.
 *
 * - Likes: YouTube's Liked Music is merged into ReGx's liked songs; liking or unliking in ReGx is
 *   sent to YouTube. A song unliked on YouTube since the last sync is unliked here too.
 * - Everything shown is cached on disk, so Library and Home open instantly and work offline.
 */
class YouTubeAccount(
    http: OkHttpClient,
    private val dir: File,
    private val library: LibraryRepository,
    private val scope: CoroutineScope,
) {
    enum class Status { SIGNED_OUT, SIGNED_IN, EXPIRED }

    data class State(
        val status: Status = Status.SIGNED_OUT,
        val profile: InnerTube.Profile? = null,
        val playlists: List<Album> = emptyList(),
        val albums: List<Album> = emptyList(),
        val home: List<InnerTubeParser.Shelf> = emptyList(),
        val syncing: Boolean = false,
        val lastSync: Long = 0,
        val error: String? = null,
    ) {
        val signedIn get() = status == Status.SIGNED_IN
    }

    private val vault = CookieVault(File(dir, "yt_account.bin"))
    @Volatile private var cookies: String? = vault.load()

    /** Signed when an account is connected; also used signed out for album pages. */
    val innerTube = InnerTube(http, { cookies })

    private val cacheFile = File(dir, "yt_account_cache.json")
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val _state = MutableStateFlow(initialState())
    val state: StateFlow<State> = _state.asStateFlow()
    private val syncLock = Mutex()

    val signedIn: Boolean get() = _state.value.signedIn

    /** Called by the sign-in screen with the music.youtube.com cookies. */
    fun signIn(cookieHeader: String) {
        vault.save(cookieHeader)
        cookies = cookieHeader
        _state.value = State(status = Status.SIGNED_IN)
        sync(force = true)
    }

    fun signOut() {
        vault.clear()
        cookies = null
        cacheFile.delete()
        File(dir, LIKES_FILE).delete()
        _state.value = State()
    }

    /** Refreshes profile, library, home and likes (at most every 15 min unless [force]). */
    fun sync(force: Boolean = false) {
        val s = _state.value
        if (!s.signedIn || s.syncing) return
        if (!force && System.currentTimeMillis() - s.lastSync < 15 * 60_000L) return
        scope.launch(Dispatchers.IO) {
            syncLock.withLock {
                _state.value = _state.value.copy(syncing = true, error = null)
                try {
                    val profile = runCatching { innerTube.profile() }.getOrNull()
                    val playlists = innerTube.libraryPlaylists()
                    val albums = runCatching { innerTube.libraryAlbums() }.getOrDefault(_state.value.albums)
                    val home = runCatching { innerTube.home() }.getOrDefault(_state.value.home)
                    _state.value = _state.value.copy(profile = profile ?: _state.value.profile, playlists = playlists, albums = albums, home = home)
                    syncLikes()
                    _state.value = _state.value.copy(syncing = false, lastSync = System.currentTimeMillis())
                    saveCache()
                } catch (e: InnerTube.SignedOutException) {
                    _state.value = _state.value.copy(status = Status.EXPIRED, syncing = false, error = e.message)
                } catch (e: Exception) {
                    _state.value = _state.value.copy(syncing = false, error = if (e is java.io.IOException) "Couldn't reach YouTube Music." else e.message)
                }
            }
        }
    }

    /** Sends a like/unlike to YouTube (ReGx's own liked list is updated by the caller). */
    suspend fun pushLike(track: Track, liked: Boolean): Boolean {
        if (!signedIn || track.source != com.regx.model.Source.YOUTUBE) return true
        val id = YouTubeParsing.videoId(track.streamUri) ?: return false
        return runCatching {
            innerTube.like(id, liked)
            val known = loadLikeIds().toMutableSet()
            if (liked) known += track.id else known -= track.id
            saveLikeIds(known)
        }.isSuccess
    }

    /** YouTube playlists you can add songs to (your own; saved playlists are refused by YouTube). */
    val editablePlaylists: List<Album>
        get() = _state.value.playlists.filter { YouTubeParsing.playlistId(it.id)?.startsWith("PL") == true }

    suspend fun addToPlaylist(playlist: Album, tracks: List<Track>): Boolean {
        val listId = YouTubeParsing.playlistId(playlist.id) ?: return false
        val ids = tracks.mapNotNull { YouTubeParsing.videoId(it.streamUri) }
        if (ids.isEmpty()) return false
        return runCatching { innerTube.addToPlaylist(listId, ids) }.isSuccess
    }

    // ---- Likes ----

    private suspend fun syncLikes() {
        val remote = innerTube.likedSongs()
        val remoteIds = remote.map { it.id }.toSet()
        val lastKnown = loadLikeIds()
        // Gone from YouTube since the last sync → unliked elsewhere.
        val removed = lastKnown - remoteIds
        library.mergeRemoteLikes(remote, removed)
        saveLikeIds(remoteIds)
    }

    private fun loadLikeIds(): Set<String> = runCatching { File(dir, LIKES_FILE).readLines().filter { it.isNotBlank() }.toSet() }.getOrDefault(emptySet())
    private fun saveLikeIds(ids: Set<String>) { runCatching { File(dir, LIKES_FILE).writeText(ids.joinToString("\n")) } }

    // ---- Cache ----

    @Serializable private data class CAlbum(val id: String, val title: String, val artist: String, val art: String? = null)
    @Serializable private data class CItem(
        val kind: InnerTubeParser.Kind, val title: String, val subtitle: String? = null, val videoId: String? = null, val browseId: String? = null,
        val playlistId: String? = null, val artist: String? = null, val album: String? = null, val albumBrowseId: String? = null, val durationMs: Long = 0, val thumbnail: String? = null,
    )
    @Serializable private data class CShelf(val title: String, val items: List<CItem>)
    @Serializable private data class Cache(
        val name: String? = null, val handle: String? = null, val photo: String? = null,
        val playlists: List<CAlbum> = emptyList(), val albums: List<CAlbum> = emptyList(), val home: List<CShelf> = emptyList(), val lastSync: Long = 0,
    )

    private fun Album.c() = CAlbum(id, title, artist, artworkUri)
    private fun CAlbum.a() = Album(id, Source.YOUTUBE, title, artist, artworkUri = art)
    private fun InnerTubeParser.Item.c() = CItem(kind, title, subtitle, videoId, browseId, playlistId, artist, album, albumBrowseId, durationMs, thumbnail)
    private fun CItem.i() = InnerTubeParser.Item(kind, title, subtitle, videoId, browseId, playlistId, artist, album, albumBrowseId, durationMs, thumbnail)

    private fun saveCache() = runCatching {
        val s = _state.value
        val c = Cache(s.profile?.name, s.profile?.handle, s.profile?.photo, s.playlists.map { it.c() }, s.albums.map { it.c() }, s.home.map { CShelf(it.title, it.items.map { i -> i.c() }) }, s.lastSync)
        cacheFile.writeText(json.encodeToString(Cache.serializer(), c))
    }

    private fun initialState(): State {
        if (cookies == null || InnerTube.sapisid(cookies) == null) return State()
        val c = runCatching { json.decodeFromString(Cache.serializer(), cacheFile.readText()) }.getOrNull() ?: return State(status = Status.SIGNED_IN)
        return State(
            status = Status.SIGNED_IN,
            profile = c.name?.let { InnerTube.Profile(it, c.handle, c.photo) },
            playlists = c.playlists.map { it.a() }, albums = c.albums.map { it.a() },
            home = c.home.map { InnerTubeParser.Shelf(it.title, it.items.map { i -> i.i() }) },
            lastSync = c.lastSync,
        )
    }

    private companion object { const val LIKES_FILE = "yt_liked_ids.txt" }
}
