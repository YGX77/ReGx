package com.regx.playback

import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import com.regx.source.youtube.YouTubeMusic
import com.regx.source.youtube.YouTubeParsing
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Makes skips near-instant: once the current song is playing, resolves the next two queue items
 * (their URLs land in [YouTubeMusic]'s memory cache) and downloads the first [HEAD_BYTES] of the
 * very next one into the media cache under the same "yt:<id>" key the player uses.
 *
 * Runs on one low-priority background thread; anything in flight is cancelled when the queue or
 * the current item changes. Player access happens on the main thread only.
 */
@OptIn(UnstableApi::class)
class Prefetcher(
    private val player: Player,
    private val youtube: () -> YouTubeMusic,
    private val cache: CacheDataSource.Factory,
) : Player.Listener {
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "regx-prefetch").apply { priority = Thread.MIN_PRIORITY; isDaemon = true } }
    private var task: Future<*>? = null
    @Volatile private var writer: CacheWriter? = null
    private var lastPlan: List<String> = emptyList()

    override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) schedule() }
    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { lastPlan = emptyList(); if (player.isPlaying) schedule() }
    override fun onTimelineChanged(timeline: Timeline, reason: Int) { if (player.isPlaying) schedule() }
    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) { if (player.isPlaying) schedule() }

    private fun schedule() {
        val ids = nextVideoIds(2)
        if (ids == lastPlan) return
        lastPlan = ids
        cancel()
        if (ids.isEmpty()) return
        task = executor.submit {
            try {
                ids.forEachIndexed { i, id ->
                    if (Thread.currentThread().isInterrupted) return@submit
                    val r = youtube().resolve(id)
                    if (i == 0) cacheHead(id, r.url)
                }
            } catch (e: Exception) {
                if (e !is InterruptedException && e !is java.io.InterruptedIOException) Log.d("ReGxPerf", "prefetch skipped: ${e.message}")
            }
        }
    }

    private fun cacheHead(id: String, url: String) {
        val spec = DataSpec.Builder().setUri(url).setKey("yt:$id").setPosition(0).setLength(HEAD_BYTES).build()
        val w = CacheWriter(cache.createDataSourceForDownloading(), spec, null, null)
        writer = w
        try { w.cache() } finally { if (writer === w) writer = null }
    }

    /** The video ids that would play next, following shuffle and repeat-all order. */
    private fun nextVideoIds(n: Int): List<String> {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) return emptyList()
        val repeat = if (player.repeatMode == Player.REPEAT_MODE_ONE) Player.REPEAT_MODE_OFF else player.repeatMode
        val out = ArrayList<String>(n)
        var index = player.currentMediaItemIndex
        repeat(n) {
            index = timeline.getNextWindowIndex(index, repeat, player.shuffleModeEnabled)
            if (index == C.INDEX_UNSET) return out
            val uri = player.getMediaItemAt(index).run { localConfiguration?.uri ?: requestMetadata.mediaUri }
            if (uri?.scheme == YouTubeParsing.SCHEME) uri.host?.let(out::add)
        }
        return out
    }

    private fun cancel() {
        writer?.cancel()
        task?.cancel(true)
        task = null
    }

    fun release() {
        cancel()
        executor.shutdownNow()
    }

    companion object {
        /** About 25 s of 160 kbps Opus: enough for playback to start instantly from cache. */
        const val HEAD_BYTES = 512L * 1024
    }
}
