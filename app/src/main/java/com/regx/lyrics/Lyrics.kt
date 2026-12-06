package com.regx.lyrics

/** One word with its start time (for word-by-word highlighting). */
data class LyricWord(val timeMs: Long, val text: String)

/** One synced line. [words] is filled from enhanced LRC, or interpolated across the line. */
data class LyricLine(val timeMs: Long, val text: String, val words: List<LyricWord>)

sealed interface Lyrics {
    data class Synced(val lines: List<LyricLine>) : Lyrics
    data class Plain(val text: String) : Lyrics
    data object Instrumental : Lyrics
    data object NotFound : Lyrics
}

/**
 * Parses LRC text: "[mm:ss.xx] line", several timestamps per line, and enhanced LRC word
 * stamps "<mm:ss.xx>word". Pure Kotlin for unit tests.
 */
object LrcParser {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val wordTag = Regex("""<(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?>""")

    fun parse(lrc: String): List<LyricLine> {
        val raw = mutableListOf<Pair<Long, String>>()
        for (line in lrc.lines()) {
            val tags = timeTag.findAll(line).toList()
            if (tags.isEmpty()) continue
            // Only leading tags are timestamps; the rest of the line is text.
            var end = 0
            val times = mutableListOf<Long>()
            for (m in tags) {
                if (m.range.first != end) break
                times += toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                end = m.range.last + 1
            }
            val text = line.substring(end).trim()
            for (t in times) raw += t to text
        }
        raw.sortBy { it.first }
        return raw.mapIndexed { i, (t, text) ->
            val next = raw.getOrNull(i + 1)?.first
            buildLine(t, text, next)
        }.filter { it.text.isNotBlank() || it.words.isNotEmpty() }
    }

    private fun buildLine(start: Long, rawText: String, nextStart: Long?): LyricLine {
        if (wordTag.containsMatchIn(rawText)) {
            val words = mutableListOf<LyricWord>()
            val matches = wordTag.findAll(rawText).toList()
            // Text before the first word tag starts with the line.
            val lead = rawText.substring(0, matches.first().range.first).trim()
            if (lead.isNotEmpty()) words += LyricWord(start, lead)
            matches.forEachIndexed { i, m ->
                val textEnd = matches.getOrNull(i + 1)?.range?.first ?: rawText.length
                val w = rawText.substring(m.range.last + 1, textEnd).trim()
                if (w.isNotEmpty()) words += LyricWord(toMs(m.groupValues[1], m.groupValues[2], m.groupValues[3]), w)
            }
            return LyricLine(start, words.joinToString(" ") { it.text }, words)
        }
        val text = rawText.trim()
        val tokens = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
        // No word stamps: spread the words evenly over the line (capped so long gaps don't stretch it).
        val span = ((nextStart ?: (start + 4000)) - start).coerceIn(500, 8000)
        val totalChars = tokens.sumOf { it.length }.coerceAtLeast(1)
        var acc = 0
        val words = tokens.map { tok ->
            val w = LyricWord(start + span * acc / totalChars, tok)
            acc += tok.length
            w
        }
        return LyricLine(start, text, words)
    }

    private fun toMs(m: String, s: String, frac: String): Long {
        val f = when (frac.length) {
            0 -> 0L
            1 -> frac.toLong() * 100
            2 -> frac.toLong() * 10
            else -> frac.take(3).toLong()
        }
        return m.toLong() * 60_000 + s.toLong() * 1000 + f
    }

    /** Index of the line playing at [positionMs], or -1 before the first line. */
    fun activeIndex(lines: List<LyricLine>, positionMs: Long): Int {
        var lo = 0
        var hi = lines.size - 1
        var ans = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) { ans = mid; lo = mid + 1 } else hi = mid - 1
        }
        return ans
    }

    /** Number of words of [line] already sung at [positionMs]. */
    fun wordsSung(line: LyricLine, positionMs: Long): Int = line.words.count { it.timeMs <= positionMs }

    /** Live recordings name songs like "Scarlet Begonias>" or "Lazy Lightning > Supplication"; clean that for lookups. */
    fun cleanTitle(title: String): String =
        title.substringBefore(" > ").trimEnd('>', '-', ' ').replace(Regex("\\s*[\\[(](live|remaster(ed)?[^)\\]]*)[)\\]]", RegexOption.IGNORE_CASE), "").trim()
}
