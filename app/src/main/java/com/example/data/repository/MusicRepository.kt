package com.example.data.repository

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.local.ImportedTrackEntity
import com.example.data.local.LirikPlayDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.model.PlaylistSummary
import com.example.model.Track
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MusicRepository(
    private val context: Context,
    private val dao: LirikPlayDao,
) {

    fun observeImportedTracks(): Flow<List<Track>> {
        return dao.observeImportedTracks().map { entities ->
            entities.map { entity ->
                val uri = Uri.parse(entity.uriString)
                Track(
                    id = "saf_${entity.uriString.hashCode()}",
                    uri = uri,
                    title = entity.title,
                    artist = entity.artist,
                    album = entity.album,
                    durationMs = entity.durationMs,
                    albumArtUri = null,
                    filePath = null,
                    displayName = entity.displayName,
                    source = TrackSource.MANUAL_SAF,
                )
            }
        }
    }

    fun observePlaylists(allTracksFlow: Flow<List<Track>>): Flow<List<PlaylistSummary>> {
        return combine(
            dao.observePlaylists(),
            dao.observeAllPlaylistTrackRefs(),
            allTracksFlow,
        ) { playlists, refs, allTracks ->
            val trackMap = allTracks.associateBy { it.trackKey }
            val refsByPlaylist = refs.groupBy { it.playlistId }
            playlists.map { playlist ->
                val playlistRefs = refsByPlaylist[playlist.id].orEmpty()
                val firstTrack = playlistRefs.firstNotNullOfOrNull { trackMap[it.trackUri] }
                PlaylistSummary(
                    id = playlist.id,
                    name = playlist.name,
                    trackCount = playlistRefs.size,
                    coverUri = firstTrack?.albumArtUri ?: firstTrack?.uri,
                    createdAt = playlist.createdAt,
                )
            }
        }
    }

    fun observePlaylistTracks(playlistId: Long, allTracksFlow: Flow<List<Track>>): Flow<List<Track>> {
        return combine(
            dao.observePlaylistTrackRefs(playlistId),
            allTracksFlow,
        ) { refs, allTracks ->
            val trackMap = allTracks.associateBy { it.trackKey }
            refs.mapNotNull { ref -> trackMap[ref.trackUri] }
        }
    }

    suspend fun scanDeviceMediaStore(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                add(MediaStore.Audio.Media.DATA)
            } else {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val dataCol = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                } else {
                    -1
                }

                val albumArtBaseUri = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val rawTitle = cursor.getString(titleCol).orEmpty().trim()
                    val displayName = cursor.getString(displayNameCol)
                    val title = rawTitle.ifBlank {
                        displayName?.substringBeforeLast('.') ?: "Lagu Tanpa Judul"
                    }
                    val rawArtist = cursor.getString(artistCol).orEmpty().trim()
                    val artist = if (rawArtist.isBlank() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                        "Artis Tidak Diketahui"
                    } else {
                        rawArtist
                    }
                    val rawAlbum = cursor.getString(albumCol).orEmpty().trim()
                    val album = if (rawAlbum.isBlank() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                        "Album Tidak Diketahui"
                    } else {
                        rawAlbum
                    }
                    val albumId = cursor.getLong(albumIdCol)
                    val albumArtUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBaseUri, albumId)
                    } else {
                        null
                    }
                    val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) else null

                    tracks.add(
                        Track(
                            id = "ms_$id",
                            uri = contentUri,
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            albumArtUri = albumArtUri,
                            filePath = filePath,
                            displayName = displayName,
                            source = TrackSource.MEDIA_STORE,
                        ),
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted yet; return empty MediaStore list gracefully
        } catch (_: Exception) {
            // Ignore malformed rows
        }
        tracks
    }

    suspend fun importAudioUris(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext 0
        val entities = mutableListOf<ImportedTrackEntity>()

        for (uri in uris) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            } catch (_: SecurityException) {
                // Provider may not support persistable permission; still readable in session
            }

            val displayName = resolveDisplayName(uri)
            val retriever = MediaMetadataRetriever()
            var title: String? = null
            var artist: String? = null
            var album: String? = null
            var durationMs = 0L

            try {
                retriever.setDataSource(context, uri)
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
            } catch (_: Exception) {
                // Fallback to file name metadata
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
                ?: displayName?.substringBeforeLast('.')
                ?: "Lagu Lokal"
            val cleanArtist = artist?.trim()?.takeIf { it.isNotEmpty() } ?: "Artis Tidak Diketahui"
            val cleanAlbum = album?.trim()?.takeIf { it.isNotEmpty() } ?: "Impor Lokal"

            entities.add(
                ImportedTrackEntity(
                    uriString = uri.toString(),
                    title = cleanTitle,
                    artist = cleanArtist,
                    album = cleanAlbum,
                    durationMs = durationMs,
                    displayName = displayName,
                ),
            )
        }

        if (entities.isNotEmpty()) {
            dao.upsertImportedTracks(entities)
        }
        entities.size
    }

    suspend fun removeImportedTrack(track: Track) {
        if (track.source == TrackSource.MANUAL_SAF) {
            dao.deleteImportedTrack(track.uri.toString())
        }
    }

    suspend fun createPlaylist(name: String): Long {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return -1L
        return dao.insertPlaylist(PlaylistEntity(name = cleanName))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        val cleanName = newName.trim()
        if (cleanName.isNotEmpty()) {
            dao.renamePlaylist(playlistId, cleanName)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.clearPlaylistTracks(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: Track) {
        val nextOrder = dao.getNextPlaylistSortOrder(playlistId)
        dao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackUri = track.trackKey,
                sortOrder = nextOrder,
            ),
        )
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, track: Track) {
        dao.removeTrackFromPlaylist(playlistId, track.trackKey)
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
