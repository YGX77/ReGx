package com.regx.data

import com.regx.model.Source
import com.regx.model.Track
import com.regx.source.youtube.YouTubeMusic
import com.regx.source.youtube.YouTubeParsing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar

/**
 * Home recommendations, cached on disk so Home opens instantly:
 * - **Quick picks**: the YouTube Music radio of the last song you played (minus that song).
 * - **Trending**: YouTube's music chart, or a "top hits" search where the chart is empty.
 *
 * Refreshed in the background when older than 6 h, or 20 min after your latest song changed.
 */
class HomeFeed(private val youtube: () -> YouTubeMusic, dir: File, private val scope: CoroutineScope) {
    data class Feed(
        val quickPicks: List<Track>,
        val seedId: String?,
        val seedTitle: String?,
        val trending: List<Track>,
        val fetchedAt: Long,
    )

    @Serializable private data class T(val id: String, val title: String, val artist: String, val album: String? = null, val albumId: String? = null, val durationMs: Long = 0, val streamUri: String, val artworkUri: String? = null)
    @Serializable private data class F(val quickPicks: List<T>, val seedId: String? = null, val seedTitle: String? = null, val trending: List<T>, val fetchedAt: Long)

    private val file = File(dir, "home_feed.json")
    private val json = Json { ignoreUnknownKeys = true }
    private val _feed = MutableStateFlow(load())
    val feed: StateFlow<Feed?> = _feed.asStateFlow()
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    fun refreshIfStale(recent: List<Track>, force: Boolean = false) {
        if (_loading.value) return
        val seed = recent.firstOrNull { it.source == Source.YOUTUBE }
        val f = _feed.value
        val now = System.currentTimeMillis()
        val stale = force || f == null || now - f.fetchedAt > 6 * 3600_000L ||
            (seed != null && seed.id != f.seedId && now - f.fetchedAt > 20 * 60_000L)
        if (!stale) return
        _loading.value = true
        scope.launch(Dispatchers.IO) {
            try {
                val yt = youtube()
                val picks = seed?.let { s ->
                    YouTubeParsing.videoId(s.streamUri)?.let { id -> runCatching { yt.mix(id, max = 30).filter { it.id != s.id } }.getOrNull() }
                }.orEmpty()
                val trending = runCatching { yt.trending() }.getOrNull().orEmpty().ifEmpty {
                    runCatching { yt.searchSongs("top hits ${Calendar.getInstance().get(Calendar.YEAR)}") }.getOrNull().orEmpty()
                }
                val next = Feed(
                    quickPicks = picks.ifEmpty { f?.quickPicks.orEmpty() },
                    seedId = if (picks.isNotEmpty()) seed?.id else f?.seedId,
                    seedTitle = if (picks.isNotEmpty()) seed?.title else f?.seedTitle,
                    trending = trending.ifEmpty { f?.trending.orEmpty() },
                    fetchedAt = if (picks.isEmpty() && trending.isEmpty()) (f?.fetchedAt ?: 0) else now,
                )
                _feed.value = next
                save(next)
            } finally {
                _loading.value = false
            }
        }
    }

    private fun Track.t() = T(id, title, artist, album, albumId, durationMs, streamUri, artworkUri)
    private fun T.track() = Track(id, Source.YOUTUBE, title, artist, album, albumId, durationMs, streamUri, artworkUri)

    private fun save(f: Feed) = runCatching {
        file.writeText(json.encodeToString(F.serializer(), F(f.quickPicks.map { it.t() }, f.seedId, f.seedTitle, f.trending.map { it.t() }, f.fetchedAt)))
    }

    private fun load(): Feed? = runCatching {
        if (!file.exists()) return null
        val d = json.decodeFromString(F.serializer(), file.readText())
        Feed(d.quickPicks.map { it.track() }, d.seedId, d.seedTitle, d.trending.map { it.track() }, d.fetchedAt)
    }.getOrNull()
}
