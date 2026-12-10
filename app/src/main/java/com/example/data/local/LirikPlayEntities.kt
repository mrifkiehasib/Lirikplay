package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "lyrics_cache",
    indices = [Index(value = ["metaKey"])],
)
data class LyricsEntity(
    @PrimaryKey val trackKey: String,
    val metaKey: String,
    val trackTitle: String,
    val artistName: String,
    val syncedLyrics: String?,
    val plainLyrics: String?,
    val offsetMs: Long = 0L,
    val source: String,
    val isInstrumental: Boolean = false,
    val lrclibId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "imported_tracks")
data class ImportedTrackEntity(
    @PrimaryKey val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val displayName: String?,
    val addedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackUri"],
    indices = [Index(value = ["playlistId"])],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackUri: String,
    val sortOrder: Int,
    val addedAt: Long = System.currentTimeMillis(),
)
