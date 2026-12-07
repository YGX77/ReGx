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
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * YouTube Music through NewPipe Extractor: search (songs, albums, playlists), album/playlist and
 * mix tracks, trending music, and turning a video id into a playable audio URL.
 *
 * Tracks carry "ytm://<videoId>" as their stream URI; the real (expiring, IP-bound) URL is
 * resolved only when playback starts or is prefetched (see [resolve]). No Android imports, so it
 * can be exercised from JVM tests.
 */
class YouTubeMusic(client: OkHttpClient, locale: Locale = Locale.getDefault()) {
    private val service = ServiceList.YouTube

    /** Which stream [resolve] picks for playback (downloads always take the best). */
    @Volatile var preferSmallest: Boolean = false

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

    // ---- Search & browse -------------------------------------------------------------------

    suspend fun searchSongs(query: String): List<Track> = io {
        search(query, YoutubeSearchQueryHandlerFactory.MUSIC_SONGS).mapNotNull { (it as? StreamInfoItem)?.toTrack() }
    }

    suspend fun searchAlbumsOnly(query: String): List<Album> = io {
        search(query, YoutubeSearchQueryHandlerFactory.MUSIC_ALBUMS).mapNotNull { (it as? PlaylistInfoItem)?.toAlbum() }
    }

    suspend fun searchPlaylists(query: String): List<Album> = io {
        search(query, YoutubeSearchQueryHandlerFactory.MUSIC_PLAYLISTS).mapNotNull { (it as? PlaylistInfoItem)?.toAlbum() }
    }

    /** Albums first, then up to 10 playlists. */
    suspend fun searchAlbums(query: String): List<Album> {
        val albums = searchAlbumsOnly(query)
        val playlists = runCatching { searchPlaylists(query) }.getOrDefault(emptyList())
        return albums + playlists.take(10)
    }

    /** Trending music (the "Music" chart kiosk), if YouTube offers it in this country. */
    suspend fun trending(): List<Track> = io {
        val kiosks = service.kioskList
        val id = kiosks.availableKiosks.firstOrNull { it.contains("music", ignoreCase = true) } ?: return@io emptyList()
        KioskInfo.getInfo(kiosks.getExtractorById(id, null)).relatedItems.mapNotNull { it?.toTrack() }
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

    /**
     * The YouTube Music radio ("mix", list RDAMVM<id>) for a song: similar songs, starting with
     * the seed. Used for Start radio, autoplay and the Home mixes.
     */
    suspend fun mix(videoId: String, max: Int = 50): List<Track> = io {
        val url = YouTubeParsing.mixUrl(videoId)
        val info = PlaylistInfo.getInfo(service, url)
        val items = info.relatedItems.toMutableList()
        var page = info.nextPage
        var guard = 0
        while (page != null && guard++ < 3 && items.size < max) {
            val more = PlaylistInfo.getMoreItems(service, url, page)
            items += more.items
            page = more.nextPage
        }
        items.mapNotNull { it.toTrack() }.distinctBy { it.id }.take(max)
    }

    // ---- Stream resolving --------------------------------------------------------------------

    /** How a URL was obtained, for diagnostics. */
    enum class How { MEMORY, FAST, FULL }

    data class Resolution(val url: String, val how: How, val mime: String, val bitrate: Int, val millis: Long)

    private data class Cached(val url: String, val mime: String, val bitrate: Int, val expiresAtMs: Long)
    private val resolved = ConcurrentHashMap<String, Cached>()

    /** In-flight resolves, so a tap, the prefetcher and the player never resolve the same song twice at once. */
    private val inFlight = ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<Resolution>>()

    /** Playable audio URL for [videoId] (blocking). See [resolve]. */
    fun resolveAudioUrl(videoId: String, forceRefresh: Boolean = false, smallest: Boolean = preferSmallest): String =
        resolve(videoId, forceRefresh, smallest).url

    /**
     * Media-cache key for [videoId] at a quality. Best and data-saver streams are different files,
     * so they must never share cached bytes. Downloads always use [smallest] = false.
     */
    fun cacheKey(videoId: String, smallest: Boolean = preferSmallest) = YouTubeParsing.cacheKey(videoId, smallest)

    /**
     * Resolves [videoId] to a playable audio URL (blocking). Order: in-memory cache (until shortly
     * before YouTube's expiry) → audio-only extraction (skips metadata calls, see
     * [NewPipeDownloader]) → full extraction as a fallback. Concurrent calls for the same song share
     * one request.
     */
    fun resolve(videoId: String, forceRefresh: Boolean = false, smallest: Boolean = preferSmallest): Resolution {
        val t0 = System.nanoTime()
        val key = "$videoId/$smallest"
        if (!forceRefresh) resolved[key]?.takeIf { it.expiresAtMs > System.currentTimeMillis() }?.let {
            return Resolution(it.url, How.MEMORY, it.mime, it.bitrate, (System.nanoTime() - t0) / 1_000_000)
        }
        val mine = java.util.concurrent.CompletableFuture<Resolution>()
        val running = if (forceRefresh) null else inFlight.putIfAbsent(key, mine)
        if (running != null) {
            val r = try { running.get() } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e }
            return r.copy(millis = (System.nanoTime() - t0) / 1_000_000)
        }
        try {
            val r = fetch(videoId, smallest, t0)
            resolved[key] = Cached(r.url, r.mime, r.bitrate, (YouTubeParsing.expiryMs(r.url) ?: (System.currentTimeMillis() + 3 * 3600_000L)) - 10 * 60_000L)
            mine.complete(r)
            return r
        } catch (e: Throwable) {
            mine.completeExceptionally(e)
            throw e
        } finally {
            inFlight.remove(key, mine)
        }
    }

    private fun fetch(videoId: String, smallest: Boolean, t0: Long): Resolution {
        var how = How.FAST
        val best = runCatching { pick(audioStreamsFast(videoId), smallest) }.getOrNull() ?: run {
            how = How.FULL
            pick(StreamInfo.getInfo(service, YouTubeParsing.watchUrl(videoId)).audioStreams, smallest)
        } ?: throw IOException("No playable audio for this YouTube video")
        return Resolution(best.url, how, best.mime, best.bitrate, (System.nanoTime() - t0) / 1_000_000)
    }

    /** Starts resolving [videoId] in the background (the tap, before the player asks). */
    fun resolveAhead(videoId: String) {
        if (isResolved(videoId)) return
        Thread({ runCatching { resolve(videoId) } }, "regx-resolve").apply { isDaemon = true }.start()
    }

    fun isResolved(videoId: String, smallest: Boolean = preferSmallest): Boolean =
        resolved["$videoId/$smallest"]?.let { it.expiresAtMs > System.currentTimeMillis() } == true

    fun invalidate(videoId: String) { resolved.remove("$videoId/true"); resolved.remove("$videoId/false") }

    private fun audioStreamsFast(videoId: String): List<AudioStream> {
        NewPipeDownloader.audioOnly.set(true)
        try {
            val extractor = service.getStreamExtractor(YouTubeParsing.watchUrl(videoId))
            extractor.fetchPage()
            return extractor.audioStreams
        } finally {
            NewPipeDownloader.audioOnly.remove()
        }
    }

    private fun pick(streams: List<AudioStream>, smallest: Boolean): YouTubeParsing.AudioOption? {
        val options = streams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }
            .map { YouTubeParsing.AudioOption(it.content, it.format?.mimeType ?: "", YouTubeParsing.bitrateOf(it.averageBitrate, it.bitrate, it.itag), it.audioTrackType?.name) }
        return YouTubeParsing.pickAudio(options, smallest = smallest)
    }

    // ---- Mapping -----------------------------------------------------------------------------

    private fun search(query: String, filter: String): List<InfoItem> {
        val handler = service.searchQHFactory.fromQuery(query, listOf(filter), "")
        return SearchInfo.getInfo(service, handler).relatedItems
    }

    private fun InfoItem.toTrack(albumId: String? = null, albumTitle: String? = null, fallbackArt: String? = null): Track? {
        val item = this as? StreamInfoItem ?: return null
        val id = YouTubeParsing.videoId(item.url) ?: return null
        return Track(
            id = "yt:$id",
            source = Source.YOUTUBE,
            title = item.name,
            artist = YouTubeParsing.cleanArtist(item.uploaderName ?: ""),
            album = albumTitle,
            albumId = albumId,
            durationMs = item.duration.coerceAtLeast(0) * 1000,
            streamUri = "${YouTubeParsing.SCHEME}://$id",
            artworkUri = YouTubeParsing.bestThumbnail(item.thumbnails.toThumbs()) ?: fallbackArt ?: YouTubeParsing.videoThumbnail(id),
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

    /** Media-cache key: "yt:<id>" for the best stream (also what downloads use), "yt:<id>:low" for data saver. */
    fun cacheKey(videoId: String, smallest: Boolean) = if (smallest) "yt:$videoId:low" else "yt:$videoId"

    /** "yt:<id>" or "yt:<id>:low" → id. */
    fun idFromCacheKey(key: String?): String? = key?.removePrefix("yt:")?.substringBefore(':')?.takeIf { it.isNotEmpty() && key.startsWith("yt:") }

    fun watchUrl(videoId: String) = "https://www.youtube.com/watch?v=$videoId"

    /** YouTube Music radio for a song. */
    fun mixUrl(videoId: String) = "https://www.youtube.com/watch?v=$videoId&list=RDAMVM$videoId"

    fun playlistUrl(listId: String) = "https://www.youtube.com/playlist?list=$listId"

    /** "…playlist?list=ID" → ID (null for mixes and watch URLs). */
    fun playlistId(url: String?): String? =
        url?.takeIf { it.contains("/playlist?") }?.let { Regex("[?&]list=([A-Za-z0-9_-]+)").find(it)?.groupValues?.get(1) }

    fun videoThumbnail(videoId: String) = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

    /** "…watch?v=ID&…", "music.youtube.com/watch?v=ID", "youtu.be/ID", "ytm://ID", "yt:ID" → ID. */
    fun videoId(url: String?): String? {
        if (url == null) return null
        Regex("[?&]v=([A-Za-z0-9_-]{6,})").find(url)?.let { return it.groupValues[1] }
        Regex("youtu\\.be/([A-Za-z0-9_-]{6,})").find(url)?.let { return it.groupValues[1] }
        Regex("^(?:$SCHEME://|yt:)([A-Za-z0-9_-]{6,})$").find(url)?.let { return it.groupValues[1] }
        return null
    }

    /** YouTube's auto-generated "Artist - Topic" channels → "Artist". */
    fun cleanArtist(name: String): String = name.removeSuffix(" - Topic").trim()

    /** Largest thumbnail; YT Music's googleusercontent images are re-requested at 544 px. */
    fun bestThumbnail(thumbs: List<Thumb>): String? {
        val best = thumbs.maxByOrNull { maxOf(it.width, 0) * maxOf(it.height, 0) } ?: return null
        return sized(best.url, 544)
    }

    /**
     * The same artwork at about [px] pixels: googleusercontent "=wN-hN" URLs are rewritten, and
     * i.ytimg.com thumbnails switch between mq (320), hq (480) and maxres (1280).
     */
    fun sized(url: String?, px: Int): String? {
        if (url == null) return null
        if (Regex("=w\\d+-h\\d+").containsMatchIn(url)) return url.replace(Regex("=w\\d+-h\\d+"), "=w$px-h$px")
        val ytimg = Regex("(/vi(?:_webp)?/[A-Za-z0-9_-]+/)(?:default|mqdefault|hqdefault|sddefault|maxresdefault|hq720)(\\.\\w+)")
        ytimg.find(url)?.let { m ->
            val name = when { px <= 320 -> "mqdefault"; px <= 480 -> "hqdefault"; else -> "maxresdefault" }
            return url.replace(m.value, "${m.groupValues[1]}$name${m.groupValues[2]}")
        }
        return url
    }

    /**
     * Original-language audio; the highest bitrate (on a tie prefer MP4/M4A, widest device
     * support), or the lowest with [smallest] (data saver).
     */
    fun pickAudio(options: List<AudioOption>, smallest: Boolean = false): AudioOption? {
        val usable = options.filter { it.url.startsWith("http") }
        val original = usable.filter { it.trackType == null || it.trackType == "ORIGINAL" }.ifEmpty { usable }
        val byQuality = compareBy<AudioOption> { it.bitrate }.thenBy { if (it.mime.contains("mp4")) 1 else 0 }
        return if (smallest) original.minWithOrNull(compareBy<AudioOption> { it.bitrate }.thenBy { if (it.mime.contains("mp4")) 0 else 1 })
        else original.maxWithOrNull(byQuality)
    }

    /** Nominal audio bitrates (bit/s) of YouTube's audio itags, used when the stream reports none. */
    private val itagBitrates = mapOf(
        139 to 48_000, 140 to 128_000, 141 to 256_000, 171 to 128_000, 172 to 192_000,
        249 to 50_000, 250 to 70_000, 251 to 160_000, 599 to 30_000, 600 to 32_000,
        258 to 384_000, 327 to 256_000, 338 to 480_000, 774 to 256_000,
    )

    /**
     * Bitrate in bit/s: the declared bitrate (bit/s), else NewPipe's average (reported in kbit/s),
     * else the itag's nominal bitrate, else 0.
     */
    fun bitrateOf(averageKbps: Int, declaredBps: Int, itag: Int): Int = when {
        declaredBps > 0 -> declaredBps
        averageKbps > 0 -> averageKbps * 1000
        else -> itagBitrates[itag] ?: 0
    }

    /** googlevideo URLs carry "expire=<unix seconds>". */
    fun expiryMs(url: String): Long? = Regex("[?&]expire=(\\d+)").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)
}
