package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LirikPlayDao {

    // --- Lyrics Cache ---
    @Query("SELECT * FROM lyrics_cache WHERE trackKey = :trackKey LIMIT 1")
    suspend fun getLyricsByTrackKey(trackKey: String): LyricsEntity?

    @Query("SELECT * FROM lyrics_cache WHERE metaKey = :metaKey ORDER BY updatedAt DESC LIMIT 1")
    suspend fun getLyricsByMetaKey(metaKey: String): LyricsEntity?

    @Query("SELECT trackKey FROM lyrics_cache WHERE (syncedLyrics IS NOT NULL AND syncedLyrics != '') OR (plainLyrics IS NOT NULL AND plainLyrics != '')")
    fun observeTracksWithLyrics(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(entity: LyricsEntity)

    @Query("UPDATE lyrics_cache SET offsetMs = :offsetMs, updatedAt = :updatedAt WHERE trackKey = :trackKey")
    suspend fun updateLyricsOffset(trackKey: String, offsetMs: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM lyrics_cache WHERE trackKey = :trackKey")
    suspend fun deleteLyrics(trackKey: String)

    // --- Imported SAF Tracks ---
    @Query("SELECT * FROM imported_tracks ORDER BY addedAt DESC")
    fun observeImportedTracks(): Flow<List<ImportedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertImportedTracks(tracks: List<ImportedTrackEntity>)

    @Query("DELETE FROM imported_tracks WHERE uriString = :uriString")
    suspend fun deleteImportedTrack(uriString: String)

    // --- Playlists ---
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Query("SELECT * FROM playlist_tracks ORDER BY sortOrder ASC, addedAt ASC")
    fun observeAllPlaylistTrackRefs(): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAt ASC")
    fun observePlaylistTrackRefs(playlistId: Long): Flow<List<PlaylistTrackEntity>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun getNextPlaylistSortOrder(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(entry: PlaylistTrackEntity)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackUri = :trackUri")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackUri: String)
}
