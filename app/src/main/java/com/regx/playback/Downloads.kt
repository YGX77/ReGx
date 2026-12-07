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

    private val _waitingForNetwork = MutableStateFlow(false)
    /** True while downloads are queued but their network rule (e.g. Wi-Fi only) isn't met. */
    val waitingForNetwork: StateFlow<Boolean> = _waitingForNetwork.asStateFlow()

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
                override fun onRequirementsStateChanged(downloadManager: DownloadManager, requirements: Requirements, notMetRequirements: Int) = refresh()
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

    /** Downloads wait for Wi-Fi (an unmetered network) when [on]. */
    fun setWifiOnly(on: Boolean) {
        manager.requirements = Requirements(if (on) Requirements.NETWORK_UNMETERED else Requirements.NETWORK)
    }

    /**
     * Copies a downloaded song to the phone's Music/ReGx folder as a normal audio file (M4A or
     * WebM/Opus, whichever YouTube served), so other apps can play it. Returns the file name.
     */
    suspend fun saveAsFile(t: Track): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val id = YouTubeParsing.videoId(t.streamUri) ?: throw java.io.IOException("Not a YouTube song")
        val key = YouTubeParsing.cacheKey(id, smallest = false)
        val source = CacheDataSource.Factory().setCache(cache).setCacheKeyFactory(cacheKeys)
            .setUpstreamDataSourceFactory(null) // cache only: fails if the song isn't fully downloaded
            .setCacheWriteDataSinkFactory(null)
            .createDataSource()
        val spec = DataSpec.Builder().setUri(t.streamUri).setKey(key).build()
        val resolver = context.contentResolver
        val buf = ByteArray(64 * 1024)
        source.open(spec)
        try {
            var n = source.read(buf, 0, buf.size)
            if (n <= 0) throw java.io.IOException("This song isn't downloaded yet")
            // Container from the first bytes: Matroska/WebM starts with 1A 45 DF A3, MP4 has "ftyp" at 4.
            val webm = n >= 4 && buf[0] == 0x1A.toByte() && buf[1] == 0x45.toByte() && buf[2] == 0xDF.toByte() && buf[3] == 0xA3.toByte()
            val ext = if (webm) "webm" else "m4a"
            val mime = if (webm) "audio/webm" else "audio/mp4"
            val name = "${t.artist} - ${t.title}".replace(Regex("""[\\/:*?"<>|]"""), "_").take(120) + ".$ext"
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, name)
                put(android.provider.MediaStore.Audio.Media.MIME_TYPE, mime)
                put(android.provider.MediaStore.Audio.Media.RELATIVE_PATH, "Music/ReGx")
                put(android.provider.MediaStore.Audio.Media.TITLE, t.title)
                put(android.provider.MediaStore.Audio.Media.ARTIST, t.artist)
                t.album?.let { put(android.provider.MediaStore.Audio.Media.ALBUM, it) }
                put(android.provider.MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(android.provider.MediaStore.Audio.Media.getContentUri(android.provider.MediaStore.VOLUME_EXTERNAL_PRIMARY), values)
                ?: throw java.io.IOException("Couldn't create the file")
            try {
                resolver.openOutputStream(uri)!!.use { out ->
                    while (n > 0) { out.write(buf, 0, n); n = source.read(buf, 0, buf.size) }
                }
                resolver.update(uri, android.content.ContentValues().apply { put(android.provider.MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            name
        } finally {
            source.close()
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
        _waitingForNetwork.value = manager.notMetRequirements != 0 && out.values.any { it.status == Status.QUEUED }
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
