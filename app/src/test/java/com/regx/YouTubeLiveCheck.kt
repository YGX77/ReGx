package com.regx

import com.regx.source.youtube.NewPipeDownloader
import com.regx.source.youtube.YouTubeMusic
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper

/**
 * Talks to the real YouTube. Skipped unless REGX_LIVE=1, so normal test runs stay offline.
 * Mirrors what the app does: search → resolve audio → fetch bytes like YouTubeDataSource.
 */
class YouTubeLiveCheck {
    @Test fun searchResolveAndFetch() = runBlocking {
        assumeTrue(System.getenv("REGX_LIVE") == "1")
        val client = OkHttpClient()
        val yt = YouTubeMusic(client)

        val songs = yt.searchSongs("daft punk one more time")
        println("songs: " + songs.take(3).map { "${it.title} — ${it.artist} (${it.durationMs / 1000}s) ${it.artworkUri}" })
        assertTrue(songs.isNotEmpty())

        val albums = yt.searchAlbums("daft punk discovery")
        println("albums: " + albums.take(3).map { "${it.title} — ${it.artist} ${it.id}" })
        assertTrue(albums.isNotEmpty())
        val album = yt.playlist(albums.first().id)
        println("album tracks: ${album.tracks.size} first=${album.tracks.firstOrNull()?.title}")
        assertTrue(album.tracks.isNotEmpty())

        val id = songs.first().streamUri.removePrefix("ytm://")
        val url = yt.resolveAudioUrl(id)
        println("audio url host: " + url.substringAfter("://").substringBefore('/') + " web=" + YoutubeParsingHelper.isWebStreamingUrl(url) + " visionOs=" + YoutubeParsingHelper.isVisionOsStreamingUrl(url))

        val ua = if (YoutubeParsingHelper.isVisionOsStreamingUrl(url)) YoutubeParsingHelper.getVisionOsUserAgent(null) else NewPipeDownloader.USER_AGENT
        val req = Request.Builder().url("$url&rn=0&range=0-65535")
            .post(byteArrayOf(0x78, 0).toRequestBody())
            .header("User-Agent", ua).header("Accept-Encoding", "identity").build()
        client.newCall(req).execute().use { r ->
            val bytes = r.body.bytes()
            println("fetch: HTTP ${r.code}, ${bytes.size} bytes, type=${r.header("Content-Type")}")
            assertEquals(200, r.code)
            assertEquals(65536, bytes.size)
        }

        println("kiosks: " + org.schabi.newpipe.extractor.ServiceList.YouTube.kioskList.availableKiosks)
        val trending = runCatching { yt.trending() }
        println("trending: " + trending.map { l -> l.take(3).map { it.title } }.getOrElse { "failed: $it" })
    }
}
