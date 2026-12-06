@file:OptIn(UnstableApi::class)

package com.regx.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.regx.MainActivity
import com.regx.ReGxApp

/**
 * Background playback: ExoPlayer inside a MediaSessionService, so playback keeps going with the
 * screen off and the system shows the media notification / lock-screen controls.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val container = (application as ReGxApp).container
        val network = DefaultDataSource.Factory(this, OkHttpDataSource.Factory(container.http))
        // Archive streams go through the disk cache so replays don't download again; phone files don't.
        val cached = CacheDataSource.Factory()
            .setCache(container.mediaCache)
            .setUpstreamDataSourceFactory(network)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        // YouTube: resolve "ytm://id" at play time, then cache under "yt:id" (URLs expire, the audio doesn't).
        val ytClient = okhttp3.OkHttpClient.Builder().connectionPool(container.http.connectionPool).build()
        val youtube = ResolvingDataSource.Factory(
            CacheDataSource.Factory()
                .setCache(container.mediaCache)
                .setUpstreamDataSourceFactory(YouTubeDataSource.Factory(ytClient) { container.youtube })
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR),
            YouTubeResolver { container.youtube },
        )
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setMediaSourceFactory(DefaultMediaSourceFactory(RoutingDataSource.Factory(cached, network, youtube)))
            .build()

        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).setAction(MainActivity.ACTION_OPEN_PLAYER).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        session = MediaSession.Builder(this, player)
            .setSessionActivity(open)
            .setCallback(object : MediaSession.Callback {
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> = Futures.immediateFuture(
                    mediaItems.map { item ->
                        val uri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri
                        if (uri != null && item.localConfiguration == null) item.buildUpon().setUri(uri).build() else item
                    }.toMutableList()
                )
            })
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

/** Sends ytm:// to [youtube], http(s) through [cached], and everything else (content://, file://) straight to [direct]. */
private class RoutingDataSource(private val cached: DataSource, private val direct: DataSource, private val youtube: DataSource) : DataSource {
    private var active: DataSource? = null

    override fun addTransferListener(transferListener: TransferListener) {
        cached.addTransferListener(transferListener)
        direct.addTransferListener(transferListener)
        youtube.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val ds = when (dataSpec.uri.scheme) {
            "ytm" -> youtube
            "http", "https" -> cached
            else -> direct
        }
        active = ds
        return ds.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int = active!!.read(buffer, offset, length)
    override fun getUri(): Uri? = active?.uri
    override fun getResponseHeaders(): Map<String, List<String>> = active?.responseHeaders ?: emptyMap()
    override fun close() { try { active?.close() } finally { active = null } }

    class Factory(
        private val cached: CacheDataSource.Factory,
        private val direct: DataSource.Factory,
        private val youtube: DataSource.Factory,
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource = RoutingDataSource(cached.createDataSource(), direct.createDataSource(), youtube.createDataSource())
    }
}
