package com.regx.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A [Track] as JSON (saved queue, download records). Old files without "source" read as YouTube. */
@Serializable
data class TrackDto(
    val id: String, val title: String, val artist: String, val album: String? = null, val albumId: String? = null,
    val durationMs: Long = 0, val streamUri: String, val artworkUri: String? = null, val trackNumber: Int? = null,
    val source: String = "YOUTUBE",
) {
    fun toTrack() = Track(
        id, runCatching { Source.valueOf(source) }.getOrDefault(Source.YOUTUBE), title, artist, album, albumId,
        durationMs, streamUri, artworkUri, trackNumber,
    )

    companion object {
        val json = Json { ignoreUnknownKeys = true }
        fun of(t: Track) = TrackDto(t.id, t.title, t.artist, t.album, t.albumId, t.durationMs, t.streamUri, t.artworkUri, t.trackNumber, t.source.name)
    }
}
