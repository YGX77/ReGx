package com.regx.source.local

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import com.regx.model.Album
import com.regx.model.AlbumDetail
import com.regx.model.Source
import com.regx.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Music files on the phone, read from MediaStore. Needs READ_MEDIA_AUDIO (or READ_EXTERNAL_STORAGE ≤ API 32). */
class LocalSource(private val context: Context) {

    suspend fun tracks(): List<Track> = withContext(Dispatchers.IO) {
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE, MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM, MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
        )
        val out = ArrayList<Track>()
        try {
            context.contentResolver.query(
                uri, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC",
            )?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val iTitle = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val iAlbumId = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val iTrack = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                while (c.moveToNext()) {
                    val id = c.getLong(iId)
                    val albumId = c.getLong(iAlbumId)
                    val artist = c.getString(iArtist)?.takeUnless { it == MediaStore.UNKNOWN_STRING } ?: "Unknown artist"
                    out += Track(
                        id = "local:$id",
                        source = Source.LOCAL,
                        title = c.getString(iTitle) ?: "Untitled",
                        artist = artist,
                        album = c.getString(iAlbum),
                        albumId = "local:$albumId",
                        durationMs = c.getLong(iDur),
                        streamUri = ContentUris.withAppendedId(uri, id).toString(),
                        artworkUri = albumArt(albumId),
                        // MediaStore TRACK is disc*1000 + track.
                        trackNumber = c.getInt(iTrack).takeIf { it > 0 }?.rem(1000),
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet.
        }
        out
    }

    suspend fun albums(): List<Album> = tracks().groupBy { it.albumId }.mapNotNull { (id, t) ->
        val first = t.firstOrNull() ?: return@mapNotNull null
        Album(id ?: return@mapNotNull null, Source.LOCAL, first.album ?: "Unknown album", first.artist, null, first.artworkUri, t.size)
    }.sortedBy { it.title.lowercase() }

    suspend fun album(albumId: String): AlbumDetail {
        val t = tracks().filter { it.albumId == albumId }.sortedWith(compareBy({ it.trackNumber ?: Int.MAX_VALUE }, { it.title }))
        val first = t.firstOrNull()
        return AlbumDetail(
            Album(albumId, Source.LOCAL, first?.album ?: "Unknown album", first?.artist ?: "", null, first?.artworkUri, t.size),
            t,
        )
    }

    private fun albumArt(albumId: Long) = "content://media/external/audio/albumart/$albumId"
}
