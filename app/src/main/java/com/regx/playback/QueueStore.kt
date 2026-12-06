package com.regx.playback

import com.regx.model.Source
import com.regx.model.Track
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
    private data class TrackDto(
        val id: String, val title: String, val artist: String, val album: String? = null, val albumId: String? = null,
        val durationMs: Long = 0, val streamUri: String, val artworkUri: String? = null, val trackNumber: Int? = null,
    )

    @Serializable
    private data class Dto(val tracks: List<TrackDto>, val index: Int, val positionMs: Long)

    fun save(s: QueueSnapshot) {
        val dto = Dto(
            s.tracks.filter { it.source == Source.YOUTUBE }.map { TrackDto(it.id, it.title, it.artist, it.album, it.albumId, it.durationMs, it.streamUri, it.artworkUri, it.trackNumber) },
            s.index, s.positionMs,
        )
        val tmp = File(file.parentFile, "queue.json.tmp")
        tmp.writeText(json.encodeToString(Dto.serializer(), dto))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    fun load(): QueueSnapshot? = runCatching {
        if (!file.exists()) return null
        val dto = json.decodeFromString(Dto.serializer(), file.readText())
        val tracks = dto.tracks.map { Track(it.id, Source.YOUTUBE, it.title, it.artist, it.album, it.albumId, it.durationMs, it.streamUri, it.artworkUri, it.trackNumber) }
        if (tracks.isEmpty()) null else QueueSnapshot(tracks, dto.index.coerceIn(tracks.indices), dto.positionMs.coerceAtLeast(0))
    }.getOrNull()

    fun clear() { file.delete() }
}
