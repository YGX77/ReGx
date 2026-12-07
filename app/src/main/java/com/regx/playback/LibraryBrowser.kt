@file:OptIn(UnstableApi::class)

package com.regx.playback

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi

import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.regx.AppContainer
import com.regx.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.future

/**
 * What Android Auto (and other media browsers) can browse: Recently played, Liked songs,
 * Downloads, phone music and your playlists. Picking a song plays its whole folder from there.
 * Also fixes up items sent by controllers (the URI travels in request metadata).
 */
class LibraryBrowser(private val container: AppContainer, private val scope: CoroutineScope) : MediaLibrarySession.Callback {
    /** The last list shown for each folder, so a picked song can bring its folder as the queue. */
    private val shown = java.util.concurrent.ConcurrentHashMap<String, List<Track>>()

    private fun folder(id: String, title: String, art: Uri? = null) = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder().setTitle(title).setIsBrowsable(true).setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED).setArtworkUri(art).build()
        ).build()

    /**
     * Only ReGx itself, the system (trusted controllers) and the car/assistant apps may browse
     * the library: it holds your history and likes, and the service is exported for Android Auto.
     */
    private fun mayBrowse(c: MediaSession.ControllerInfo): Boolean =
        c.isTrusted || c.packageName == container.app.packageName || c.packageName in BROWSERS

    private fun <T : Any> denied(): ListenableFuture<LibraryResult<T>> =
        Futures.immediateFuture(LibraryResult.ofError<T>(androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED))

    override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> =
        if (!mayBrowse(browser)) denied() else Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT, "ReGx"), params))

    override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> {
        if (!mayBrowse(browser)) return denied()
        val t = shown.values.asSequence().flatten().firstOrNull { it.id == mediaId }
        return Futures.immediateFuture(if (t != null) LibraryResult.ofItem(t.toMediaItem(), null) else LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_BAD_VALUE))
    }

    override fun onGetChildren(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = if (!mayBrowse(browser)) denied() else scope.future {
        val lib = container.library
        val items: List<MediaItem> = when {
            parentId == ROOT -> listOf(
                folder(RECENT, "Recently played"), folder(LIKED, "Liked songs"), folder(DOWNLOADS, "Downloads"),
                folder(PLAYLISTS, "Playlists"), folder(LOCAL, "On this phone"),
            )
            parentId == PLAYLISTS -> lib.playlists.first().map { folder("$PLAYLIST_PREFIX${it.id}", it.name, it.artworkUri?.let(Uri::parse)) }
            else -> {
                val tracks: List<Track> = when {
                    parentId == RECENT -> lib.recent(60).first()
                    parentId == LIKED -> lib.liked.first()
                    parentId == DOWNLOADS -> container.downloads.items.value.values.filter { it.status == Downloads.Status.DONE }.map { it.track }
                    parentId == LOCAL -> runCatching { container.local.tracks() }.getOrDefault(emptyList())
                    parentId.startsWith(PLAYLIST_PREFIX) -> parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull()?.let { lib.playlistTracks(it).first() }.orEmpty()
                    else -> emptyList()
                }
                shown[parentId] = tracks
                tracks.map { it.toMediaItem() }
            }
        }
        val from = (page * pageSize).coerceAtMost(items.size)
        LibraryResult.ofItemList(ImmutableList.copyOf(items.subList(from, (from + pageSize).coerceAtMost(items.size))), params)
    }

    override fun onAddMediaItems(
        mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>,
    ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(mediaItems.map(::playable).toMutableList())

    override fun onSetMediaItems(
        mediaSession: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long,
    ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        // One song picked in a browser (sent by id only, no URI): queue its whole folder, starting
        // at it. Items from ReGx itself always carry their URI, so they are never expanded.
        // "Hey Google, play … on ReGx": a search instead of an item.
        val query = mediaItems.singleOrNull()?.requestMetadata?.searchQuery
        if (query != null && mediaItems[0].localConfiguration == null && mediaItems[0].requestMetadata.mediaUri == null) {
            return scope.future {
                val results = searchTracks(query)
                if (results.isEmpty()) throw java.io.IOException("Nothing found for “$query”")
                MediaSession.MediaItemsWithStartPosition(results.map { it.toMediaItem() }, 0, 0)
            }
        }
        val fromBrowser = mediaItems.size == 1 && mediaItems[0].localConfiguration == null && mediaItems[0].requestMetadata.mediaUri == null
        if (fromBrowser) {
            val id = mediaItems[0].mediaId
            shown.values.firstOrNull { list -> list.any { it.id == id } }?.let { list ->
                val i = list.indexOfFirst { it.id == id }
                return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(list.map { it.toMediaItem() }, i, startPositionMs))
            }
        }
        return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(mediaItems.map(::playable), startIndex, startPositionMs))
    }

    /**
     * Play pressed on the widget, a headset or the system media controls while ReGx wasn't
     * running: continue the saved queue where it stopped.
     */
    override fun onPlaybackResumption(mediaSession: MediaSession, controller: MediaSession.ControllerInfo): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
        val snap = runCatching { QueueStore(container.app.filesDir).load() }.getOrNull()
            ?: return Futures.immediateFailedFuture(UnsupportedOperationException("Nothing to resume"))
        return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(snap.tracks.map { it.toMediaItem() }, snap.index, snap.positionMs))
    }

    override fun onSearch(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, params: LibraryParams?): ListenableFuture<LibraryResult<Void>> {
        if (!mayBrowse(browser)) return Futures.immediateFuture(LibraryResult.ofError(androidx.media3.session.SessionError.ERROR_PERMISSION_DENIED))
        return scope.future {
            val results = searchTracks(query)
            shown[SEARCH_PREFIX + query] = results
            session.notifySearchResultChanged(browser, query, results.size, params)
            LibraryResult.ofVoid()
        }
    }

    override fun onGetSearchResult(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, query: String, page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = if (!mayBrowse(browser)) denied() else scope.future {
        val results = shown[SEARCH_PREFIX + query] ?: searchTracks(query).also { shown[SEARCH_PREFIX + query] = it }
        val from = (page * pageSize).coerceAtMost(results.size)
        LibraryResult.ofItemList(ImmutableList.copyOf(results.subList(from, (from + pageSize).coerceAtMost(results.size)).map { it.toMediaItem() }), params)
    }

    /** Your downloads and phone music first (works offline), then YouTube Music. */
    private suspend fun searchTracks(query: String): List<Track> {
        val q = query.lowercase().trim()
        if (q.isEmpty()) return emptyList()
        val mine = container.downloads.items.value.values.filter { it.status == Downloads.Status.DONE }.map { it.track }
            .filter { it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
        val online = runCatching { container.youtube.searchSongs(query) }.getOrDefault(emptyList())
        return (mine + online).distinctBy { it.id }.take(30)
    }

    private fun playable(item: MediaItem): MediaItem {
        if (item.localConfiguration != null) return item
        val uri = item.requestMetadata.mediaUri
            ?: shown.values.asSequence().flatten().firstOrNull { it.id == item.mediaId }?.streamUri?.let(Uri::parse)
            ?: return item
        return item.buildUpon().setUri(uri).build()
    }

    companion object {
        const val ROOT = "root"
        const val RECENT = "recent"
        const val LIKED = "liked"
        const val DOWNLOADS = "downloads"
        const val PLAYLISTS = "playlists"
        const val LOCAL = "local"
        const val PLAYLIST_PREFIX = "playlist:"
        private const val SEARCH_PREFIX = "search:"

        /** Android Auto, Google Assistant / Gemini and the car services. */
        private val BROWSERS = setOf(
            "com.google.android.projection.gearhead",
            "com.google.android.carassistant",
            "com.google.android.googlequicksearchbox",
            "com.google.android.apps.bard",
            "com.google.android.gms",
        )
    }
}
