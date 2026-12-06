package com.regx.playback

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.regx.model.Source
import com.regx.model.Track

private const val K_SOURCE = "regx.source"
private const val K_ALBUM_ID = "regx.albumId"
private const val K_DURATION = "regx.durationMs"
private const val K_TRACK_NO = "regx.trackNumber"
private const val K_STREAM = "regx.stream"

fun Track.toMediaItem(): MediaItem {
    val uri = Uri.parse(streamUri)
    val extras = Bundle().apply {
        putString(K_SOURCE, source.name)
        putString(K_ALBUM_ID, albumId)
        putLong(K_DURATION, durationMs)
        putInt(K_TRACK_NO, trackNumber ?: -1)
        putString(K_STREAM, streamUri)
    }
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        // The URI travels in request metadata too: local configuration is not sent to the session.
        .setRequestMetadata(MediaItem.RequestMetadata.Builder().setMediaUri(uri).build())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artworkUri?.let(Uri::parse))
                .setIsPlayable(true)
                .setIsBrowsable(false)
                .setExtras(extras)
                .build()
        )
        .build()
}

fun MediaItem.toTrack(): Track {
    val m = mediaMetadata
    val e = m.extras
    val stream = e?.getString(K_STREAM) ?: requestMetadata.mediaUri?.toString() ?: localConfiguration?.uri?.toString() ?: ""
    return Track(
        id = mediaId,
        source = e?.getString(K_SOURCE)?.let { runCatching { Source.valueOf(it) }.getOrNull() } ?: if (stream.startsWith("content:")) Source.LOCAL else Source.ARCHIVE,
        title = m.title?.toString() ?: "Unknown",
        artist = m.artist?.toString() ?: "",
        album = m.albumTitle?.toString(),
        albumId = e?.getString(K_ALBUM_ID),
        durationMs = e?.getLong(K_DURATION) ?: 0L,
        streamUri = stream,
        artworkUri = m.artworkUri?.toString(),
        trackNumber = e?.getInt(K_TRACK_NO)?.takeIf { it > 0 },
    )
}
