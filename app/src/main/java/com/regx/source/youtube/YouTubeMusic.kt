package com.regx.source.youtube

import com.regx.model.Album
import com.regx.model.AlbumDetail
import com.regx.model.Source
import com.regx.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.kiosk.KioskInfo
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * YouTube Music through NewPipe Extractor: search (songs, albums, playlists), album/playlist
 * tracks, trending music, and turning a video id into a playable audio URL.
 *
 * Tracks carry "ytm://<videoId>" as their stream URI; the real (expiring, IP-bound) URL is
 * resolved only when playback starts (see [resolveAudioUrl]). No Android imports, so it can be
 * exercised from JVM tests.
 */
class YouTubeMusic(client: OkHttpClient, locale: Locale = Locale.getDefault()) {
    private val service = ServiceList.YouTube

    init {
        // A client without ReGx's User-Agent interceptor (shares the connection pool).
        val npClient = OkHttpClient.Builder().connectionPool(client.connectionPool).build()
        NewPipe.init(
            NewPipeDownloader(npClient),
            Localization.fromLocale(locale),
            ContentCountry(locale.country.ifEmpty { "US" }),
        )
        // Default consent setting = decline YouTube's optional cookies (and skip the EU consent page).
    }

    suspend fun searchSongs(query: String): List<Track> = io {
        search(query, YoutubeSearchQueryHandlerFactory.MUSIC_SONGS).mapNotNull { (it as? StreamInfoItem)?.toTrack() }
    }

    /** Albums first, then playlists. */
    suspend fun searchAlbums(query: String): List<Album> = io {
        val albums = search(query, YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS).mapNotNull { (it as? PlaylistInfoItem)?.toAlbum() }
        val playlists = runCatching { search(query, YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS).mapNotNull { (it as? PlaylistInfoItem)?.toAlbum() } }.getOrDefault(emptyList())
        albums + playlists.take(10)
    }

    /** Trending music (the "Music" chart kiosk), if YouTube offers it in this country. */
    suspend fun trending(): List<Track> = io {
        val kiosks = service.kioskList
        val id = kiosks.availableKiosks.firstOrNull { it.contains("music", ignoreCase = true) } ?: return@io emptyList()
        KioskInfo.getInfo(kiosks.getExtractorById(id, null)).relatedItems.mapNotNull { (it as? StreamInfoItem)?.toTrack() }
    }

    /** An album or playlist by URL, all pages (capped). */
    suspend fun playlist(url: String): AlbumDetail = io {
        val info = PlaylistInfo.getInfo(service, url)
        val items = info.relatedItems.toMutableList()
        var page = info.nextPage
        var guard = 0
        while (page != null && guard++ < 10 && items.size < 500) {
            val more = PlaylistInfo.getMoreItems(service, url, page)
            items += more.items
            page = more.nextPage
        }
        val art = YouTubeParsing.bestThumbnail(info.thumbnails.toThumbs())
        val artist = YouTubeParsing.cleanArtist(info.uploaderName ?: "YouTube Music")
        val tracks = items.mapNotNull { it.toTrack(albumId = url, albumTitle = info.name, fallbackArt = art) }
        AlbumDetail(
            Album(url, Source.YOUTUBE, info.name, artist, null, art, tracks.size),
            tracks,
            info.description?.content?.takeIf { it.isNotBlank() }?.take(600),
        )
    }

    // ---- Stream resolving -------------------------------------------------------------

    private data class Resolved(val url: String, val expiresAtMs: Long)
    private val resolved = ConcurrentHashMap<String, Resolved>()

    /** Playable audio URL for [videoId]; cached until shortly before YouTube's expiry. Blocking. */
    fun resolveAudioUrl(videoId: String, forceRefresh: Boolean = false): String {
        val now = System.currentTimeMillis()
        if (!forceRefresh) resolved[videoId]?.takeIf { it.expiresAtMs > now }?.let { return it.url }
        val info = StreamInfo.getInfo(service, "https://www.youtube.com/watch?v=$videoId")
        val options = info.audioStreams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .map { YouTubeParsing.AudioOption(it.content, it.format?.mimeType ?: "", it.averageBitrate.takeIf { b -> b > 0 } ?: it.bitrate, it.audioTrackType?.name) }
        val best = YouTubeParsing.pickAudio(options) ?: throw IOException("No playable audio for this YouTube video")
        val expiry = YouTubeParsing.expiryMs(best.url) ?: (now + 3 * 3600_000L)
        resolved[videoId] = Resolved(best.url, expiry - 10 * 60_000L)
        return best.url
    }

    fun invalidate(videoId: String) { resolved.remove(videoId) }

    // ---- Mapping --------------------------------------------------------------------------

    private fun search(query: String, filter: String): List<InfoItem> {
        val handler = service.searchQHFactory.fromQuery(query, listOf(filter), "")
        return SearchInfo.getInfo(service, handler).relatedItems
    }

    private fun StreamInfoItem.toTrack(albumId: String? = null, albumTitle: String? = null, fallbackArt: String? = null): Track? {
        val id = YouTubeParsing.videoId(url) ?: return null
        return Track(
            id = "yt:$id",
            source = Source.YOUTUBE,
            title = name,
            artist = YouTubeParsing.cleanArtist(uploaderName ?: ""),
            album = albumTitle,
            albumId = albumId,
            durationMs = duration.coerceAtLeast(0) * 1000,
            streamUri = "${YouTubeParsing.SCHEME}://$id",
            artworkUri = YouTubeParsing.bestThumbnail(thumbnails.toThumbs()) ?: fallbackArt,
        )
    }

    private fun PlaylistInfoItem.toAlbum() = Album(
        id = url,
        source = Source.YOUTUBE,
        title = name,
        artist = YouTubeParsing.cleanArtist(uploaderName ?: "YouTube Music"),
        artworkUri = YouTubeParsing.bestThumbnail(thumbnails.toThumbs()),
    )

    private fun List<Image>.toThumbs() = map { YouTubeParsing.Thumb(it.url, it.width, it.height) }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }
}

/** Pure helpers (unit-tested). */
object YouTubeParsing {
    const val SCHEME = "ytm"

    data class Thumb(val url: String, val width: Int, val height: Int)
    data class AudioOption(val url: String, val mime: String, val bitrate: Int, val trackType: String?)

    /** "…watch?v=ID&…", "music.youtube.com/watch?v=ID", "youtu.be/ID" → ID. */
    fun videoId(url: String?): String? {
        if (url == null) return null
        Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.let { return it.groupValues[1] }
        Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(url)?.let { return it.groupValues[1] }
        return null
    }

    /** YouTube's auto-generated "Artist - Topic" channels → "Artist". */
    fun cleanArtist(name: String): String = name.removeSuffix(" - Topic").trim()

    /** Largest thumbnail; YT Music's googleusercontent images are re-requested at 544 px. */
    fun bestThumbnail(thumbs: List<Thumb>): String? {
        val best = thumbs.maxByOrNull { maxOf(it.width, 0) * maxOf(it.height, 0) } ?: return null
        return best.url.replace(Regex("=w\\d+-h\\d+"), "=w544-h544")
    }

    /** Highest bitrate original-language audio; on a tie prefer MP4/M4A (widest device support). */
    fun pickAudio(options: List<AudioOption>): AudioOption? {
        val usable = options.filter { it.url.startsWith("http") }
        val original = usable.filter { it.trackType == null || it.trackType == "ORIGINAL" }.ifEmpty { usable }
        return original.maxWithOrNull(compareBy<AudioOption> { it.bitrate }.thenBy { if (it.mime.contains("mp4")) 1 else 0 })
    }

    /** googlevideo URLs carry "expire=<unix seconds>". */
    fun expiryMs(url: String): Long? = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)
}
