package com.regx

import com.regx.source.youtube.InnerTube
import com.regx.source.youtube.InnerTubeParser
import com.regx.source.youtube.InnerTubeParser.Kind
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** InnerTube parsing on trimmed-down copies of real YouTube Music answers (offline). */
class InnerTubeParserTest {
    private fun run(text: String, pageType: String? = null) = buildString {
        append("""{"text":"$text"""")
        if (pageType != null) append(""","navigationEndpoint":{"browseEndpoint":{"browseId":"B_$text","browseEndpointContextSupportedConfigs":{"browseEndpointContextMusicConfig":{"pageType":"$pageType"}}}}""")
        append("}")
    }

    private val songRow = """
        {"musicResponsiveListItemRenderer":{
          "thumbnail":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://lh3.googleusercontent.com/x=w60-h60","width":60,"height":60},{"url":"https://lh3.googleusercontent.com/x=w120-h120","width":120,"height":120}]}}},
          "flexColumns":[
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"One More Time","navigationEndpoint":{"watchEndpoint":{"videoId":"FGBhQbmPwH8"}}}]}}},
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[${run("Daft Punk", "MUSIC_PAGE_TYPE_ARTIST")}]}}},
            {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[${run("Discovery", "MUSIC_PAGE_TYPE_ALBUM")}]}}}
          ],
          "fixedColumns":[{"musicResponsiveListItemFixedColumnRenderer":{"text":{"runs":[{"text":"5:21"}]}}}],
          "playlistItemData":{"videoId":"FGBhQbmPwH8"}
        }}
    """

    private val albumCard = """
        {"musicTwoRowItemRenderer":{
          "title":{"runs":[{"text":"Discovery"}]},
          "subtitle":{"runs":[{"text":"Album"},{"text":" • "},${run("Daft Punk", "MUSIC_PAGE_TYPE_ARTIST")},{"text":" • "},{"text":"2001"}]},
          "navigationEndpoint":{"browseEndpoint":{"browseId":"MPREb_abc","browseEndpointContextSupportedConfigs":{"browseEndpointContextMusicConfig":{"pageType":"MUSIC_PAGE_TYPE_ALBUM"}}}},
          "thumbnailRenderer":{"musicThumbnailRenderer":{"thumbnail":{"thumbnails":[{"url":"https://lh3.googleusercontent.com/y=w226-h226"}]}}},
          "thumbnailOverlay":{"musicItemThumbnailOverlayRenderer":{"content":{"musicPlayButtonRenderer":{"playNavigationEndpoint":{"watchPlaylistEndpoint":{"playlistId":"OLAK5uy_disc"}}}}}}
        }}
    """

    private val playlistCard = """
        {"musicTwoRowItemRenderer":{
          "title":{"runs":[{"text":"Chill Mix"}]},
          "subtitle":{"runs":[{"text":"Playlist"},{"text":" • "},{"text":"YouTube Music"},{"text":" • "},{"text":"2026"}]},
          "navigationEndpoint":{"browseEndpoint":{"browseId":"VLPLchill","browseEndpointContextSupportedConfigs":{"browseEndpointContextMusicConfig":{"pageType":"MUSIC_PAGE_TYPE_PLAYLIST"}}}}
        }}
    """

    private val home = Json.parseToJsonElement("""
        {"contents":{"singleColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{
          "contents":[
            {"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Quick picks"}]}}},"contents":[$songRow]}},
            {"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Albums for you"}]}}},"contents":[$albumCard,$playlistCard]}}
          ],
          "continuations":[{"nextContinuationData":{"continuation":"TOKEN123"}}]
        }}}}]}}}
    """)

    @Test fun parsesSongRows() {
        val song = InnerTubeParser.items(Json.parseToJsonElement(songRow)).single()
        assertEquals(Kind.SONG, song.kind)
        assertEquals("FGBhQbmPwH8", song.videoId)
        assertEquals("Daft Punk", song.artist)
        assertEquals("Discovery", song.album)
        assertEquals(321_000L, song.durationMs)
        val t = song.toTrack()!!
        assertEquals("yt:FGBhQbmPwH8", t.id)
        assertEquals("ytm://FGBhQbmPwH8", t.streamUri)
        assertEquals("browse:B_Discovery", t.albumId)
        assertTrue(t.artworkUri!!.endsWith("=w544-h544"))
    }

    @Test fun parsesAlbumAndPlaylistCards() {
        val (album, playlist) = InnerTubeParser.items(Json.parseToJsonElement("[$albumCard,$playlistCard]"))
        assertEquals(Kind.ALBUM, album.kind)
        assertEquals("Daft Punk", album.artist)
        assertEquals("https://www.youtube.com/playlist?list=OLAK5uy_disc", album.toAlbum()!!.id)
        assertNull(album.toTrack())
        assertEquals(Kind.PLAYLIST, playlist.kind)
        assertEquals("YouTube Music", playlist.artist) // the year is not an artist
        assertEquals("https://www.youtube.com/playlist?list=PLchill", playlist.toAlbum()!!.id)
    }

    @Test fun parsesShelvesAndContinuation() {
        val shelves = InnerTubeParser.shelves(home)
        assertEquals(listOf("Quick picks", "Albums for you"), shelves.map { it.title })
        assertEquals(listOf(1, 2), shelves.map { it.items.size })
        assertEquals("TOKEN123", InnerTubeParser.continuationToken(home))
    }

    @Test fun parsesDurations() {
        assertEquals(65_000L, InnerTubeParser.parseDuration("1:05"))
        assertEquals(3_723_000L, InnerTubeParser.parseDuration("1:02:03"))
        assertEquals(0L, InnerTubeParser.parseDuration("1.2M views"))
    }

    @Test fun signsRequestsLikeTheWebsite() {
        // sha1("1700000000 abc https://music.youtube.com")
        val h = InnerTube.sapisidHash("abc", 1700000000)
        assertTrue(h.matches(Regex("SAPISIDHASH 1700000000_[0-9a-f]{40}")))
        assertEquals(h, InnerTube.sapisidHash("abc", 1700000000))
        assertEquals("xyz/AB", InnerTube.sapisid("a=1; SAPISID=xyz/AB; b=2"))
        assertEquals("q", InnerTube.sapisid("__Secure-3PAPISID=q"))
        assertNull(InnerTube.sapisid("HSID=1"))
        assertNull(InnerTube.sapisid(null))
    }
}
