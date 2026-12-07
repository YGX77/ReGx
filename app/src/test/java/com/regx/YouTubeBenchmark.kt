package com.regx

import com.regx.source.youtube.NewPipeDownloader
import com.regx.source.youtube.YouTubeMusic
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.util.Locale

/**
 * Times the YouTube path from this PC (REGX_LIVE=1 only): search, stream resolving (cold and warm)
 * and time to first audio byte, and lists every HTTP request NewPipe makes while resolving.
 */
class YouTubeBenchmark {
    private val log = mutableListOf<String>()
    private val counting = Interceptor { chain ->
        val t0 = System.nanoTime()
        val r = chain.proceed(chain.request())
        val u = chain.request().url
        log += "  ${chain.request().method} ${u.host}${u.encodedPath.take(48)} -> ${r.code} in ${(System.nanoTime() - t0) / 1_000_000} ms"
        r
    }

    private fun ms(t0: Long) = (System.nanoTime() - t0) / 1_000_000

    @Test fun benchmark() = runBlocking {
        assumeTrue(System.getenv("REGX_LIVE") == "1")
        val client = OkHttpClient.Builder().addInterceptor(counting).build()
        val yt = YouTubeMusic(client)
        // Re-init NewPipe with the counting client so its own requests are logged too.
        NewPipe.init(NewPipeDownloader(client), Localization.fromLocale(Locale.US), ContentCountry("US"))

        var t = System.nanoTime()
        val songs = yt.searchSongs("lena chamamyan")
        println("search songs: ${ms(t)} ms (${songs.size} results)")
        t = System.nanoTime()
        yt.searchSongs("daft punk")
        println("search songs (warm): ${ms(t)} ms")

        // Mix (radio) for the first song.
        t = System.nanoTime()
        val mix = yt.mix(songs.first().streamUri.removePrefix("ytm://"), max = 30)
        println("mix: ${ms(t)} ms, ${mix.size} tracks: " + mix.take(4).map { it.title + " — " + it.artist })
        val ids = (songs.take(3) + yt.searchSongs("top hits 2026").take(3)).map { it.streamUri.removePrefix("ytm://") }
        log.clear()
        ids.forEachIndexed { i, id ->
            log.clear()
            val t0 = System.nanoTime()
            val res = yt.resolve(id, forceRefresh = true)
            val url = res.url
            val resolveMs = ms(t0)
            val reqs = log.toList()
            val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else NewPipeDownloader.USER_AGENT
            val t1 = System.nanoTime()
            val req = Request.Builder().url("$url&rn=0&range=0-65535").post(byteArrayOf(0x78, 0).toRequestBody()).header("User-Agent", ua).build()
            val code: Int
            var firstByte = -1L
            OkHttpClient().newCall(req).execute().use { r ->
                code = r.code
                val s = r.body.byteStream()
                s.read()
                firstByte = ms(t1)
                s.readBytes()
            }
            val itag = Regex("[?&]itag=(\\d+)").find(url)?.groupValues?.get(1)
            println("#$i ${if (i == 0) "COLD" else "warm"} resolve=$resolveMs ms via ${res.how}, firstByte=$firstByte ms (HTTP $code, itag=$itag, ${res.bitrate / 1000} kbps ${res.mime}), ${reqs.size} network requests:")
            reqs.forEach(::println)
        }

        // Statistics over more songs: cold = first resolve in a fresh client (pays for NewPipe's
        // setup and the visitor ID), warm = every later resolve, first byte = audio request.
        val more = (yt.searchSongs("classic rock hits").take(8) + yt.searchSongs("arabic pop").take(8)).map { it.streamUri.removePrefix("ytm://") }.distinct()
        val warm = mutableListOf<Long>(); val bytes = mutableListOf<Long>()
        more.forEach { id ->
            val t0 = System.nanoTime()
            val res = runCatching { yt.resolve(id, forceRefresh = true) }.getOrNull() ?: return@forEach
            warm += ms(t0)
            val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(res.url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else NewPipeDownloader.USER_AGENT
            val t1 = System.nanoTime()
            OkHttpClient().newCall(Request.Builder().url("${res.url}&rn=0&range=0-65535").post(byteArrayOf(0x78, 0).toRequestBody()).header("User-Agent", ua).build()).execute().use { r ->
                r.body.byteStream().read(); bytes += ms(t1)
            }
        }
        fun stats(l: List<Long>): String { val v = l.sorted(); return "n=${v.size} min=${v.first()} median=${v[v.size / 2]} p90=${v[(v.size * 9 / 10).coerceAtMost(v.size - 1)]} max=${v.last()} ms" }
        println("SUMMARY warm resolve: ${stats(warm)}")
        println("SUMMARY first audio byte: ${stats(bytes)}")

        // A tap, the prefetcher and the player asking at once must share one request.
        log.clear()
        val id = ids.last()
        yt.invalidate(id)
        val threads = (1..3).map { Thread { yt.resolve(id) } }
        val t2 = System.nanoTime()
        threads.forEach(Thread::start); threads.forEach(Thread::join)
        val players = log.count { it.contains("/player") }
        println("3 concurrent resolves of one song: ${ms(t2)} ms, $players player request(s)")
        org.junit.Assert.assertEquals(1, players)
    }
}
