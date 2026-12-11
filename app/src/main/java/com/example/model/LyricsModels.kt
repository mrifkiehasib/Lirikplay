package com.example.model

enum class LyricsSource(val displayLabel: String) {
    LOCAL_LRC("LRC Lokal"),
    EMBEDDED("Metadata Lagu"),
    LRCLIB("LRCLIB • Tersimpan Offline"),
    MANUAL("Diedit Manual"),
}

data class WordToken(
    val startMs: Long,
    val endMs: Long,
    val text: String,
)

data class LyricLine(
    val timestampMs: Long,
    val text: String,
    val words: List<WordToken> = emptyList(),
) {
    val isWordSynced: Boolean get() = words.isNotEmpty()
}

data class ResolvedLyrics(
    val trackKey: String,
    val syncedLyricsRaw: String?,
    val plainLyricsRaw: String?,
    val lines: List<LyricLine>,
    val offsetMs: Long = 0L,
    val source: LyricsSource,
    val isInstrumental: Boolean = false,
) {
    val isSynced: Boolean get() = lines.isNotEmpty()
    val hasWordSync: Boolean get() = lines.any { it.isWordSynced }
}

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data class Loading(val statusText: String = "Mencari lirik lokal & online…") : LyricsUiState
    data class Available(val lyrics: ResolvedLyrics) : LyricsUiState
    data class Instrumental(val source: LyricsSource) : LyricsUiState
    data class NotFound(val reason: String = "Lirik belum ditemukan untuk lagu ini.") : LyricsUiState
    data class Error(val message: String) : LyricsUiState
}

data class OnlineLyricCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String?,
    val durationSec: Double?,
    val instrumental: Boolean,
    val plainLyrics: String?,
    val syncedLyrics: String?,
) {
    val hasSynced: Boolean get() = !syncedLyrics.isNullOrBlank()
}

data class PendingLyricsOverwrite(
    val track: Track,
    val existingSource: LyricsSource,
    val candidate: OnlineLyricCandidate? = null,
    val isRefreshOnline: Boolean = false,
)
