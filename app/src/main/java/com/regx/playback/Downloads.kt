@file:OptIn(UnstableApi::class)

package com.regx.playback

import android.app.Notification
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.DefaultDownloadIndex
import androidx.media3.exoplayer.offline.DefaultDownloaderFactory
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Requirements
import androidx.media3.exoplayer.scheduler.Scheduler
import com.regx.R
import com.regx.ReGxApp
import com.regx.model.Source
import com.regx.model.Track
import com.regx.model.TrackDto
import com.regx.source.youtube.YouTubeMusic
import com.regx.source.youtube.YouTubeParsing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.Executors

/**
 * Songs saved on the phone for offline listening, with Media3's DownloadManager.
 *
 * Audio goes to its own cache in app storage (never evicted, survives "clear cache") under the key
 * "yt:<id>", always at the best quality. Playback reads this cache first (see [PlaybackService]),
 * so a downloaded song starts instantly and plays with no connection. The song's details travel in
 * the download record itself, so the Downloads list works offline too.
 */
class Downloads(
    private val context: Context,
    databaseProvider: DatabaseProvider,
    http: OkHttpClient,
    youtube: () -> YouTubeMusic,
    private val scope: CoroutineScope,
) {
    enum class Status { QUEUED, DOWNLOADING, DONE, FAILED }

    data class Item(val track: Track, val status: Status, val percent: Float, val bytes: Long)

    /** Never evicted: only removing a download frees its space. */
    val cache = SimpleCache(File(context.filesDir, "downloads"), NoOpCacheEvictor(), databaseProvider)

    /** Downloads use the best stream, keyed like best-quality streaming ("yt:<id>"). */
    val cacheKeys = CacheKeyFactory { spec -> keyFor(spec) }

    private val _items = MutableStateFlow<Map<String, Item>>(emptyMap())
    /** Every download by track id, in the order they were added. */
    val items: StateFlow<Map<String, Item>> = _items.asStateFlow()

    private var ticker: Job? = null

    val manager: DownloadManager by lazy {
        val upstream = CacheDataSource.Factory()
            .setCache(cache)
            .setCacheKeyFactory(cacheKeys)
            .setUpstreamDataSourceFactory(YouTubeDataSource.Factory(OkHttpClient.Builder().connectionPool(http.connectionPool).build(), youtube, reportTimings = false))
        DownloadManager(context, DefaultDownloadIndex(databaseProvider), DefaultDownloaderFactory(upstream, Executors.newFixedThreadPool(2))).apply {
            maxParallelDownloads = 2
            requirements = Requirements(Requirements.NETWORK)
            addListener(object : DownloadManager.Listener {
                override fun onInitialized(downloadManager: DownloadManager) {
                    refresh()
                    // Unfinished downloads from last time: get the service going again (allowed only
                    // while ReGx is in the foreground, so failures are ignored and retried next launch).
                    if (downloadManager.currentDownloads.isNotEmpty()) runCatching { DownloadService.start(context, ReGxDownloadService::class.java) }
                }
                override fun onDownloadChanged(downloadManager: DownloadManager, download: Download, finalException: Exception?) = refresh()
                override fun onDownloadRemoved(downloadManager: DownloadManager, download: Download) = refresh()
            })
        }
    }

    /** Starts the manager (on the main thread) and loads the list. */
    fun init() {
        manager
        refresh()
    }

    fun isDownloaded(t: Track) = _items.value[t.id]?.status == Status.DONE
    fun canDownload(t: Track) = t.source == Source.YOUTUBE && YouTubeParsing.videoId(t.streamUri) != null

    fun download(tracks: List<Track>) {
        tracks.filter { canDownload(it) && _items.value[it.id]?.status.let { s -> s == null || s == Status.FAILED } }.forEach { t ->
            val id = YouTubeParsing.videoId(t.streamUri)!!
            val request = DownloadRequest.Builder(t.id, Uri.parse(t.streamUri))
                .setCustomCacheKey(YouTubeParsing.cacheKey(id, smallest = false))
                .setData(TrackDto.json.encodeToString(TrackDto.serializer(), TrackDto.of(t)).toByteArray())
                .build()
            DownloadService.sendAddDownload(context, ReGxDownloadService::class.java, request, /* foreground = */ false)
        }
    }

    fun remove(t: Track) = DownloadService.sendRemoveDownload(context, ReGxDownloadService::class.java, t.id, false)

    fun removeAll() = DownloadService.sendRemoveAllDownloads(context, ReGxDownloadService::class.java, false)

    /** Space used by finished downloads, in bytes. */
    val usedBytes: Long get() = runCatching { cache.cacheSpace }.getOrDefault(0)

    private fun refresh() {
        val out = LinkedHashMap<String, Item>()
        runCatching {
            manager.downloadIndex.getDownloads().use { c ->
                while (c.moveToNext()) {
                    val d = c.download
                    val t = runCatching { TrackDto.json.decodeFromString(TrackDto.serializer(), String(d.request.data)).toTrack() }.getOrNull() ?: continue
                    out[t.id] = Item(t, d.status(), d.percentDownloaded.coerceAtLeast(0f), d.bytesDownloaded)
                }
            }
        }
        // Live progress for running downloads (the index only updates on state changes).
        manager.currentDownloads.forEach { d ->
            out[d.request.id]?.let { out[d.request.id] = it.copy(status = d.status(), percent = d.percentDownloaded.coerceAtLeast(0f), bytes = d.bytesDownloaded) }
        }
        _items.value = out
        if (out.values.any { it.status == Status.DOWNLOADING || it.status == Status.QUEUED }) startTicker() else { ticker?.cancel(); ticker = null }
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                delay(700)
                refresh()
            }
        }
    }

    private fun Download.status() = when (state) {
        Download.STATE_COMPLETED -> Status.DONE
        Download.STATE_FAILED -> Status.FAILED
        Download.STATE_DOWNLOADING -> Status.DOWNLOADING
        else -> Status.QUEUED
    }

    companion object {
        fun keyFor(spec: DataSpec): String =
            if (spec.uri.scheme == YouTubeParsing.SCHEME) YouTubeParsing.cacheKey(spec.uri.host ?: "", smallest = false)
            else spec.key ?: spec.uri.toString()
    }
}

/** Runs downloads in the background with a progress notification. */
class ReGxDownloadService : DownloadService(
    NOTIFICATION_ID, DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL, CHANNEL_ID, R.string.downloads_channel, 0,
) {
    private val helper by lazy { DownloadNotificationHelper(this, CHANNEL_ID) }

    override fun getDownloadManager(): DownloadManager = (application as ReGxApp).container.downloads.manager

    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(downloads: MutableList<Download>, notMetRequirements: Int): Notification {
        val n = downloads.count { it.state == Download.STATE_DOWNLOADING || it.state == Download.STATE_QUEUED }
        return helper.buildProgressNotification(this, R.drawable.ic_download, null, if (n > 1) "$n songs" else null, downloads, notMetRequirements)
    }

    private companion object {
        const val NOTIFICATION_ID = 7
        const val CHANNEL_ID = "downloads"
    }
}
