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

    /** 512 MB LRU cache for streamed audio (keyed by video id, so it outlives YouTube's expiring URLs). */
    val mediaCache: SimpleCache by lazy {
        SimpleCache(File(app.cacheDir, "media"), LeastRecentlyUsedCacheEvictor(512L * 1024 * 1024), StandaloneDatabaseProvider(app))
    }

    val db = ReGxDatabase.build(app)
    val settings = SettingsRepository(app)
    /** YouTube Music via NewPipe Extractor (initialised on first use, warmed up at launch). */
    val youtube by lazy { com.regx.source.youtube.YouTubeMusic(http) }
    val lrclib = LrcLibApi(http)
    val library = LibraryRepository(db, lrclib)
    val player = PlayerConnection(app, appScope, library, { youtube }, settings, QueueStore(app.filesDir))
    /** The active look and saved themes (read before the first frame). */
    val customization = com.regx.customization.CustomizationRepository(app, appScope).also { it.loadBlocking() }
    /** Home recommendations (quick picks, trending), cached on disk. */
    val homeFeed = com.regx.data.HomeFeed({ youtube }, app.filesDir, appScope)

    init {
        // Warm up NewPipe off the main thread so the first tap doesn't pay for class loading.
        appScope.launch(Dispatchers.IO) { youtube }
        // Audio quality preference → stream choice.
        appScope.launch { settings.settings.map { it.audioQuality }.distinctUntilChanged().collect { youtube.preferSmallest = it == AudioQuality.DATA_SAVER } }
    }
}
