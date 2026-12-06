package com.regx.source.archive

import com.regx.model.Album
import com.regx.model.AlbumDetail
import com.regx.model.Source
import com.regx.model.Track
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Pure parsing of Internet Archive JSON (advancedsearch + metadata APIs). No Android
 * dependencies so it can be unit-tested on the JVM.
 *
 * Archive fields are loosely typed: a field can be a string, a number or an array of strings,
 * and track lengths come either as seconds ("323.81") or as "mm:ss"/"h:mm:ss".
 */
object ArchiveParser {
    const val BASE = "https://archive.org"
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun artworkFor(identifier: String) = "$BASE/services/img/$identifier"

    fun streamUrl(identifier: String, fileName: String) = "$BASE/download/$identifier/${encodePath(fileName)}"

    fun parseSearch(body: String): List<Album> {
        val root = json.parseToJsonElement(body).jsonObject
        val docs = root["response"]?.jsonObject?.get("docs")?.jsonArray ?: return emptyList()
        return docs.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.str("identifier") ?: return@mapNotNull null
            Album(
                id = id,
                source = Source.ARCHIVE,
                title = o.str("title") ?: id,
                artist = o.str("creator") ?: "Internet Archive",
                year = o.str("year") ?: o.str("date")?.take(4),
                artworkUri = artworkFor(id),
                downloads = o.str("downloads")?.toDoubleOrNull()?.toLong(),
            )
        }
    }

    /** Which audio file to keep for each track. */
    enum class Quality { MP3, LOSSLESS }

    private val mp3Rank = listOf("VBR MP3", "320Kbps MP3", "256Kbps MP3", "224Kbps MP3", "192Kbps MP3", "160Kbps MP3", "MP3", "128Kbps MP3", "112Kbps MP3", "96Kbps MP3", "80Kbps MP3", "64Kbps MP3", "56Kbps MP3", "48Kbps MP3", "40Kbps MP3", "32Kbps MP3", "24Kbps MP3", "16Kbps MP3")
    private val lossless = listOf("Flac", "24bit Flac", "Apple Lossless Audio", "WAVE")
    private val other = listOf("Ogg Vorbis", "Opus", "AAC", "M4A")

    fun formatRank(format: String, quality: Quality): Int? {
        val order = when (quality) {
            Quality.MP3 -> mp3Rank + other + lossless
            Quality.LOSSLESS -> lossless + mp3Rank + other
        }
        val i = order.indexOf(format)
        return if (i >= 0) i else null
    }

    fun parseMetadata(identifier: String, body: String, quality: Quality = Quality.MP3): AlbumDetail {
        val root = json.parseToJsonElement(body).jsonObject
        val meta = root["metadata"]?.jsonObject ?: JsonObject(emptyMap())
        val albumTitle = meta.str("title") ?: identifier
        val albumArtist = meta.str("creator") ?: meta.str("artist") ?: "Internet Archive"
        val year = meta.str("year") ?: meta.str("date")?.take(4)
        val art = artworkFor(identifier)
        val files = root["files"]?.jsonArray?.mapNotNull { it as? JsonObject } ?: emptyList()

        data class F(val name: String, val format: String, val original: String?, val title: String?, val track: Int?, val lengthMs: Long, val artist: String?)
        val parsed = files.mapNotNull { o ->
            val name = o.str("name") ?: return@mapNotNull null
            if (name.startsWith("__") || name.contains("/__")) return@mapNotNull null
            F(
                name = name,
                format = o.str("format") ?: return@mapNotNull null,
                original = o.str("original"),
                title = o.str("title"),
                track = parseTrackNumber(o.str("track")),
                lengthMs = parseLengthMs(o.str("length")),
                artist = o.str("creator") ?: o.str("artist"),
            )
        }
        val audio = parsed.filter { formatRank(it.format, quality) != null }
        // A derivative points at its source with "original"; group each source with its derivatives.
        val names = parsed.mapTo(HashSet()) { it.name }
        val groups = audio.groupBy { it.original?.takeIf { o -> o in names } ?: it.name }
        val tracks = groups.map { (key, members) ->
            val chosen = members.minBy { formatRank(it.format, quality)!! }
            val title = members.firstNotNullOfOrNull { it.title?.takeIf(String::isNotBlank) }
                ?: parsed.firstOrNull { it.name == key }?.title?.takeIf(String::isNotBlank)
                ?: prettyFileName(chosen.name)
            val number = members.firstNotNullOfOrNull { it.track } ?: parsed.firstOrNull { it.name == key }?.track
            val length = members.maxOf { it.lengthMs }.takeIf { it > 0 } ?: parsed.firstOrNull { it.name == key }?.lengthMs ?: 0L
            Track(
                id = "archive:$identifier/${chosen.name}",
                source = Source.ARCHIVE,
                title = title,
                artist = members.firstNotNullOfOrNull { it.artist } ?: albumArtist,
                album = albumTitle,
                albumId = identifier,
                durationMs = length,
                streamUri = streamUrl(identifier, chosen.name),
                artworkUri = art,
                trackNumber = number,
            ) to key
        }
        val sorted = if (tracks.all { it.first.trackNumber != null }) {
            tracks.sortedWith(compareBy({ it.first.trackNumber }, { it.second }))
        } else {
            tracks.sortedBy { it.second.lowercase() }
        }.map { it.first }

        return AlbumDetail(
            album = Album(identifier, Source.ARCHIVE, albumTitle, albumArtist, year, art, sorted.size),
            tracks = sorted,
            description = meta.str("description")?.let(::stripHtml)?.take(600),
        )
    }

    /** "01", "3", "3/12" → number; null if absent or not numeric. */
    fun parseTrackNumber(raw: String?): Int? = raw?.substringBefore('/')?.trim()?.toIntOrNull()

    /** "323.81" (seconds), "05:23" or "1:02:03" → milliseconds. */
    fun parseLengthMs(raw: String?): Long {
        if (raw.isNullOrBlank()) return 0
        val s = raw.trim()
        if (':' in s) {
            val parts = s.split(':').map { it.toDoubleOrNull() ?: return 0 }
            var secs = 0.0
            for (p in parts) secs = secs * 60 + p
            return (secs * 1000).toLong()
        }
        return ((s.toDoubleOrNull() ?: return 0) * 1000).toLong()
    }

    fun prettyFileName(name: String): String =
        name.substringAfterLast('/').substringBeforeLast('.').replace('_', ' ').trim()

    /** Percent-encodes a file path for a URL, keeping "/" separators. */
    fun encodePath(path: String): String {
        val sb = StringBuilder()
        for (b in path.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt() and 0xFF
            val ch = c.toChar()
            if (ch.isLetterOrDigit() && c < 128 || ch in "-._~/") sb.append(ch)
            else sb.append('%').append("%02X".format(c))
        }
        return sb.toString()
    }

    /** Keeps letters, digits, spaces and a few safe characters so user text can't break the Lucene query. */
    fun sanitizeQuery(q: String): String =
        q.filter { it.isLetterOrDigit() || it.isWhitespace() || it in "'-.&" }.trim().replace(Regex("\\s+"), " ")

    fun searchQuery(userQuery: String): String {
        val q = sanitizeQuery(userQuery)
        return "(title:($q) OR creator:($q)) AND mediatype:audio"
    }

    private fun stripHtml(s: String) = s.replace(Regex("<[^>]+>"), " ").replace("&nbsp;", " ").replace("&amp;", "&").replace(Regex("\\s+"), " ").trim()

    private fun JsonObject.str(key: String): String? = this[key]?.firstString()

    private fun JsonElement.firstString(): String? = when (this) {
        is JsonPrimitive -> contentOrNull?.takeIf { it.isNotBlank() }
        is JsonArray -> firstOrNull()?.firstString()
        else -> null
    }
}
