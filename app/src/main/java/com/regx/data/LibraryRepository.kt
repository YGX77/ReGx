package com.regx.data

import com.regx.data.db.HistoryEntity
import com.regx.data.db.LikedEntity
import com.regx.data.db.LyricsEntity
import com.regx.data.db.PlaylistEntity
import com.regx.data.db.PlaylistTrackEntity
import com.regx.data.db.ReGxDatabase
import com.regx.data.db.SavedAlbumEntity
import com.regx.data.db.TrackEntity
import com.regx.lyrics.LrcLibApi
import com.regx.lyrics.LrcParser
import com.regx.lyrics.Lyrics
import com.regx.model.Album
import com.regx.model.Playlist
import com.regx.model.Source
import com.regx.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class LibraryRepository(db: ReGxDatabase, private val lrclib: LrcLibApi) {
    private val dao = db.library()

    val likedIds: Flow<Set<String>> = dao.likedIds().map { it.toSet() }
    val liked: Flow<List<Track>> = dao.likedTracks().map { l -> l.map { it.toTrack() } }
    val playlists: Flow<List<Playlist>> = dao.playlists().map { l -> l.map { Playlist(it.id, it.name, it.trackCount, it.artworkUri) } }
    val savedAlbums: Flow<List<Album>> = dao.savedAlbums().map { l -> l.map { Album(it.id, Source.valueOf(it.source), it.title, it.artist, it.year, it.artworkUri) } }
    val savedAlbumIds: Flow<Set<String>> = dao.savedAlbumIds().map { it.toSet() }
    fun recent(limit: Int = 30): Flow<List<Track>> = dao.recentTracks(limit).map { l -> l.map { it.toTrack() } }
    fun playlistTracks(id: Long): Flow<List<Track>> = dao.playlistTracks(id).map { l -> l.map { it.toTrack() } }
    suspend fun playlistName(id: Long) = dao.playlist(id)?.name

    suspend fun setLiked(track: Track, liked: Boolean) {
        if (liked) { dao.upsertTrack(TrackEntity.of(track)); dao.like(LikedEntity(track.id, System.currentTimeMillis())) }
        else dao.unlike(track.id)
    }

    /**
     * Merges YouTube's Liked Music ([remote], newest first): new ones are liked here, keeping
     * YouTube's order; [removed] ids (unliked on YouTube since the last sync) are unliked here.
     */
    suspend fun mergeRemoteLikes(remote: List<Track>, removed: Set<String>) {
        val have = dao.likedIds().first().toSet()
        val fresh = remote.filter { it.id !in have }
        if (fresh.isNotEmpty()) {
            dao.upsertTracks(fresh.map(TrackEntity::of))
            // Older than anything liked in ReGx today, in YouTube's order.
            val base = System.currentTimeMillis() - 1000L * remote.size
            fresh.forEach { t -> dao.like(LikedEntity(t.id, base - remote.indexOf(t) * 1000L)) }
        }
        removed.filter { it in have }.forEach { dao.unlike(it) }
    }

    suspend fun createPlaylist(name: String): Long = dao.insertPlaylist(PlaylistEntity(name = name.trim().ifEmpty { "New playlist" }, createdAt = System.currentTimeMillis()))
    suspend fun renamePlaylist(id: Long, name: String) = dao.renamePlaylist(id, name.trim())
    suspend fun deletePlaylist(id: Long) = dao.deletePlaylist(id)
    suspend fun addToPlaylist(id: Long, tracks: List<Track>) {
        dao.upsertTracks(tracks.map(TrackEntity::of))
        var pos = dao.lastPosition(id)
        for (t in tracks) dao.insertPlaylistTrack(PlaylistTrackEntity(id, t.id, ++pos))
    }
    suspend fun removeFromPlaylist(id: Long, trackId: String) = dao.removeFromPlaylist(id, trackId)

    suspend fun recordPlay(track: Track) {
        dao.upsertTrack(TrackEntity.of(track))
        val now = System.currentTimeMillis()
        dao.insertHistory(HistoryEntity(trackId = track.id, playedAt = now))
        dao.pruneHistory(now - 180L * 24 * 3600 * 1000)
    }

    suspend fun setAlbumSaved(album: Album, saved: Boolean) {
        if (saved) dao.saveAlbum(SavedAlbumEntity(album.id, album.source.name, album.title, album.artist, album.year, album.artworkUri, System.currentTimeMillis()))
        else dao.unsaveAlbum(album.id)
    }

    /** Lyrics for [track]: cache first, then LRCLIB. Network errors are not cached. */
    suspend fun lyrics(track: Track): Lyrics {
        val cached = dao.lyrics(track.id)
        val entity = cached ?: run {
            val r = lrclib.find(track.artist, LrcParser.cleanTitle(track.title), track.album, (track.durationMs / 1000).takeIf { it > 0 })
            LyricsEntity(track.id, r?.synced, r?.plain, r?.instrumental == true, System.currentTimeMillis()).also { dao.putLyrics(it) }
        }
        return when {
            entity.synced != null -> LrcParser.parse(entity.synced).takeIf { it.isNotEmpty() }?.let { Lyrics.Synced(it) } ?: Lyrics.NotFound
            entity.instrumental -> Lyrics.Instrumental
            entity.plain != null -> Lyrics.Plain(entity.plain)
            else -> Lyrics.NotFound
        }
    }
}
