package com.regx.source.youtube

import com.regx.model.Album
import com.regx.model.AlbumDetail
import com.regx.model.Source
import com.regx.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * YouTube Music's own web API (InnerTube, client WEB_REMIX), used for everything that needs your
 * account: your library, liked songs, personal home, likes and playlist edits. Requests are signed
 * with your music.youtube.com cookies the way the website signs them (SAPISIDHASH).
 *
 * Only music.youtube.com receives the cookies. Playback stays anonymous (see [YouTubeMusic]).
 * No Android imports, so it runs in JVM tests.
 */
class InnerTube(
    client: OkHttpClient,
    /** The music.youtube.com cookie header, or null when signed out. */
    private val cookies: () -> String?,
    private val locale: Locale = Locale.getDefault(),
) {
    // Own client: no ReGx User-Agent, no HTTP cache (responses are personal).
    private val http = client.newBuilder().apply { interceptors().clear(); networkInterceptors().clear() }
        .cache(null).callTimeout(30, TimeUnit.SECONDS).build()

    val signedIn: Boolean get() = sapisid(cookies()) != null

    /** POST youtubei/v1/[endpoint] with the client context; signed when cookies are present. */
    suspend fun call(endpoint: String, body: JsonObject = JsonObject(emptyMap()), auth: Boolean = true, query: String = ""): JsonObject = withContext(Dispatchers.IO) {
        val full = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", "WEB_REMIX")
                    put("clientVersion", CLIENT_VERSION)
                    put("hl", locale.language.ifEmpty { "en" })
                    put("gl", locale.country.ifEmpty { "US" })
                }
            }
            body.forEach { (k, v) -> put(k, v) }
        }
        val req = Request.Builder()
            .url("$ORIGIN/youtubei/v1/$endpoint?prettyPrint=false$query")
            .post(full.toString().toRequestBody("application/json".toMediaType()))
            .header("User-Agent", USER_AGENT)
            .header("Origin", ORIGIN).header("X-Origin", ORIGIN).header("Referer", "$ORIGIN/")
            .header("X-YouTube-Client-Name", "67").header("X-YouTube-Client-Version", CLIENT_VERSION)
            .apply {
                visitorData?.let { header("X-Goog-Visitor-Id", it) }
                val c = cookies()
                val sid = sapisid(c)
                if (auth && c != null && sid != null) {
                    header("Cookie", c)
                    header("Authorization", sapisidHash(sid, System.currentTimeMillis() / 1000))
                    header("X-Goog-AuthUser", "0")
                }
            }
            .build()
        http.newCall(req).execute().use { r ->
            val text = r.body.string()
            if (r.code == 401 || r.code == 403) throw SignedOutException()
            if (!r.isSuccessful) throw IOException("YouTube Music answered ${r.code}")
            val json = Json.parseToJsonElement(text) as? JsonObject ?: throw IOException("Unexpected answer from YouTube Music")
            ((json["responseContext"] as? JsonObject)?.get("visitorData") as? JsonPrimitive)?.content?.let { visitorData = it }
            json
        }
    }

    /** YouTube's visitor id from the last answer; next pages are only served to the same visitor. */
    @Volatile private var visitorData: String? = null

    suspend fun browse(browseId: String, params: String? = null): JsonObject =
        call("browse", buildJsonObject { put("browseId", browseId); if (params != null) put("params", params) })

    /** Next page: old-style tokens go in the URL (as the website sends them), new-style ones in the body. */
    suspend fun continuation(token: String): JsonObject {
        val enc = java.net.URLEncoder.encode(token, "UTF-8")
        val viaUrl = call("browse", query = "&ctoken=$enc&continuation=$enc&type=next")
        if (viaUrl.containsKey("continuationContents") || viaUrl.containsKey("onResponseReceivedActions")) return viaUrl
        return call("browse", buildJsonObject { put("continuation", token) })
    }

    // ---- Artists ------------------------------------------------------------------------------------

    data class ArtistPage(
        val browseId: String,
        val name: String,
        val thumbnail: String?,
        val description: String?,
        /** "Top songs", "Albums", "Singles & EPs", "Videos", "Fans might also like"… */
        val shelves: List<InnerTubeParser.Shelf>,
    )

    /** The YouTube Music artist page id for [name] (best match from a search), or null. */
    suspend fun findArtist(name: String): String? =
        InnerTubeParser.artistFromSearch(call("search", buildJsonObject { put("query", name) }, auth = false), name)

    /** An artist page: header and shelves. */
    suspend fun artist(browseId: String): ArtistPage {
        val r = browse(browseId)
        val h = InnerTubeParser.header(r)
        val shelves = InnerTubeParser.shelves(r).filter { it.items.isNotEmpty() }
        return ArtistPage(browseId, h.title ?: "Artist", h.thumbnail, h.description, shelves)
    }

    // ---- Account features ------------------------------------------------------------------------

    data class Profile(val name: String, val handle: String?, val photo: String?)

    suspend fun profile(): Profile? = InnerTubeParser.profile(call("account/account_menu"))

    /** Personal home: the shelves YouTube Music shows you (Quick picks, Listen again, mixes…). */
    suspend fun home(maxShelves: Int = 12): List<InnerTubeParser.Shelf> {
        val first = browse("FEmusic_home")
        val shelves = InnerTubeParser.shelves(first).toMutableList()
        var token = InnerTubeParser.continuationToken(first)
        var guard = 0
        while (token != null && shelves.size < maxShelves && guard++ < 3) {
            val more = continuation(token)
            shelves += InnerTubeParser.shelves(more)
            token = InnerTubeParser.continuationToken(more)
        }
        return shelves.filter { it.items.isNotEmpty() }.take(maxShelves)
    }

    /** Playlists in your library (yours and saved ones), Liked Music excluded. */
    suspend fun libraryPlaylists(): List<Album> = pagedItems(browse("FEmusic_liked_playlists"), 8)
        .mapNotNull { it.toAlbum() }.filter { !it.id.endsWith("list=LM") }

    suspend fun libraryAlbums(): List<Album> = pagedItems(browse("FEmusic_liked_albums"), 8).mapNotNull { it.toAlbum() }

    /** Your Liked Music, newest first. */
    suspend fun likedSongs(max: Int = 2000): List<Track> = playlist("LM", max).tracks

    /**
     * A playlist ("PL…", "OLAK…", "LM", "VL…") or album ("MPREb…") with its tracks, all pages up
     * to [max]. Works for private playlists when signed in.
     */
    suspend fun playlist(id: String, max: Int = 1000): AlbumDetail {
        val browseId = when {
            id.startsWith("MPRE") || id.startsWith("VL") -> id
            else -> "VL$id"
        }
        val first = browse(browseId)
        val header = InnerTubeParser.header(first)
        val items = InnerTubeParser.items(first).filter { it.videoId != null }.toMutableList()
        var token = InnerTubeParser.continuationToken(first)
        var guard = 0
        while (token != null && items.size < max && guard++ < 40) {
            val more = continuation(token)
            items += InnerTubeParser.items(more).filter { it.videoId != null }
            token = InnerTubeParser.continuationToken(more)
        }
        val listId = header.playlistId ?: id.removePrefix("VL")
        val albumUrl = if (id.startsWith("MPRE")) "browse:$id" else YouTubeParsing.playlistUrl(listId)
        val isAlbum = id.startsWith("MPRE") || listId.startsWith("OLAK")
        val tracks = items.distinctBy { it.videoId }.take(max).mapNotNull {
            it.toTrack(albumId = if (isAlbum) albumUrl else null, albumTitle = if (isAlbum) header.title else null, fallbackArt = header.thumbnail)
        }
        return AlbumDetail(
            Album(albumUrl, Source.YOUTUBE, header.title ?: "Playlist", header.subtitle ?: "YouTube Music", header.year, header.thumbnail, tracks.size),
            tracks,
            header.description,
        )
    }

    suspend fun like(videoId: String, liked: Boolean) {
        call(if (liked) "like/like" else "like/removelike", buildJsonObject { putJsonObject("target") { put("videoId", videoId) } })
    }

    suspend fun addToPlaylist(playlistId: String, videoIds: List<String>) {
        call("browse/edit_playlist", buildJsonObject {
            put("playlistId", playlistId.removePrefix("VL"))
            put("actions", buildJsonArray {
                videoIds.forEach { v -> add(buildJsonObject { put("action", "ACTION_ADD_VIDEO"); put("addedVideoId", v); put("dedupeOption", "DEDUPE_OPTION_SKIP") }) }
            })
        })
    }

    suspend fun createPlaylist(title: String, videoIds: List<String> = emptyList()): String? {
        val r = call("playlist/create", buildJsonObject {
            put("title", title); put("description", ""); put("privacyStatus", "PRIVATE")
            if (videoIds.isNotEmpty()) put("videoIds", buildJsonArray { videoIds.forEach { add(JsonPrimitive(it)) } })
        })
        return (r["playlistId"] as? JsonPrimitive)?.content
    }

    private suspend fun pagedItems(first: JsonObject, maxPages: Int): List<InnerTubeParser.Item> {
        val items = InnerTubeParser.items(first).toMutableList()
        var token = InnerTubeParser.continuationToken(first)
        var guard = 0
        while (token != null && guard++ < maxPages) {
            val more = continuation(token)
            items += InnerTubeParser.items(more)
            token = InnerTubeParser.continuationToken(more)
        }
        return items
    }

    class SignedOutException : IOException("Your YouTube Music sign-in expired. Sign in again in Settings.")

    companion object {
        const val ORIGIN = "https://music.youtube.com"
        private const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        /** "1.YYYYMMDD.01.00" from two days ago: YouTube accepts recent dates, as the website's own builds. */
        val CLIENT_VERSION: String = SimpleDateFormat("yyyyMMdd", Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(System.currentTimeMillis() - 2 * 86_400_000L))
            .let { "1.$it.01.00" }

        /** SAPISID (or its __Secure-3P twin) from a cookie header. */
        fun sapisid(cookies: String?): String? {
            if (cookies.isNullOrBlank()) return null
            val map = cookies.split(';').mapNotNull { p -> p.trim().split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
            return map["SAPISID"] ?: map["__Secure-3PAPISID"]
        }

        /** "SAPISIDHASH <ts>_<sha1(ts SAPISID origin)>", the header the website sends. */
        fun sapisidHash(sapisid: String, epochSeconds: Long, origin: String = ORIGIN): String {
            val digest = MessageDigest.getInstance("SHA-1").digest("$epochSeconds $sapisid $origin".toByteArray())
            return "SAPISIDHASH ${epochSeconds}_${digest.joinToString("") { "%02x".format(it) }}"
        }
    }
}

/**
 * Turns InnerTube JSON into ReGx models. YouTube reshuffles its layout often, so instead of fixed
 * paths it searches the tree for the item renderers it knows (list rows and cards).
 */
object InnerTubeParser {
    enum class Kind { SONG, VIDEO, ALBUM, PLAYLIST, ARTIST, OTHER }

    data class Item(
        val kind: Kind,
        val title: String,
        val subtitle: String?,
        val videoId: String? = null,
        val browseId: String? = null,
        /** Album/playlist list id ("OLAK…", "PL…", "RDCLAK…"). */
        val playlistId: String? = null,
        val artist: String? = null,
        val album: String? = null,
        val albumBrowseId: String? = null,
        val durationMs: Long = 0,
        val thumbnail: String? = null,
    ) {
        fun toTrack(albumId: String? = null, albumTitle: String? = null, fallbackArt: String? = null): Track? {
            val id = videoId ?: return null
            return Track(
                id = "yt:$id", source = Source.YOUTUBE, title = title,
                artist = YouTubeParsing.cleanArtist(artist ?: subtitle ?: ""),
                album = album ?: albumTitle,
                albumId = albumBrowseId?.let { "browse:$it" } ?: albumId,
                durationMs = durationMs,
                streamUri = "${YouTubeParsing.SCHEME}://$id",
                artworkUri = (if (kind == Kind.SONG) thumbnail else null) ?: fallbackArt ?: thumbnail ?: YouTubeParsing.videoThumbnail(id),
            )
        }

        fun toAlbum(): Album? {
            val id = when (kind) {
                Kind.ALBUM -> playlistId?.let { YouTubeParsing.playlistUrl(it) } ?: browseId?.let { "browse:$it" }
                Kind.PLAYLIST -> (playlistId ?: browseId?.removePrefix("VL"))?.let { YouTubeParsing.playlistUrl(it) }
                else -> null
            } ?: return null
            return Album(id, Source.YOUTUBE, title, YouTubeParsing.cleanArtist(artist ?: subtitle ?: ""), artworkUri = thumbnail)
        }
    }

    data class Shelf(val title: String, val items: List<Item>)

    data class Header(val title: String?, val subtitle: String?, val year: String?, val thumbnail: String?, val description: String?, val playlistId: String?)

    // ---- Tree helpers ----

    private fun JsonElement?.obj(): JsonObject? = this as? JsonObject
    private fun JsonElement?.arr(): JsonArray? = this as? JsonArray
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** Follows keys (String) and indexes (Int); -1 = last element. */
    fun JsonElement?.at(vararg path: Any): JsonElement? {
        var cur = this
        for (p in path) cur = when (p) {
            is String -> cur.obj()?.get(p)
            is Int -> cur.arr()?.let { a -> if (p < 0) a.lastOrNull() else a.getOrNull(p) }
            else -> null
        } ?: return null
        return cur
    }

    /** Every object stored under [key] anywhere below [root], in document order. */
    fun findAll(root: JsonElement?, key: String, out: MutableList<JsonObject> = mutableListOf()): List<JsonObject> {
        when (root) {
            is JsonObject -> for ((k, v) in root) { if (k == key && v is JsonObject) out += v else findAll(v, key, out) }
            is JsonArray -> root.forEach { findAll(it, key, out) }
            else -> {}
        }
        return out
    }

    private fun runsText(e: JsonElement?): String? =
        e.at("runs").arr()?.joinToString("") { it.at("text").str().orEmpty() }?.takeIf { it.isNotBlank() } ?: e.at("simpleText").str()

    private fun pageType(run: JsonElement?): String? =
        run.at("navigationEndpoint", "browseEndpoint", "browseEndpointContextSupportedConfigs", "browseEndpointContextMusicConfig", "pageType").str()

    private fun thumb(e: JsonElement?): String? {
        val list = (e.at("musicThumbnailRenderer", "thumbnail", "thumbnails") ?: e.at("thumbnails")
            ?: e.at("croppedSquareThumbnailRenderer", "thumbnail", "thumbnails")).arr() ?: return null
        val url = list.lastOrNull().at("url").str() ?: return null
        return YouTubeParsing.sized(if (url.startsWith("//")) "https:$url" else url, 544)
    }

    private val durationRe = Regex("^\\d{1,2}(:\\d{2}){1,2}$")
    private val yearRe = Regex("^(19|20)\\d{2}$")

    fun parseDuration(text: String?): Long {
        if (text == null || !durationRe.matches(text.trim())) return 0
        return text.trim().split(':').fold(0L) { acc, p -> acc * 60 + (p.toLongOrNull() ?: 0) } * 1000
    }

    private fun kindOf(pageType: String?): Kind = when (pageType) {
        "MUSIC_PAGE_TYPE_ALBUM", "MUSIC_PAGE_TYPE_AUDIOBOOK" -> Kind.ALBUM
        "MUSIC_PAGE_TYPE_PLAYLIST" -> Kind.PLAYLIST
        "MUSIC_PAGE_TYPE_ARTIST", "MUSIC_PAGE_TYPE_USER_CHANNEL", "MUSIC_PAGE_TYPE_LIBRARY_ARTIST" -> Kind.ARTIST
        else -> Kind.OTHER
    }

    private val separators = setOf("•", "·", "&", ",", " & ", ", ", " • ")
    private val typeWords = setOf("Song", "Video", "Album", "Single", "EP", "Playlist", "Artist", "Episode")

    /** Artist names from subtitle runs: linked artists, or the first plain run that isn't a type word. */
    private fun artistOf(runs: List<JsonElement>): String? {
        val linked = runs.filter { kindOf(pageType(it)) == Kind.ARTIST }.mapNotNull { it.at("text").str() }
        if (linked.isNotEmpty()) return linked.joinToString(", ")
        return runs.mapNotNull { it.at("text").str()?.trim() }
            .firstOrNull { it.isNotEmpty() && it !in separators && it !in typeWords && !durationRe.matches(it) && !yearRe.matches(it) && !it.endsWith(" views") && !it.endsWith(" plays") && !it.endsWith(" songs") && !it.endsWith(" tracks") }
    }

    // ---- Renderers ----

    /** A list row: a song in a playlist/album/library, or an album/playlist/artist in a list. */
    fun responsive(o: JsonObject): Item? {
        val flex = o["flexColumns"].arr()?.map { it.at("musicResponsiveListItemFlexColumnRenderer", "text", "runs").arr()?.toList().orEmpty() }.orEmpty()
        val title = flex.getOrNull(0)?.joinToString("") { it.at("text").str().orEmpty() }?.takeIf { it.isNotBlank() } ?: return null
        val playButton = o.at("overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint")
        val videoId = o.at("playlistItemData", "videoId").str()
            ?: playButton.at("watchEndpoint", "videoId").str()
            ?: flex.getOrNull(0)?.firstOrNull().at("navigationEndpoint", "watchEndpoint", "videoId").str()
        val rest = flex.drop(1).flatten()
        val fixed = o["fixedColumns"].arr()?.mapNotNull { runsText(it.at("musicResponsiveListItemFixedColumnRenderer", "text")) }.orEmpty()
        val duration = (fixed + rest.mapNotNull { it.at("text").str() }).map { parseDuration(it) }.firstOrNull { it > 0 } ?: 0
        val albumRun = rest.firstOrNull { kindOf(pageType(it)) == Kind.ALBUM }
        val subtitle = rest.joinToString("") { it.at("text").str().orEmpty() }.takeIf { it.isNotBlank() }
        val art = thumb(o["thumbnail"])
        if (videoId != null) {
            val isVideo = o.at("flexColumnDisplayStyle").str() == null && art?.contains("i.ytimg.com") == true && albumRun == null
            return Item(
                if (isVideo) Kind.VIDEO else Kind.SONG, title, subtitle, videoId = videoId,
                artist = artistOf(rest), album = albumRun.at("text").str(),
                albumBrowseId = albumRun.at("navigationEndpoint", "browseEndpoint", "browseId").str(),
                durationMs = duration, thumbnail = art,
            )
        }
        val browse = o.at("navigationEndpoint", "browseEndpoint")
        val browseId = browse.at("browseId").str() ?: return null
        val kind = kindOf(browse.at("browseEndpointContextSupportedConfigs", "browseEndpointContextMusicConfig", "pageType").str())
        val listId = playButton.at("watchPlaylistEndpoint", "playlistId").str() ?: playButton.at("watchEndpoint", "playlistId").str()
        return Item(kind, title, subtitle, browseId = browseId, playlistId = listId, artist = artistOf(rest), thumbnail = art)
    }

    /** A card in a carousel or grid. */
    fun twoRow(o: JsonObject): Item? {
        val title = runsText(o["title"]) ?: return null
        val subRuns = o.at("subtitle", "runs").arr()?.toList().orEmpty()
        val subtitle = runsText(o["subtitle"])
        val nav = o["navigationEndpoint"]
        val art = thumb(o["thumbnailRenderer"])
        val playButton = o.at("thumbnailOverlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint")
        nav.at("watchEndpoint", "videoId").str()?.let { vid ->
            val isVideo = o.at("aspectRatio").str()?.contains("16_BY_9") == true
            return Item(if (isVideo) Kind.VIDEO else Kind.SONG, title, subtitle, videoId = vid, artist = artistOf(subRuns), thumbnail = art)
        }
        val browse = nav.at("browseEndpoint") ?: return null
        val browseId = browse.at("browseId").str() ?: return null
        val kind = kindOf(browse.at("browseEndpointContextSupportedConfigs", "browseEndpointContextMusicConfig", "pageType").str())
        val listId = playButton.at("watchPlaylistEndpoint", "playlistId").str() ?: playButton.at("watchEndpoint", "playlistId").str()
        return Item(kind, title, subtitle, browseId = browseId, playlistId = listId, artist = artistOf(subRuns), thumbnail = art)
    }

    private fun itemOf(e: JsonElement?): Item? =
        e.at("musicResponsiveListItemRenderer").obj()?.let(::responsive) ?: e.at("musicTwoRowItemRenderer").obj()?.let(::twoRow)

    /** Every song/album/playlist item below [root]. */
    fun items(root: JsonElement?): List<Item> {
        val out = mutableListOf<Item>()
        fun walk(e: JsonElement?) {
            when (e) {
                is JsonObject -> for ((k, v) in e) {
                    when (k) {
                        "musicResponsiveListItemRenderer" -> v.obj()?.let(::responsive)?.let(out::add)
                        "musicTwoRowItemRenderer" -> v.obj()?.let(::twoRow)?.let(out::add)
                        else -> walk(v)
                    }
                }
                is JsonArray -> e.forEach(::walk)
                else -> {}
            }
        }
        walk(root)
        return out
    }

    /** Titled shelves (home carousels and lists). */
    fun shelves(root: JsonElement?): List<Shelf> {
        val out = mutableListOf<Shelf>()
        for (c in findAll(root, "musicCarouselShelfRenderer")) {
            val title = runsText(c.at("header", "musicCarouselShelfBasicHeaderRenderer", "title")) ?: continue
            out += Shelf(title, c["contents"].arr()?.mapNotNull(::itemOf).orEmpty())
        }
        for (s in findAll(root, "musicShelfRenderer")) {
            val title = runsText(s["title"]) ?: continue
            out += Shelf(title, s["contents"].arr()?.mapNotNull(::itemOf).orEmpty())
        }
        return out
    }

    /** The next-page token of a browse or continuation answer, if any. */
    fun continuationToken(root: JsonElement?): String? {
        findAll(root, "continuationItemRenderer").firstNotNullOfOrNull {
            it.at("continuationEndpoint", "continuationCommand", "token").str()
        }?.let { return it }
        return findAll(root, "nextContinuationData").firstNotNullOfOrNull { it.at("continuation").str() }
    }

    /** Title, artist/owner, cover and description of a playlist or album page. */
    fun header(root: JsonElement?): Header {
        val h = sequenceOf("musicResponsiveHeaderRenderer", "musicDetailHeaderRenderer", "musicEditablePlaylistDetailHeaderRenderer", "musicImmersiveHeaderRenderer", "musicVisualHeaderRenderer")
            .firstNotNullOfOrNull { findAll(root, it).firstOrNull() }
        val title = runsText(h?.get("title"))
        val strap = runsText(h?.get("straplineTextOne")) ?: h?.at("subtitle", "runs").arr()?.toList()?.let(::artistOf)
        val sub2 = runsText(h?.get("subtitle")).orEmpty()
        val year = Regex("\\b(19|20)\\d{2}\\b").find(sub2)?.value
        val art = thumb(h?.get("thumbnail")) ?: thumb(h?.at("thumbnail", "croppedSquareThumbnailRenderer"))
        val desc = runsText(h?.at("description", "musicDescriptionShelfRenderer", "description")) ?: runsText(h?.get("description"))
        val listId = findAll(root, "watchPlaylistEndpoint").firstNotNullOfOrNull { it.at("playlistId").str() }
            ?: root.at("microformat", "microformatDataRenderer", "urlCanonical").str()?.substringAfter("list=", "")?.takeIf { it.isNotEmpty() }
        return Header(title, strap, year, art, desc?.take(600), listId)
    }

    /**
     * The artist id from a search answer: the top-result card or an artist row whose name matches
     * [name] (case-insensitive), else the first artist found.
     */
    fun artistFromSearch(root: JsonElement?, name: String): String? {
        val wanted = YouTubeParsing.cleanArtist(name).lowercase().substringBefore(",").substringBefore(" & ").trim()
        val found = mutableListOf<Pair<String, String>>() // title to browseId
        for (card in findAll(root, "musicCardShelfRenderer")) {
            val run = card.at("title", "runs", 0)
            val id = run.at("navigationEndpoint", "browseEndpoint", "browseId").str()
            if (id != null && kindOf(pageType(run)) == Kind.ARTIST) found += (run.at("text").str().orEmpty() to id)
        }
        items(root).filter { it.kind == Kind.ARTIST && it.browseId != null }.forEach { found += (it.title to it.browseId!!) }
        return (found.firstOrNull { it.first.lowercase().trim() == wanted } ?: found.firstOrNull())?.second
    }

    fun profile(root: JsonElement?): InnerTube.Profile? {
        val h = findAll(root, "activeAccountHeaderRenderer").firstOrNull() ?: return null
        val name = runsText(h["accountName"]) ?: return null
        return InnerTube.Profile(name, runsText(h["channelHandle"]), thumb(h["accountPhoto"]))
    }
}
