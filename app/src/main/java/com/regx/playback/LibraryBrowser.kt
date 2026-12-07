package com.regx.playback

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

    override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> =
        Futures.immediateFuture(LibraryResult.ofItem(folder(ROOT, "ReGx"), params))

    override fun onGetItem(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> {
        val t = shown.values.asSequence().flatten().firstOrNull { it.id == mediaId }
        return Futures.immediateFuture(if (t != null) LibraryResult.ofItem(t.toMediaItem(), null) else LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
    }

    override fun onGetChildren(
        session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?,
    ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = scope.future {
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
        // One song picked in a browser: queue its whole folder, starting at it.
        if (mediaItems.size == 1) {
            val id = mediaItems[0].mediaId
            shown.values.firstOrNull { list -> list.any { it.id == id } }?.let { list ->
                val i = list.indexOfFirst { it.id == id }
                return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(list.map { it.toMediaItem() }, i, startPositionMs))
            }
        }
        return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(mediaItems.map(::playable), startIndex, startPositionMs))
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
    }
}
