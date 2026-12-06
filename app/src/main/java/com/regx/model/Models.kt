package com.regx.model

/** Where a track comes from. ReGx plays YouTube Music only; LOCAL and ARCHIVE remain so rows saved by alpha 1–2 still load (they are filtered out of the library). */
enum class Source { LOCAL, ARCHIVE, YOUTUBE }

/** One playable song, from the phone or from an Internet Archive item. */
data class Track(
    /** Stable id: "local:<mediaStoreId>" or "archive:<identifier>/<file>". */
    val id: String,
    val source: Source,
    val title: String,
    val artist: String,
    val album: String?,
    /** Album key: Archive identifier, or "local:<albumId>". */
    val albumId: String?,
    val durationMs: Long,
    val streamUri: String,
    val artworkUri: String?,
    val trackNumber: Int? = null,
)

/** An album: an Archive item or a local album. */
data class Album(
    val id: String,
    val source: Source,
    val title: String,
    val artist: String,
    val year: String? = null,
    val artworkUri: String? = null,
    val trackCount: Int? = null,
    val downloads: Long? = null,
)

data class AlbumDetail(
    val album: Album,
    val tracks: List<Track>,
    val description: String? = null,
)

data class Playlist(val id: Long, val name: String, val trackCount: Int, val artworkUri: String?)

enum class RepeatMode { OFF, ALL, ONE }

fun formatDuration(ms: Long): String {
    if (ms <= 0) return "–:––"
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
