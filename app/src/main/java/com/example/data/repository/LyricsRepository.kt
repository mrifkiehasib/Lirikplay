package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.local.LirikPlayDao
import com.example.data.local.LyricsEntity
import com.example.data.remote.LrcLibApi
import com.example.data.remote.LrcLibResponseDto
import com.example.lyrics.LrcParser
import com.example.model.LyricsSource
import com.example.model.LyricsUiState
import com.example.model.OnlineLyricCandidate
import com.example.model.ResolvedLyrics
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

class LyricsRepository(
    private val context: Context,
    private val dao: LirikPlayDao,
    private val api: LrcLibApi,
) {

    fun observeTracksWithLyrics(): Flow<Set<String>> {
        return dao.observeTracksWithLyrics().map { it.toSet() }
    }

    /**
     * Returns the existing LyricsSource if this track already has non-empty lyrics stored locally
     * (cached in Room or via a local sidecar .lrc file).
     */
    suspend fun getExistingLocalLyricsSource(track: Track): LyricsSource? = withContext(Dispatchers.IO) {
        val cached = dao.getLyricsByTrackKey(track.trackKey)
            ?: dao.getLyricsByMetaKey(track.metaKey)
        if (cached != null && (!cached.syncedLyrics.isNullOrBlank() || !cached.plainLyrics.isNullOrBlank())) {
            return@withContext runCatching { LyricsSource.valueOf(cached.source) }
                .getOrDefault(LyricsSource.LOCAL_LRC)
        }
        val sidecar = findLocalSidecarLrc(track)
        if (!sidecar.isNullOrBlank()) {
            return@withContext LyricsSource.LOCAL_LRC
        }
        null
    }

    /**
     * Resolution order:
     * 1. Local Room cache (exact trackKey, then metaKey fallback)
     * 2. Local .lrc sidecar file (direct path or MediaStore Files query)
     * 3. Online LRCLIB (/api/get then /api/search fallback) -> auto-saved locally to Room
     */
    suspend fun resolveLyricsForTrack(
        track: Track,
        forceOnlineRefresh: Boolean = false,
    ): LyricsUiState = withContext(Dispatchers.IO) {
        if (!forceOnlineRefresh) {
            val cached = dao.getLyricsByTrackKey(track.trackKey)
                ?: dao.getLyricsByMetaKey(track.metaKey)
            if (cached != null) {
                return@withContext entityToUiState(track.trackKey, cached)
            }

            // Try local sidecar .lrc file
            val localLrcRaw = findLocalSidecarLrc(track)
            if (!localLrcRaw.isNullOrBlank()) {
                val parsed = LrcParser.parse(localLrcRaw)
                val entity = LyricsEntity(
                    trackKey = track.trackKey,
                    metaKey = track.metaKey,
                    trackTitle = track.title,
                    artistName = track.artist,
                    syncedLyrics = if (parsed.lines.isNotEmpty()) localLrcRaw else null,
                    plainLyrics = if (parsed.lines.isEmpty()) localLrcRaw else null,
                    offsetMs = parsed.embeddedOffsetMs,
                    source = LyricsSource.LOCAL_LRC.name,
                )
                dao.upsertLyrics(entity)
                return@withContext entityToUiState(track.trackKey, entity)
            }
        }

        // Fetch from LRCLIB online and persist locally
        fetchFromLrcLibAndSave(track)
    }

    private suspend fun fetchFromLrcLibAndSave(track: Track): LyricsUiState {
        val cleanTitle = cleanQueryField(track.title)
        val cleanArtist = if (track.artist.contains("Tidak Diketahui", ignoreCase = true)) {
            ""
        } else {
            cleanQueryField(track.artist)
        }
        val cleanAlbum = if (track.album.contains("Tidak Diketahui", ignoreCase = true) ||
            track.album.contains("Impor Lokal", ignoreCase = true)
        ) {
            null
        } else {
            cleanQueryField(track.album)
        }
        val durationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }

        try {
            // Step A: Exact /api/get when artist is known
            if (cleanTitle.isNotEmpty() && cleanArtist.isNotEmpty()) {
                val getResponse = api.getLyrics(
                    trackName = cleanTitle,
                    artistName = cleanArtist,
                    albumName = cleanAlbum,
                    durationSeconds = durationSec,
                )
                if (getResponse.isSuccessful) {
                    val body = getResponse.body()
                    if (body != null && (!body.syncedLyrics.isNullOrBlank() || !body.plainLyrics.isNullOrBlank() || body.instrumental == true)) {
                        return persistOnlineResult(track, body)
                    }
                }
            }

            // Step B: Fallback /api/search
            val searchQuery = buildString {
                append(cleanTitle)
                if (cleanArtist.isNotEmpty()) {
                    append(" ")
                    append(cleanArtist)
                }
            }.trim()

            if (searchQuery.isEmpty()) {
                return LyricsUiState.NotFound("Judul lagu terlalu pendek untuk pencarian otomatis.")
            }

            val candidates = api.searchLyrics(query = searchQuery)
            val best = pickBestCandidate(candidates, durationSec)
            if (best != null) {
                return persistOnlineResult(track, best)
            }

            return LyricsUiState.NotFound("Lirik lokal maupun di LRCLIB belum ditemukan.")
        } catch (e: Exception) {
            return LyricsUiState.Error(
                "Gagal terhubung ke LRCLIB. Periksa koneksi internet atau impor file .lrc manual.",
            )
        }
    }

    private suspend fun persistOnlineResult(track: Track, dto: LrcLibResponseDto): LyricsUiState {
        val parsed = LrcParser.parse(dto.syncedLyrics)
        val entity = LyricsEntity(
            trackKey = track.trackKey,
            metaKey = track.metaKey,
            trackTitle = track.title,
            artistName = track.artist,
            syncedLyrics = dto.syncedLyrics,
            plainLyrics = dto.plainLyrics,
            offsetMs = parsed.embeddedOffsetMs,
            source = LyricsSource.LRCLIB.name,
            isInstrumental = dto.instrumental == true,
            lrclibId = dto.id,
        )
        dao.upsertLyrics(entity)
        return entityToUiState(track.trackKey, entity)
    }

    suspend fun searchOnlineManual(
        query: String,
        trackName: String = "",
        artistName: String = "",
    ): Result<List<OnlineLyricCandidate>> = withContext(Dispatchers.IO) {
        runCatching {
            val results = if (query.isNotBlank()) {
                api.searchLyrics(query = query.trim())
            } else {
                api.searchLyrics(
                    trackName = trackName.trim().takeIf { it.isNotEmpty() },
                    artistName = artistName.trim().takeIf { it.isNotEmpty() },
                )
            }
            results.map { dto ->
                OnlineLyricCandidate(
                    id = dto.id,
                    trackName = dto.trackName ?: "Tanpa Judul",
                    artistName = dto.artistName ?: "Tanpa Artis",
                    albumName = dto.albumName,
                    durationSec = dto.duration,
                    instrumental = dto.instrumental == true,
                    plainLyrics = dto.plainLyrics,
                    syncedLyrics = dto.syncedLyrics,
                )
            }
        }
    }

    suspend fun applyOnlineCandidate(track: Track, candidate: OnlineLyricCandidate): LyricsUiState =
        withContext(Dispatchers.IO) {
            val parsed = LrcParser.parse(candidate.syncedLyrics)
            val entity = LyricsEntity(
                trackKey = track.trackKey,
                metaKey = track.metaKey,
                trackTitle = track.title,
                artistName = track.artist,
                syncedLyrics = candidate.syncedLyrics,
                plainLyrics = candidate.plainLyrics,
                offsetMs = parsed.embeddedOffsetMs,
                source = LyricsSource.LRCLIB.name,
                isInstrumental = candidate.instrumental,
                lrclibId = candidate.id,
            )
            dao.upsertLyrics(entity)
            entityToUiState(track.trackKey, entity)
        }

    suspend fun saveManualLyrics(
        track: Track,
        rawText: String,
        offsetMs: Long,
    ): LyricsUiState = withContext(Dispatchers.IO) {
        val parsed = LrcParser.parse(rawText)
        val hasTimedLines = parsed.lines.isNotEmpty()
        val entity = LyricsEntity(
            trackKey = track.trackKey,
            metaKey = track.metaKey,
            trackTitle = track.title,
            artistName = track.artist,
            syncedLyrics = if (hasTimedLines) rawText else null,
            plainLyrics = if (!hasTimedLines) rawText.trim().takeIf { it.isNotEmpty() } else null,
            offsetMs = offsetMs,
            source = LyricsSource.MANUAL.name,
            isInstrumental = false,
        )
        dao.upsertLyrics(entity)
        entityToUiState(track.trackKey, entity)
    }

    suspend fun importLrcFromUri(track: Track, lrcUri: Uri): Result<LyricsUiState> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawContent = context.contentResolver.openInputStream(lrcUri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: error("File .lrc tidak dapat dibaca.")
                val parsed = LrcParser.parse(rawContent)
                val entity = LyricsEntity(
                    trackKey = track.trackKey,
                    metaKey = track.metaKey,
                    trackTitle = track.title,
                    artistName = track.artist,
                    syncedLyrics = if (parsed.lines.isNotEmpty()) rawContent else null,
                    plainLyrics = if (parsed.lines.isEmpty()) rawContent else null,
                    offsetMs = parsed.embeddedOffsetMs,
                    source = LyricsSource.LOCAL_LRC.name,
                )
                dao.upsertLyrics(entity)
                entityToUiState(track.trackKey, entity)
            }
        }

    suspend fun updateLyricsOffset(track: Track, newOffsetMs: Long): LyricsUiState =
        withContext(Dispatchers.IO) {
            dao.updateLyricsOffset(track.trackKey, newOffsetMs)
            val updated = dao.getLyricsByTrackKey(track.trackKey)
            if (updated != null) {
                entityToUiState(track.trackKey, updated)
            } else {
                LyricsUiState.NotFound()
            }
        }

    private fun entityToUiState(trackKey: String, entity: LyricsEntity): LyricsUiState {
        val source = runCatching { LyricsSource.valueOf(entity.source) }
            .getOrDefault(LyricsSource.LRCLIB)

        if (entity.isInstrumental && entity.syncedLyrics.isNullOrBlank() && entity.plainLyrics.isNullOrBlank()) {
            return LyricsUiState.Instrumental(source)
        }

        val parsed = LrcParser.parse(entity.syncedLyrics)
        if (parsed.lines.isEmpty() && entity.plainLyrics.isNullOrBlank()) {
            return LyricsUiState.NotFound()
        }

        return LyricsUiState.Available(
            ResolvedLyrics(
                trackKey = trackKey,
                syncedLyricsRaw = entity.syncedLyrics,
                plainLyricsRaw = entity.plainLyrics,
                lines = parsed.lines,
                offsetMs = entity.offsetMs,
                source = source,
                isInstrumental = entity.isInstrumental,
            ),
        )
    }

    private fun findLocalSidecarLrc(track: Track): String? {
        val baseName = track.displayName?.substringBeforeLast('.')?.trim()
            ?: track.title.trim()
        if (baseName.isEmpty()) return null

        // 1. Direct filesystem sidecar check (works when filePath is readable)
        if (!track.filePath.isNullOrBlank()) {
            try {
                val audioFile = File(track.filePath)
                val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
                if (lrcFile.exists() && lrcFile.canRead()) {
                    return lrcFile.readText()
                }
            } catch (_: Exception) {
            }
        }

        // 2. MediaStore Files lookup for matching "<baseName>.lrc"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val filesUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
                val projection = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DISPLAY_NAME)
                val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} = ?"
                val selectionArgs = arrayOf("$baseName.lrc")
                context.contentResolver.query(filesUri, projection, selection, selectionArgs, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID))
                            val lrcContentUri = Uri.withAppendedPath(filesUri, id.toString())
                            return context.contentResolver.openInputStream(lrcContentUri)
                                ?.bufferedReader()
                                ?.use { it.readText() }
                        }
                    }
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun pickBestCandidate(
        candidates: List<LrcLibResponseDto>,
        targetDurationSec: Int?,
    ): LrcLibResponseDto? {
        if (candidates.isEmpty()) return null
        return candidates
            .filter { !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank() || it.instrumental == true }
            .sortedWith(
                compareByDescending<LrcLibResponseDto> { !it.syncedLyrics.isNullOrBlank() }
                    .thenBy { dto ->
                        val dur = dto.duration?.toInt()
                        if (targetDurationSec != null && dur != null) abs(dur - targetDurationSec) else 999
                    },
            )
            .firstOrNull()
    }

    private fun cleanQueryField(raw: String): String {
        return raw
            .replace(Regex("""\s*\[.*?]\s*"""), " ")
            .replace(Regex("""\s*\((?:feat\.|ft\.|official|audio|lyrics|hd|hq).*?\)\s*""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
