package com.regx.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/** Raw LRCLIB answer, before parsing. */
data class LrcLibResult(val synced: String?, val plain: String?, val instrumental: Boolean)

/** https://lrclib.net — free, open lyrics database. No key needed. */
class LrcLibApi(private val http: OkHttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun find(artist: String, title: String, album: String?, durationSec: Long?): LrcLibResult? = withContext(Dispatchers.IO) {
        exact(artist, title, album, durationSec) ?: search(artist, title, durationSec)
    }

    private fun exact(artist: String, title: String, album: String?, durationSec: Long?): LrcLibResult? {
        val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("artist_name", artist)
            .addQueryParameter("track_name", title)
            .apply { if (!album.isNullOrBlank()) addQueryParameter("album_name", album) }
            .apply { if (durationSec != null && durationSec > 0) addQueryParameter("duration", durationSec.toString()) }
            .build()
        val body = call(url.toString()) ?: return null
        return (json.parseToJsonElement(body) as? JsonObject)?.toResult()
    }

    private fun search(artist: String, title: String, durationSec: Long?): LrcLibResult? {
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .build()
        val body = call(url.toString()) ?: return null
        val items = (json.parseToJsonElement(body) as? JsonArray)?.mapNotNull { it as? JsonObject } ?: return null
        // Prefer synced results whose length is close to ours.
        val best = items.sortedWith(compareBy<JsonObject>(
            { if (it.s("syncedLyrics") != null) 0 else 1 },
            { durationSec?.let { d -> kotlin.math.abs((it.d("duration") ?: 0.0) - d) } ?: 0.0 },
        )).firstOrNull { durationSec == null || kotlin.math.abs((it.d("duration") ?: durationSec.toDouble()) - durationSec) < 15 }
        return best?.toResult()
    }

    private fun call(url: String): String? =
        http.newCall(Request.Builder().url(url).header("Lrclib-Client", "ReGx (Android music player)").build()).execute().use { r ->
            if (r.code == 404) null else if (!r.isSuccessful) throw java.io.IOException("lrclib ${r.code}") else r.body.string()
        }

    private fun JsonObject.toResult() = LrcLibResult(
        synced = s("syncedLyrics"),
        plain = s("plainLyrics"),
        instrumental = (this["instrumental"] as? JsonPrimitive)?.booleanOrNull == true,
    )

    private fun JsonObject.s(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    private fun JsonObject.d(k: String) = (this[k] as? JsonPrimitive)?.doubleOrNull
}
