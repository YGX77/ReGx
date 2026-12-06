package com.regx

import com.regx.model.Source
import com.regx.source.archive.ArchiveParser
import com.regx.source.archive.ArchiveParser.Quality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveParserTest {
    private fun res(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun parsesSearchDocsWithLooseTypes() {
        val albums = ArchiveParser.parseSearch(res("search_sample.json"))
        assertEquals(2, albums.size)
        assertEquals("Internet Archive", albums[0].artist) // no creator
        assertEquals("Grateful Dead", albums[1].artist)    // creator given as an array
        assertEquals("1972", albums[1].year)               // year given as a number
        assertEquals(26851L, albums[1].downloads)
        assertEquals("https://archive.org/services/img/DarkStar_1972", albums[1].artworkUri)
        assertTrue(albums.all { it.source == Source.ARCHIVE })
    }

    @Test fun picksOneFilePerTrackPreferringMp3() {
        val d = ArchiveParser.parseMetadata("gd1977-05-08.sample", res("metadata_sample.json"), Quality.MP3)
        assertEquals(listOf("Tuning", "Minglewood Blues", "Scarlet Begonias>"), d.tracks.map { it.title })
        assertEquals(listOf(1, 2, 3), d.tracks.map { it.trackNumber })
        assertTrue(d.tracks[0].streamUri.endsWith("/gd77d1t01.mp3"))
        assertTrue(d.tracks[1].streamUri.endsWith("/gd77d1t02.mp3"))
        assertEquals("Grateful Dead", d.album.artist)
        assertEquals("1977", d.album.year)
        assertEquals(3, d.album.trackCount)
        assertEquals("Set 1 Soundboard & more", d.description)
    }

    @Test fun losslessPrefersFlacAndFallsBackToMp3() {
        val d = ArchiveParser.parseMetadata("gd1977-05-08.sample", res("metadata_sample.json"), Quality.LOSSLESS)
        assertTrue(d.tracks[0].streamUri.endsWith(".flac"))
        assertTrue(d.tracks[2].streamUri.endsWith(".mp3")) // only an MP3 exists for this one
    }

    @Test fun encodesSpacesAndKeepsFolders() {
        val d = ArchiveParser.parseMetadata("gd1977-05-08.sample", res("metadata_sample.json"))
        assertEquals("https://archive.org/download/gd1977-05-08.sample/disc%202/gd77%20d2t01.mp3", d.tracks[2].streamUri)
        assertEquals("a%C3%A9b%26c/d", ArchiveParser.encodePath("aéb&c/d"))
    }

    @Test fun parsesLengthsInEveryFormat() {
        assertEquals(323_810L, ArchiveParser.parseLengthMs("323.81"))
        assertEquals(323_000L, ArchiveParser.parseLengthMs("05:23"))
        assertEquals(3_723_000L, ArchiveParser.parseLengthMs("1:02:03"))
        assertEquals(0L, ArchiveParser.parseLengthMs(null))
        assertEquals(0L, ArchiveParser.parseLengthMs("n/a"))
        assertEquals(1_062_000L + 3_000L, ArchiveParser.parseLengthMs("0:17:45"))
    }

    @Test fun parsesTrackNumbers() {
        assertEquals(1, ArchiveParser.parseTrackNumber("01"))
        assertEquals(3, ArchiveParser.parseTrackNumber("3/12"))
        assertNull(ArchiveParser.parseTrackNumber("A1"))
        assertNull(ArchiveParser.parseTrackNumber(null))
    }

    @Test fun sanitizesUserQueries() {
        assertEquals("grateful dead", ArchiveParser.sanitizeQuery("  grateful:  (dead)\" "))
        assertEquals("(title:(ac-dc) OR creator:(ac-dc)) AND mediatype:audio", ArchiveParser.searchQuery("ac-dc*"))
    }
}
