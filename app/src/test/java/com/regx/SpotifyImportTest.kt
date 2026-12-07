package com.regx

import com.regx.model.Source
import com.regx.model.Track
import com.regx.source.spotify.SpotifyLinks
import com.regx.source.spotify.SpotifyReader
import com.regx.source.spotify.SpotifyTrack
import com.regx.source.spotify.TrackMatcher
import com.regx.source.youtube.YouTubeMusic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Locale

class SpotifyImportTest {
    @Test fun parsesLinks() {
        assertEquals("playlist" to "37i9dQZF1DXcBWIGoYBM5M", SpotifyLinks.parse("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=abc123"))
        assertEquals("playlist" to "37i9dQZF1DXcBWIGoYBM5M", SpotifyLinks.parse("Check this out https://open.spotify.com/intl-fr/playlist/37i9dQZF1DXcBWIGoYBM5M"))
        assertEquals("album" to "2noRn2Aes5aoNVsU6iWThc", SpotifyLinks.parse("spotify:album:2noRn2Aes5aoNVsU6iWThc"))
        assertNull(SpotifyLinks.parse("https://open.spotify.com/track/3sK8wGT43QFpWrvNQsrQya"))
        assertNull(SpotifyLinks.parse("https://music.youtube.com/playlist?list=PL123"))
    }

    @Test fun readsTheEmbedPage() {
        val html = """<html><script id="__NEXT_DATA__" type="application/json">{"props":{"pageProps":{"state":{"data":{"entity":{
            "type":"playlist","name":"Road trip","subtitle":"Sam","coverArt":{"sources":[{"url":"https://i.scdn.co/a"},{"url":"https://i.scdn.co/b"}]},
            "trackList":[{"title":"One More Time","subtitle":"Daft Punk","duration":320357},{"title":"Get Lucky","subtitle":"Daft Punk, Pharrell Williams","duration":248413}]
        }}}}}}</script></html>"""
        val l = SpotifyLinks.parseEmbed(html)!!
        assertEquals("Road trip", l.name)
        assertEquals("https://i.scdn.co/b", l.cover)
        assertEquals(2, l.tracks.size)
        assertEquals(listOf("Daft Punk", "Pharrell Williams"), l.tracks[1].artists)
        assertEquals(248_413L, l.tracks[1].durationMs)
    }

    private fun yt(title: String, artist: String, sec: Int) = Track("yt:$title", Source.YOUTUBE, title, artist, null, null, sec * 1000L, "ytm://x", null)

    @Test fun matchesTheSameRecordingAndRejectsOtherVersions() {
        val sp = SpotifyTrack("Get Lucky (feat. Pharrell Williams and Nile Rodgers) - Radio Edit", listOf("Daft Punk", "Pharrell Williams"), 248_000)
        val right = yt("Get Lucky (Radio Edit - feat. Pharrell Williams and Nile Rodgers)", "Daft Punk", 248)
        val live = yt("Get Lucky (Live)", "Daft Punk", 300)
        val other = yt("Lucky", "Britney Spears", 205)
        assertEquals(right, TrackMatcher.best(sp, listOf(other, live, right)))
        assertNull(TrackMatcher.best(sp, listOf(other)))
        assertEquals("Get Lucky", TrackMatcher.core("Get Lucky (feat. Pharrell Williams) - 2013 Remaster"))
    }

    /** Imports a real playlist and matches its first songs on YouTube Music (REGX_LIVE=1 only). */
    @Test fun liveImport() = runBlocking {
        assumeTrue(System.getenv("REGX_LIVE") == "1")
        val client = OkHttpClient()
        val list = SpotifyReader(client).load("https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M")
        println("${list.name} by ${list.owner}: ${list.tracks.size} songs, cover=${list.cover != null}")
        val yt = YouTubeMusic(client, Locale.US)
        val sample = list.tracks.take(15)
        val gate = Semaphore(4)
        val t0 = System.nanoTime()
        val found = sample.map { t -> async(Dispatchers.IO) { gate.withPermit { TrackMatcher.best(t, runCatching { yt.searchSongs(TrackMatcher.query(t)) }.getOrDefault(emptyList())) } } }.awaitAll()
        sample.zip(found).forEach { (s, m) -> println("  ${s.title} — ${s.artists.joinToString()}  →  ${m?.let { "${it.title} — ${it.artist}" } ?: "NO MATCH"}") }
        val rate = found.count { it != null } / sample.size.toDouble()
        println("matched ${found.count { it != null }}/${sample.size} in ${(System.nanoTime() - t0) / 1_000_000} ms")
        assertTrue(rate >= 0.7)
    }
}
