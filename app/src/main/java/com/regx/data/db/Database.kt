package com.regx.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import com.regx.model.Source
import com.regx.model.Track
import kotlinx.coroutines.flow.Flow

/**
 * A copy of every track the library refers to (likes, playlists, history), so lists work offline.
 * Internet Archive rows from alpha 1–2 stay in the table but every query leaves them out
 * (source != 'ARCHIVE'); YouTube songs and phone files are shown.
 */
@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val id: String,
    val source: String,
    val title: String,
    val artist: String,
    val album: String?,
    val albumId: String?,
    val durationMs: Long,
    val streamUri: String,
    val artworkUri: String?,
    val trackNumber: Int?,
) {
    fun toTrack() = Track(id, Source.valueOf(source), title, artist, album, albumId, durationMs, streamUri, artworkUri, trackNumber)

    companion object {
        fun of(t: Track) = TrackEntity(t.id, t.source.name, t.title, t.artist, t.album, t.albumId, t.durationMs, t.streamUri, t.artworkUri, t.trackNumber)
    }
}

@Entity(tableName = "liked")
data class LikedEntity(@PrimaryKey val trackId: String, val likedAt: Long)

@Entity(tableName = "playlists")
data class PlaylistEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String, val createdAt: Long)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"], indices = [Index("trackId")])
data class PlaylistTrackEntity(val playlistId: Long, val trackId: String, val position: Int)

@Entity(tableName = "history", indices = [Index("playedAt")])
data class HistoryEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val trackId: String, val playedAt: Long)

@Entity(tableName = "saved_albums")
data class SavedAlbumEntity(
    @PrimaryKey val id: String,
    val source: String,
    val title: String,
    val artist: String,
    val year: String?,
    val artworkUri: String?,
    val savedAt: Long,
)

/** Lyrics lookups, cached per track (including "not found", so we don't ask again every play). */
@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val trackId: String,
    val synced: String?,
    val plain: String?,
    val instrumental: Boolean,
    val fetchedAt: Long,
)

data class PlaylistRow(val id: Long, val name: String, val trackCount: Int, val artworkUri: String?)

@Dao
interface LibraryDao {
    @Upsert suspend fun upsertTrack(t: TrackEntity)
    @Upsert suspend fun upsertTracks(t: List<TrackEntity>)

    // Likes
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun like(e: LikedEntity)
    @Query("DELETE FROM liked WHERE trackId = :id") suspend fun unlike(id: String)
    @Query("SELECT trackId FROM liked") fun likedIds(): Flow<List<String>>
    @Query("SELECT t.* FROM tracks t JOIN liked l ON l.trackId = t.id WHERE t.source != 'ARCHIVE' ORDER BY l.likedAt DESC")
    fun likedTracks(): Flow<List<TrackEntity>>

    // Playlists
    @Insert suspend fun insertPlaylist(p: PlaylistEntity): Long
    @Query("UPDATE playlists SET name = :name WHERE id = :id") suspend fun renamePlaylist(id: Long, name: String)
    @Query("DELETE FROM playlists WHERE id = :id") suspend fun deletePlaylistRow(id: Long)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :id") suspend fun clearPlaylist(id: Long)
    @Query(
        """SELECT p.id, p.name,
           (SELECT COUNT(*) FROM playlist_tracks x JOIN tracks t ON t.id = x.trackId WHERE x.playlistId = p.id AND t.source != 'ARCHIVE') AS trackCount,
           (SELECT t.artworkUri FROM playlist_tracks x JOIN tracks t ON t.id = x.trackId WHERE x.playlistId = p.id AND t.source != 'ARCHIVE' ORDER BY x.position LIMIT 1) AS artworkUri
           FROM playlists p ORDER BY p.createdAt DESC"""
    )
    fun playlists(): Flow<List<PlaylistRow>>
    @Query("SELECT * FROM playlists WHERE id = :id") suspend fun playlist(id: Long): PlaylistEntity?
    @Query("SELECT t.* FROM tracks t JOIN playlist_tracks pt ON pt.trackId = t.id WHERE pt.playlistId = :id AND t.source != 'ARCHIVE' ORDER BY pt.position")
    fun playlistTracks(id: Long): Flow<List<TrackEntity>>
    @Query("SELECT COALESCE(MAX(position), -1) FROM playlist_tracks WHERE playlistId = :id") suspend fun lastPosition(id: Long): Int
    @Insert(onConflict = OnConflictStrategy.IGNORE) suspend fun insertPlaylistTrack(e: PlaylistTrackEntity)
    @Query("DELETE FROM playlist_tracks WHERE playlistId = :pid AND trackId = :tid") suspend fun removeFromPlaylist(pid: Long, tid: String)

    @Transaction
    suspend fun deletePlaylist(id: Long) { clearPlaylist(id); deletePlaylistRow(id) }

    // History
    @Insert suspend fun insertHistory(h: HistoryEntity)
    @Query(
        """SELECT t.* FROM tracks t JOIN (SELECT trackId, MAX(playedAt) AS lastPlayed FROM history GROUP BY trackId) h
           ON h.trackId = t.id WHERE t.source != 'ARCHIVE' ORDER BY h.lastPlayed DESC LIMIT :limit"""
    )
    fun recentTracks(limit: Int): Flow<List<TrackEntity>>
    @Query("DELETE FROM history WHERE playedAt < :before") suspend fun pruneHistory(before: Long)

    // Saved albums
    @Upsert suspend fun saveAlbum(a: SavedAlbumEntity)
    @Query("DELETE FROM saved_albums WHERE id = :id") suspend fun unsaveAlbum(id: String)
    @Query("SELECT * FROM saved_albums WHERE source != 'ARCHIVE' ORDER BY savedAt DESC") fun savedAlbums(): Flow<List<SavedAlbumEntity>>
    @Query("SELECT id FROM saved_albums") fun savedAlbumIds(): Flow<List<String>>

    // Lyrics cache
    @Upsert suspend fun putLyrics(l: LyricsEntity)
    @Query("SELECT * FROM lyrics WHERE trackId = :id") suspend fun lyrics(id: String): LyricsEntity?
}

@Database(
    entities = [TrackEntity::class, LikedEntity::class, PlaylistEntity::class, PlaylistTrackEntity::class, HistoryEntity::class, SavedAlbumEntity::class, LyricsEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class ReGxDatabase : RoomDatabase() {
    abstract fun library(): LibraryDao

    companion object {
        fun build(context: Context) = Room.databaseBuilder(context, ReGxDatabase::class.java, "regx.db").build()
    }
}
