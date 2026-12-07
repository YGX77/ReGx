@file:OptIn(UnstableApi::class)

package com.regx.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaLibraryService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.regx.MainActivity
import kotlinx.coroutines.launch
import com.regx.ReGxApp
import com.regx.source.youtube.YouTubeParsing

/**
 * Background playback: ExoPlayer inside a MediaLibraryService, so playback keeps going with the
 * screen off, the system shows the media notification / lock-screen controls, and Android Auto can
 * browse the library ([LibraryBrowser]). Also keeps the home-screen widget up to date.
 *
 * Data path for a track ("ytm://<videoId>"): downloads ([Downloads.cache], read-only) → streaming
 * [CacheDataSource] (key "yt:<id>", so cached audio survives URL expiry) → [YouTubeDataSource],
 * which resolves the real googlevideo URL only if neither cache has the bytes. Phone files
 * (content://) go straight to the platform data source. [Prefetcher] warms the next tracks.
 * [PlaybackTimer] records the timings.
 */
class PlaybackService : MediaLibraryService() {
    private var session: MediaLibraryService.MediaLibrarySession? = null
    private var widget: PlayerWidgetUpdater? = null
    private var prefetcher: Prefetcher? = null
    private var crossfader: Crossfader? = null
    private var effects: AudioEffects? = null
    private var settingsJob: kotlinx.coroutines.Job? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as ReGxApp).container
        val ytClient = okhttp3.OkHttpClient.Builder().connectionPool(container.http.connectionPool).build()
        // Streaming cache: key by quality ("yt:<id>" or "yt:<id>:low"), computed from the id so it
        // never depends on a URL that expires.
        val streamKeys = CacheKeyFactory { spec ->
            if (spec.uri.scheme == YouTubeParsing.SCHEME) container.youtube.cacheKey(spec.uri.host ?: "") else spec.key ?: spec.uri.toString()
        }
        fun ytCache(reportTimings: Boolean) = CacheDataSource.Factory()
            .setCache(container.mediaCache)
            .setCacheKeyFactory(streamKeys)
            .setUpstreamDataSourceFactory(YouTubeDataSource.Factory(ytClient, { container.youtube }, reportTimings))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        // Downloads first (read-only), then the streaming cache, then YouTube.
        fun youtube(reportTimings: Boolean) = CacheDataSource.Factory()
            .setCache(container.downloads.cache)
            .setCacheKeyFactory(container.downloads.cacheKeys)
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(ytCache(reportTimings))
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val other = DefaultDataSource.Factory(this, OkHttpDataSource.Factory(container.http))
        fun sources(reportTimings: Boolean) = DefaultMediaSourceFactory(RoutingDataSource.Factory(youtube(reportTimings), other))
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 6))

        // Audio-only streams are small: start as soon as ~1 s is buffered (default 2.5 s), and read
        // up to 5 minutes ahead (~6 MB at 160 kbps). The player reads the rest of the current song
        // early and then starts buffering the next queue item before this one ends, so songs run
        // into each other without a pause.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 300_000, 1_000, 2_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()
        val mediaSources = sources(reportTimings = true)

        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSources)
            .build()

        player.addListener(TimingListener(player))
        // The crossfade helper's loads must not show up as playback timings.
        val fader = Crossfader(this, player, sources(reportTimings = false)).also { crossfader = it }
        val fx = AudioEffects(player).also { effects = it }
        settingsJob = container.appScope.launch {
            container.settings.settings.collect { s ->
                fader.setSeconds(s.crossfadeSec)
                fx.apply(s)
            }
        }
        prefetcher = Prefetcher(player, { container.youtube }, ytCache(reportTimings = false), container.downloads).also(player::addListener)

        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PLAYER).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaLibraryService.MediaLibrarySession.Builder(this, player, LibraryBrowser(container, container.appScope))
            .setSessionActivity(open)
            .build()
        widget = PlayerWidgetUpdater(this, player).also(player::addListener)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibraryService.MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        settingsJob?.cancel()
        widget?.release()
        crossfader?.release()
        effects?.release()
        prefetcher?.release()
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }

    /** Feeds [PlaybackTimer] from the player itself (no controller round-trip). */
    private class TimingListener(private val player: Player) : Player.Listener {
        private fun key() = player.currentMediaItem?.let { YouTubeParsing.videoId(it.mediaId) ?: it.mediaId }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val item = mediaItem ?: return
            PlaybackTimer.started(YouTubeParsing.videoId(item.mediaId) ?: item.mediaId, item.mediaMetadata.title?.toString() ?: "")
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) key()?.let(PlaybackTimer::ready)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) key()?.let(PlaybackTimer::playing)
        }
    }
}

/** Sends ytm:// to [youtube]; anything else (phone files) to [other]. */
private class RoutingDataSource(private val youtube: DataSource, private val other: DataSource) : DataSource {
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        youtube.addTransferListener(transferListener)
        other.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val ds = if (dataSpec.uri.scheme == YouTubeParsing.SCHEME) youtube else other
        active = ds
        return ds.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = active!!.read(buffer, offset, length)
    override fun getUri(): Uri? = active?.uri
    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders ?: emptyMap()
    override fun close() { try { active?.close() } finally { active = null } }

    class Factory(private val youtube: DataSource.Factory, private val other: DataSource.Factory) : DataSource.Factory {
        override fun createDataSource(): DataSource = RoutingDataSource(youtube.createDataSource(), other.createDataSource())
    }
}
