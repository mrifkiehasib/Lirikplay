package com.example.model

import android.net.Uri

enum class TrackSource {
    MEDIA_STORE,
    MANUAL_SAF,
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

enum class LibraryFilter {
    SONGS,
    ALBUMS,
    ARTISTS,
}

enum class MainTab {
    LIBRARY,
    PLAYLISTS,
}

data class Track(
    val id: String,
    val uri: Uri,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val albumArtUri: Uri? = null,
    val filePath: String? = null,
    val displayName: String? = null,
    val source: TrackSource = TrackSource.MEDIA_STORE,
) {
    val trackKey: String get() = uri.toString()
    val metaKey: String
        get() = "${title.trim().lowercase()}|${artist.trim().lowercase()}"
}

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val trackCount: Int,
    val coverUri: Uri? = null,
    val createdAt: Long,
)

enum class SleepTimerPreset(val minutes: Int, val label: String) {
    MIN_10(10, "10 menit"),
    MIN_15(15, "15 menit"),
    MIN_30(30, "30 menit"),
    MIN_45(45, "45 menit"),
    MIN_60(60, "60 menit"),
}

sealed interface SleepTimerState {
    data object Off : SleepTimerState
    data class Countdown(val remainingMs: Long, val totalMs: Long) : SleepTimerState
    data object EndOfTrack : SleepTimerState
}
