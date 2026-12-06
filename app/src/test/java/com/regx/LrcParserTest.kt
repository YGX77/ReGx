package com.regx

import com.regx.lyrics.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {
    @Test fun parsesAndSortsLines() {
        val lines = LrcParser.parse(
            """
            [ar:Someone]
            [00:12.50]Second line here
            [00:01.00]First line
            [00:20.123]Third
            not a lyric line
            """.trimIndent()
        )
        assertEquals(listOf("First line", "Second line here", "Third"), lines.map { it.text })
        assertEquals(listOf(1_000L, 12_500L, 20_123L), lines.map { it.timeMs })
    }

    @Test fun repeatedTimestampsMakeOneLineEach() {
        val lines = LrcParser.parse("[00:05.00][00:30.00]Chorus\n[00:10.00]Verse")
        assertEquals(listOf("Chorus", "Verse", "Chorus"), lines.map { it.text })
        assertEquals(listOf(5_000L, 10_000L, 30_000L), lines.map { it.timeMs })
    }

    @Test fun dropsEmptyLines() {
        val lines = LrcParser.parse("[00:01.00]Hello\n[00:04.00]\n[00:06.00]World")
        assertEquals(listOf("Hello", "World"), lines.map { it.text })
    }

    @Test fun readsEnhancedWordStamps() {
        val l = LrcParser.parse("[00:10.00]<00:10.00>Every <00:10.40>window <00:11.10>glows").single()
        assertEquals("Every window glows", l.text)
        assertEquals(listOf(10_000L, 10_400L, 11_100L), l.words.map { it.timeMs })
    }

    @Test fun interpolatesWordsWithoutStamps() {
        val lines = LrcParser.parse("[00:10.00]aa bb\n[00:12.00]next")
        val w = lines[0].words
        assertEquals(listOf("aa", "bb"), w.map { it.text })
        assertEquals(10_000L, w[0].timeMs)
        assertEquals(11_000L, w[1].timeMs) // halfway through the 2 s line
    }

    @Test fun findsActiveLine() {
        val lines = LrcParser.parse("[00:01.00]a\n[00:05.00]b\n[00:09.00]c")
        assertEquals(-1, LrcParser.activeIndex(lines, 500))
        assertEquals(0, LrcParser.activeIndex(lines, 1_000))
        assertEquals(1, LrcParser.activeIndex(lines, 8_999))
        assertEquals(2, LrcParser.activeIndex(lines, 60_000))
        assertEquals(1, LrcParser.wordsSung(lines[0], 1_200))
    }

    @Test fun cleansLiveSetTitles() {
        assertEquals("Scarlet Begonias", LrcParser.cleanTitle("Scarlet Begonias>"))
        assertEquals("Lazy Lightning", LrcParser.cleanTitle("Lazy Lightning > Supplication"))
        assertEquals("Song", LrcParser.cleanTitle("Song (Live)"))
        assertTrue(LrcParser.cleanTitle("Plain").isNotEmpty())
    }
}
