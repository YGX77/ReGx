package com.regx.playback

import com.regx.model.Source
import com.regx.model.Track
import com.regx.model.TrackDto
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** The queue as saved between launches. */
data class QueueSnapshot(val tracks: List<Track>, val index: Int, val positionMs: Long)

/**
 * Saves the queue, current index and position to a small JSON file (atomic replace), so ReGx
 * comes back where it left off after being closed or killed.
 */
class QueueStore(dir: File) {
    private val file = File(dir, "queue.json")
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Dto(val tracks: List<TrackDto>, val index: Int, val positionMs: Long)

    fun save(s: QueueSnapshot) {
        val dto = Dto(
            s.tracks.map(TrackDto::of),
            s.index, s.positionMs,
        )
        val tmp = File(file.parentFile, "queue.json.tmp")
        tmp.writeText(json.encodeToString(Dto.serializer(), dto))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    fun load(): QueueSnapshot? = runCatching {
        if (!file.exists()) return null
        val dto = json.decodeFromString(Dto.serializer(), file.readText())
        val tracks = dto.tracks.map { it.toTrack() }.filter { it.source != Source.ARCHIVE }
        if (tracks.isEmpty()) null else QueueSnapshot(tracks, dto.index.coerceIn(tracks.indices), dto.positionMs.coerceAtLeast(0))
    }.getOrNull()

    fun clear() { file.delete() }
}
