package com.regx.source.spotify

import com.regx.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.text.Normalizer
import kotlin.math.abs

/** A song as Spotify lists it. */
data class SpotifyTrack(val title: String, val artists: List<String>, val durationMs: Long)

/** A Spotify playlist or album, as read from its public page. */
data class SpotifyList(val type: String, val name: String, val owner: String?, val cover: String?, val tracks: List<SpotifyTrack>)

/**
 * Reads a public Spotify playlist or album from its link, with no account and no API key: the
 * public embed page (open.spotify.com/embed/…) carries the list as JSON. Spotify includes up to
 * 100 songs of a playlist there; albums come complete. Nothing about the user is sent.
 */
class SpotifyReader(client: OkHttpClient) {
    private val http = client.newBuilder().apply { interceptors().clear() }.build()

    suspend fun load(link: String): SpotifyList = withContext(Dispatchers.IO) {
        val (type, id) = SpotifyLinks.parse(link) ?: throw IOException("That isn't a Spotify playlist or album link")
        val req = Request.Builder().url("https://open.spotify.com/embed/$type/$id")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36")
            .header("Accept-Language", "en")
            .build()
        val html = http.newCall(req).execute().use { r ->
            if (r.code == 404) throw IOException("Spotify couldn't find this $type. Is it public?")
            if (!r.isSuccessful) throw IOException("Spotify answered ${r.code}")
            r.body.string()
        }
        SpotifyLinks.parseEmbed(html) ?: throw IOException("Couldn't read this $type from Spotify")
    }
}

/** Pure helpers (unit-tested). */
object SpotifyLinks {
    /**
     * "https://open.spotify.com/(intl-xx/)playlist/ID?si=…", "spotify:album:ID", or text that
     * contains such a link (as shared from the Spotify app) → ("playlist" | "album", ID).
     */
    fun parse(text: String): Pair<String, String>? {
        Regex("open\\.spotify\\.com/(?:intl-[a-zA-Z-]+/)?(?:embed/)?(playlist|album)/([A-Za-z0-9]{10,})").find(text)?.let { return it.groupValues[1] to it.groupValues[2] }
        Regex("spotify:(playlist|album):([A-Za-z0-9]{10,})").find(text)?.let { return it.groupValues[1] to it.groupValues[2] }
        return null
    }

    fun parseEmbed(html: String): SpotifyList? {
        val raw = Regex("<script id=\"__NEXT_DATA__\" type=\"application/json\">(.*?)</script>", RegexOption.DOT_MATCHES_ALL).find(html)?.groupValues?.get(1) ?: return null
        val root = runCatching { Json.parseToJsonElement(raw) }.getOrNull() ?: return null
        val e = root.at("props", "pageProps", "state", "data", "entity") as? JsonObject ?: return null
        val tracks = (e["trackList"] as? JsonArray)?.mapNotNull { t ->
            val title = t.at("title").str()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artists = t.at("subtitle").str().orEmpty().split(",").map { it.replace(' ', ' ').trim() }.filter { it.isNotEmpty() }
            SpotifyTrack(title, artists, (t.at("duration") as? JsonPrimitive)?.longOrNull ?: 0)
        }.orEmpty()
        val cover = (e.at("coverArt", "sources") as? JsonArray ?: e.at("visualIdentity", "image") as? JsonArray)
            ?.mapNotNull { it.at("url").str() }?.lastOrNull()
        return SpotifyList(
            type = e.at("type").str() ?: "playlist",
            name = e.at("name").str() ?: e.at("title").str() ?: "Spotify playlist",
            owner = e.at("subtitle").str()?.replace(' ', ' '),
            cover = cover,
            tracks = tracks,
        )
    }

    private fun JsonElement?.at(vararg path: String): JsonElement? {
        var cur = this
        for (p in path) cur = (cur as? JsonObject)?.get(p) ?: return null
        return cur
    }

    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
}

/**
 * Picks the YouTube Music song that is the same recording as a Spotify track: titles compared
 * without "(feat. …)", "- Remastered" and the like, artists overlapping, and length within a few
 * seconds. Below [MIN_SCORE] it's no match (better to leave a song out than add the wrong one).
 */
object TrackMatcher {
    const val MIN_SCORE = 0.55

    fun query(t: SpotifyTrack): String = "${core(t.title)} ${t.artists.firstOrNull().orEmpty()}".trim()

    fun best(t: SpotifyTrack, candidates: List<Track>): Track? =
        candidates.map { it to score(t, it) }.filter { it.second >= MIN_SCORE }.maxByOrNull { it.second }?.first

    fun score(t: SpotifyTrack, c: Track): Double {
        val a = words(core(t.title)); val b = words(core(c.title))
        val titleSim = if (a.isEmpty() || b.isEmpty()) 0.0 else (a intersect b).size.toDouble() / (a union b).size
        val spArtists = t.artists.map(::norm).filter { it.isNotEmpty() }
        val cArtist = norm(c.artist)
        val artistHit = spArtists.any { cArtist.contains(it) || (cArtist.length > 2 && it.contains(cArtist)) }
            || spArtists.any { norm(c.title).contains(it) }
        val durScore = if (t.durationMs <= 0 || c.durationMs <= 0) 0.5 else {
            val d = abs(t.durationMs - c.durationMs) / 1000.0
            when { d <= 3 -> 1.0; d <= 8 -> 0.7; d <= 20 -> 0.3; else -> 0.0 }
        }
        // A different version (live, remix, sped up…) that the Spotify title doesn't mention.
        val versionPenalty = VERSION_WORDS.count { w -> w in b && w !in a } * 0.25
        return 0.55 * titleSim + 0.3 * (if (artistHit) 1.0 else 0.0) + 0.15 * durScore - versionPenalty
    }

    private val VERSION_WORDS = setOf("live", "remix", "sped", "slowed", "acoustic", "instrumental", "karaoke", "cover", "reverb", "nightcore", "8d")

    /** The title without featuring credits, remaster and version tags in brackets or after " - ". */
    fun core(title: String): String {
        var s = title
        s = s.replace(Regex("\\s*[(\\[](feat\\.?|ft\\.?|with|featuring)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("\\s*[(\\[][^)\\]]*(remaster|version|mono|stereo|edit|from |deluxe|bonus)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE), "")
        s = s.replace(Regex("\\s+-\\s+.*(remaster|version|mono|stereo|edit|from ).*$", RegexOption.IGNORE_CASE), "")
        return s.trim()
    }

    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
            .replace("&", "and").replace(Regex("[^\\p{L}\\p{N} ]"), " ").replace(Regex("\\s+"), " ").trim()

    private fun words(s: String): Set<String> = norm(s).split(' ').filter { it.isNotEmpty() }.toSet()
}
