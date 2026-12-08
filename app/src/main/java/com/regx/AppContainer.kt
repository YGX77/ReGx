@file:OptIn(UnstableApi::class)

package com.regx

import android.app.Application
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.regx.data.LibraryRepository
import com.regx.data.SettingsRepository
import com.regx.data.db.ReGxDatabase
import com.regx.lyrics.LrcLibApi
import com.regx.data.AudioQuality
import com.regx.playback.PlayerConnection
import com.regx.playback.QueueStore
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.Cache
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/** Manual dependency container (no DI framework, like Pocket Browser). Process-scoped. */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** One shared client. Generic User-Agent; no user data is ever sent. */
    val http: OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(app.cacheDir, "http"), 20L * 1024 * 1024))
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain -> chain.proceed(chain.request().newBuilder().header("User-Agent", "ReGx/${BuildConfig.VERSION_NAME} (Android)").build()) }
        .build()

    private val mediaDatabase by lazy { StandaloneDatabaseProvider(app) }

    /** 512 MB LRU cache for streamed audio (keyed by video id, so it outlives YouTube's expiring URLs). */
    val mediaCache: SimpleCache by lazy {
        SimpleCache(File(app.cacheDir, "media"), LeastRecentlyUsedCacheEvictor(512L * 1024 * 1024), mediaDatabase)
    }

    /** Songs saved for offline listening. */
    val downloads by lazy { com.regx.playback.Downloads(app, mediaDatabase, http, { youtube }, appScope) }

    /** Music files on the phone. */
    val local = com.regx.source.local.LocalSource(app)

    val db = ReGxDatabase.build(app)
    val settings = SettingsRepository(app)
    /** YouTube Music via NewPipe Extractor (initialised on first use, warmed up at launch). */
    val youtube by lazy { com.regx.source.youtube.YouTubeMusic(http) }
    val lrclib = LrcLibApi(http)
    val library = LibraryRepository(db, lrclib)
    val player = PlayerConnection(app, appScope, library, { youtube }, settings, QueueStore(app.filesDir)) { downloads.isDownloaded(it) }
    /** The active look and saved themes (read before the first frame). */
    val customization = com.regx.customization.CustomizationRepository(app, appScope).also { it.loadBlocking() }
    /** Home recommendations (quick picks, trending), cached on disk. */
    val homeFeed = com.regx.data.HomeFeed({ youtube }, app.filesDir, appScope)

    /** Your YouTube Music account (sign-in, library, likes sync). */
    val account = com.regx.account.YouTubeAccount(http, app.filesDir, library, appScope)

    /**
     * An album, playlist or mix page. Albums found through YouTube Music's own API ("browse:…")
     * and, when signed in, playlists (so private ones and Liked Music open) go through InnerTube;
     * the rest through NewPipe, with the other as a fallback.
     */
    suspend fun collection(id: String): com.regx.model.AlbumDetail {
        val yt = com.regx.source.youtube.YouTubeParsing
        if (id.startsWith("local:")) return local.album(id)
        if (id.startsWith("browse:")) return account.innerTube.playlist(id.removePrefix("browse:"))
        val listId = yt.playlistId(id)
        if (listId != null && account.signedIn) {
            return runCatching { account.innerTube.playlist(listId) }.getOrElse { youtube.playlist(id) }
        }
        return try { youtube.playlist(id) } catch (e: Exception) {
            if (listId != null) account.innerTube.playlist(listId) else throw e
        }
    }

    /** Space used by caches that can be rebuilt: streamed audio, artwork and HTTP responses (not downloads). */
    fun cacheBytes(): Long =
        runCatching { mediaCache.cacheSpace }.getOrDefault(0) +
            runCatching { coil3.SingletonImageLoader.get(app).diskCache?.size ?: 0 }.getOrDefault(0) +
            runCatching { http.cache?.size() ?: 0 }.getOrDefault(0)

    /** Empties those caches (never downloads). The song that is playing keeps its cached audio. */
    suspend fun clearCache() = kotlinx.coroutines.withContext(Dispatchers.IO) {
        val playing = player.state.value.current?.streamUri?.let { com.regx.source.youtube.YouTubeParsing.videoId(it) }
        runCatching { mediaCache.keys.toList().filter { playing == null || !it.contains(playing) }.forEach(mediaCache::removeResource) }
        runCatching { coil3.SingletonImageLoader.get(app).diskCache?.clear() }
        runCatching { coil3.SingletonImageLoader.get(app).memoryCache?.clear() }
        runCatching { http.cache?.evictAll() }
        Unit
    }

    /** Like/unlike in ReGx, and on YouTube Music when signed in (YouTube songs only). */
    fun setLiked(track: com.regx.model.Track, liked: Boolean, onSyncFailed: () -> Unit = {}) {
        appScope.launch {
            library.setLiked(track, liked)
            if (!account.pushLike(track, liked)) onSyncFailed()
        }
    }

    init {
        // Warm up NewPipe off the main thread so the first tap doesn't pay for class loading.
        appScope.launch(Dispatchers.IO) { youtube }
        // Audio quality preference → stream choice.
        appScope.launch { settings.settings.map { it.audioQuality }.distinctUntilChanged().collect { youtube.preferSmallest = it == AudioQuality.DATA_SAVER } }
        // Pull library, home and likes from YouTube Music (no-op when signed out or synced recently).
        account.sync()
        downloads.init()
        // 0.9 redesign: switch this install to the Cinema look once (layout choices kept; the old
        // look stays available as the "ReGx Classic" preset).
        appScope.launch {
            if (!settings.settings.first().cinemaApplied) {
                customization.update { cfg ->
                    val d = com.regx.customization.ThemeConfig()
                    cfg.withLookOf(d).copy(
                        miniPlayer = cfg.miniPlayer.copy(
                            layout = d.miniPlayer.layout, showPrevious = true, showLike = false, color = d.miniPlayer.color,
                            height = d.miniPlayer.height, margin = d.miniPlayer.margin, cornerRadius = d.miniPlayer.cornerRadius, artSize = d.miniPlayer.artSize,
                        ),
                        navigation = cfg.navigation.copy(labels = d.navigation.labels, indicator = d.navigation.indicator, background = d.navigation.background),
                    )
                }
                settings.setCinemaApplied(true)
            }
        }
        appScope.launch { settings.settings.map { it.wifiOnlyDownloads }.distinctUntilChanged().collect { downloads.setWifiOnly(it) } }
    }
}
