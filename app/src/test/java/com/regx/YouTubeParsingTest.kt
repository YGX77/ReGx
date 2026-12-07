package com.regx

import com.regx.source.youtube.NewPipeDownloader
import com.regx.source.youtube.YouTubeParsing
import com.regx.source.youtube.YouTubeParsing.AudioOption
import com.regx.source.youtube.YouTubeParsing.Thumb
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeParsingTest {
    @Test fun extractsVideoIds() {
        assertEquals("dQw4w9WgXcQ", YouTubeParsing.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("FGBhQbmPwH8", YouTubeParsing.videoId("https://music.youtube.com/watch?list=OLAK&v=FGBhQbmPwH8&index=2"))
        assertEquals("abc_DEF-123", YouTubeParsing.videoId("https://youtu.be/abc_DEF-123?t=4"))
        assertNull(YouTubeParsing.videoId("https://music.youtube.com/playlist?list=OLAK5uy"))
        assertNull(YouTubeParsing.videoId(null))
    }

    @Test fun cleansTopicChannels() {
        assertEquals("Daft Punk", YouTubeParsing.cleanArtist("Daft Punk - Topic"))
        assertEquals("Daft Punk", YouTubeParsing.cleanArtist("Daft Punk"))
    }

    @Test fun picksLargestThumbnailAndUpscales() {
        val url = YouTubeParsing.bestThumbnail(listOf(
            Thumb("https://lh3.googleusercontent.com/a=w60-h60-l90-rj", 60, 60),
            Thumb("https://lh3.googleusercontent.com/b=w120-h120-l90-rj", 120, 120),
        ))
        assertEquals("https://lh3.googleusercontent.com/b=w544-h544-l90-rj", url)
        assertEquals("https://i.ytimg.com/vi/x/hq.jpg", YouTubeParsing.bestThumbnail(listOf(Thumb("https://i.ytimg.com/vi/x/hq.jpg", -1, -1))))
        assertNull(YouTubeParsing.bestThumbnail(emptyList()))
    }

    @Test fun picksBestOriginalAudio() {
        val opus = AudioOption("https://g/opus", "audio/webm", 160_000, "ORIGINAL")
        val m4a = AudioOption("https://g/m4a", "audio/mp4", 128_000, "ORIGINAL")
        val dubbed = AudioOption("https://g/dub", "audio/webm", 256_000, "DUBBED")
        assertEquals(opus, YouTubeParsing.pickAudio(listOf(m4a, opus, dubbed)))
        // Same bitrate: prefer MP4.
        val m4a160 = m4a.copy(bitrate = 160_000)
        assertEquals(m4a160, YouTubeParsing.pickAudio(listOf(opus, m4a160)))
        // Only dubbed tracks: still play something.
        assertEquals(dubbed, YouTubeParsing.pickAudio(listOf(dubbed)))
        assertNull(YouTubeParsing.pickAudio(emptyList()))
    }

    @Test fun readsExpiry() {
        assertEquals(1_765_000_000_000L, YouTubeParsing.expiryMs("https://rr1.googlevideo.com/videoplayback?expire=1765000000&ei=x"))
        assertNull(YouTubeParsing.expiryMs("https://example.com/a"))
    }

    @Test fun readsIdsFromReGxUris() {
        assertEquals("FGBhQbmPwH8", YouTubeParsing.videoId("ytm://FGBhQbmPwH8"))
        assertEquals("FGBhQbmPwH8", YouTubeParsing.videoId("yt:FGBhQbmPwH8"))
    }

    @Test fun buildsMixUrls() {
        assertEquals("https://www.youtube.com/watch?v=abc123XYZ_-&list=RDAMVMabc123XYZ_-", YouTubeParsing.mixUrl("abc123XYZ_-"))
    }

    @Test fun resizesArtwork() {
        assertEquals("https://lh3.googleusercontent.com/x=w226-h226-l90-rj", YouTubeParsing.sized("https://lh3.googleusercontent.com/x=w544-h544-l90-rj", 226))
        assertEquals("https://i.ytimg.com/vi/abc/mqdefault.jpg", YouTubeParsing.sized("https://i.ytimg.com/vi/abc/hqdefault.jpg", 200))
        assertEquals("https://i.ytimg.com/vi/abc/maxresdefault.jpg", YouTubeParsing.sized("https://i.ytimg.com/vi/abc/hqdefault.jpg", 1200))
        assertEquals("https://example.com/a.png", YouTubeParsing.sized("https://example.com/a.png", 300))
        assertNull(YouTubeParsing.sized(null, 300))
    }

    @Test fun normalisesBitrates() {
        assertEquals(153_652, YouTubeParsing.bitrateOf(160, 153_652, 251))   // declared bit/s wins
        assertEquals(128_000, YouTubeParsing.bitrateOf(128, -1, 140))        // average is kbit/s
        assertEquals(50_000, YouTubeParsing.bitrateOf(-1, -1, 249))          // itag fallback
        assertEquals(0, YouTubeParsing.bitrateOf(-1, -1, 9999))
    }

    @Test fun dataSaverPicksSmallest() {
        val opus160 = AudioOption("https://g/251", "audio/webm", 160_000, null)
        val opus50 = AudioOption("https://g/249", "audio/webm", 50_000, null)
        val m4a48 = AudioOption("https://g/139", "audio/mp4", 48_000, null)
        assertEquals(m4a48, YouTubeParsing.pickAudio(listOf(opus160, opus50, m4a48), smallest = true))
        assertEquals(opus160, YouTubeParsing.pickAudio(listOf(opus160, opus50, m4a48), smallest = false))
    }

    @Test fun skipsOnlyMetadataCallsInAudioOnlyMode() {
        assertTrue(NewPipeDownloader.isSkippableInAudioOnly("https://www.youtube.com/youtubei/v1/next?prettyPrint=false"))
        assertTrue(NewPipeDownloader.isSkippableInAudioOnly("https://www.youtube.com/youtubei/v1/player?prettyPrint=false"))
        assertFalse(NewPipeDownloader.isSkippableInAudioOnly("https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false"))
        assertFalse(NewPipeDownloader.isSkippableInAudioOnly("https://www.youtube.com/youtubei/v1/visitor_id"))
        assertFalse(NewPipeDownloader.isSkippableInAudioOnly("https://www.youtube.com/youtubei/v1/search"))
    }

    @Test fun cacheKeysSeparateQualitiesAndDownloadsUseBest() {
        assertEquals("yt:abcdEFGH123", YouTubeParsing.cacheKey("abcdEFGH123", smallest = false))
        assertEquals("yt:abcdEFGH123:low", YouTubeParsing.cacheKey("abcdEFGH123", smallest = true))
        assertEquals("abcdEFGH123", YouTubeParsing.idFromCacheKey("yt:abcdEFGH123"))
        assertEquals("abcdEFGH123", YouTubeParsing.idFromCacheKey("yt:abcdEFGH123:low"))
        assertEquals(null, YouTubeParsing.idFromCacheKey("https://example.com/a.mp3"))
        assertEquals(null, YouTubeParsing.idFromCacheKey(null))
    }

    @Test fun recognisesVisitorIdCalls() {
        assertTrue(NewPipeDownloader.isVisitorIdCall("https://www.youtube.com/youtubei/v1/visitor_id?prettyPrint=false"))
        assertFalse(NewPipeDownloader.isVisitorIdCall("https://youtubei.googleapis.com/youtubei/v1/player"))
    }
}
