package com.regx

import com.regx.model.Source
import com.regx.model.Track
import com.regx.playback.QueueSnapshot
import com.regx.playback.QueueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QueueStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun yt(n: Int) = Track("yt:id$n", Source.YOUTUBE, "Song $n", "Artist", "Album", "list", 200_000, "ytm://id$n", "https://lh3.googleusercontent.com/a=w544-h544", n)

    @Test fun roundTripsTheQueue() {
        val store = QueueStore(tmp.root)
        store.save(QueueSnapshot(listOf(yt(1), yt(2), yt(3)), 1, 42_000))
        val back = QueueStore(tmp.root).load()!!
        assertEquals(listOf("yt:id1", "yt:id2", "yt:id3"), back.tracks.map { it.id })
        assertEquals(1, back.index)
        assertEquals(42_000, back.positionMs)
        assertEquals(yt(2), back.tracks[1])
    }

    @Test fun keepsPhoneSongsDropsArchiveAndClampsIndex() {
        val store = QueueStore(tmp.root)
        val local = Track("local:5", Source.LOCAL, "Mine", "", null, null, 0, "content://x", null)
        val archive = Track("archive:a/b.mp3", Source.ARCHIVE, "Old", "", null, null, 0, "https://archive.org/x", null)
        store.save(QueueSnapshot(listOf(local, archive, yt(1)), 5, -3))
        val back = store.load()!!
        assertEquals(listOf("local:5", "yt:id1"), back.tracks.map { it.id })
        assertEquals(Source.LOCAL, back.tracks[0].source)
        assertEquals(1, back.index)
        assertEquals(0, back.positionMs)
    }

    @Test fun readsQueuesSavedBeforeSourceWasStored() {
        java.io.File(tmp.root, "queue.json").writeText("""{"tracks":[{"id":"yt:a","title":"T","artist":"A","streamUri":"ytm://a"}],"index":0,"positionMs":5}""")
        val back = QueueStore(tmp.root).load()!!
        assertEquals(Source.YOUTUBE, back.tracks.single().source)
    }

    @Test fun missingOrCorruptFileGivesNull() {
        val store = QueueStore(tmp.root)
        assertNull(store.load())
        java.io.File(tmp.root, "queue.json").writeText("{not json")
        assertNull(store.load())
    }
}
