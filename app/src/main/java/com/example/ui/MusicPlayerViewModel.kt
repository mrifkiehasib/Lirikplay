package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LirikPlayApp
import com.example.data.local.EqualizerPreset
import com.example.data.local.EqualizerSettings
import com.example.data.local.ThemeMode
import com.example.lyrics.LrcParser
import com.example.model.LibraryFilter
import com.example.model.LyricsUiState
import com.example.model.MainTab
import com.example.model.OnlineLyricCandidate
import com.example.model.PendingLyricsOverwrite
import com.example.model.PlaylistSummary
import com.example.model.RepeatMode
import com.example.model.SleepTimerState
import com.example.model.Track
import com.example.player.AlbumArtHelper
import com.example.player.EqualizerHardwareInfo
import com.example.ui.theme.AdaptivePalette
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlbumGroup(
    val name: String,
    val artist: String,
    val coverTrack: Track,
    val tracks: List<Track>,
)

data class ArtistGroup(
    val name: String,
    val tracks: List<Track>,
)

class MusicPlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as LirikPlayApp
    private val musicRepository = app.musicRepository
    private val lyricsRepository = app.lyricsRepository
    private val playbackController = app.playbackController
    private val prefsStore = app.userPreferencesStore
    private val equalizerManager = app.equalizerManager

    private val mediaStoreTracks = MutableStateFlow<List<Track>>(emptyList())
    private val importedTracks = musicRepository.observeImportedTracks()

    val themeMode: StateFlow<ThemeMode> = prefsStore.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val equalizerHardwareInfo: StateFlow<EqualizerHardwareInfo> = equalizerManager.hardwareInfo

    private val _equalizerSettings = MutableStateFlow(EqualizerSettings())
    val equalizerSettings: StateFlow<EqualizerSettings> = _equalizerSettings.asStateFlow()

    val allTracks: StateFlow<List<Track>> = combine(mediaStoreTracks, importedTracks) { ms, imp ->
        val seen = HashSet<String>(ms.size + imp.size)
        buildList {
            ms.forEach { if (seen.add(it.trackKey)) add(it) }
            imp.forEach { if (seen.add(it.trackKey)) add(it) }
        }.sortedBy { it.title.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tracksWithLyrics: StateFlow<Set<String>> = lyricsRepository.observeTracksWithLyrics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    val playlists: StateFlow<List<PlaylistSummary>> = musicRepository.observePlaylists(allTracks)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(MainTab.LIBRARY)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _libraryFilter = MutableStateFlow(LibraryFilter.SONGS)
    val libraryFilter: StateFlow<LibraryFilter> = _libraryFilter.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(false)
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    @OptIn(FlowPreview::class)
    val filteredTracks: StateFlow<List<Track>> = combine(
        allTracks,
        _searchQuery.debounce(120L),
    ) { tracks, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) {
            tracks
        } else {
            tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albumGroups: StateFlow<List<AlbumGroup>> = filteredTracks.map { tracks ->
        tracks.groupBy { it.album }
            .entries
            .map { (album, list) ->
                AlbumGroup(
                    name = album,
                    artist = list.first().artist,
                    coverTrack = list.first(),
                    tracks = list,
                )
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artistGroups: StateFlow<List<ArtistGroup>> = filteredTracks.map { tracks ->
        tracks.groupBy { it.artist }
            .entries
            .map { (artist, list) ->
                ArtistGroup(name = artist, tracks = list)
            }
            .sortedBy { it.name.lowercase() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    val selectedPlaylistId: StateFlow<Long?> = _selectedPlaylistId.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val selectedPlaylistTracks: StateFlow<List<Track>> = _selectedPlaylistId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else musicRepository.observePlaylistTracks(id, allTracks)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Playback State (high-frequency position isolated for targeted recomposition)
    val currentTrack: StateFlow<Track?> = playbackController.currentTrack
    val queue: StateFlow<List<Track>> = playbackController.queue
    val currentQueueIndex: StateFlow<Int> = playbackController.currentIndex
    val isPlaying: StateFlow<Boolean> = playbackController.isPlaying
    val currentPositionMs: StateFlow<Long> = playbackController.currentPositionMs
    val durationMs: StateFlow<Long> = playbackController.durationMs
    val shuffleEnabled: StateFlow<Boolean> = playbackController.shuffleEnabled
    val repeatMode: StateFlow<RepeatMode> = playbackController.repeatMode
    val sleepTimerState: StateFlow<SleepTimerState> = playbackController.sleepTimerState

    // Lyrics & Adaptive Theme State
    private val _lyricsUiState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsUiState: StateFlow<LyricsUiState> = _lyricsUiState.asStateFlow()

    private val _adaptivePalette = MutableStateFlow(AdaptivePalette())
    val adaptivePalette: StateFlow<AdaptivePalette> = _adaptivePalette.asStateFlow()

    val activeLyricIndex: StateFlow<Int> = combine(
        _lyricsUiState,
        currentPositionMs,
    ) { state, pos ->
        val available = state as? LyricsUiState.Available ?: return@combine -1
        if (!available.lyrics.isSynced) return@combine -1
        LrcParser.findActiveLineIndex(
            lines = available.lyrics.lines,
            positionMs = pos,
            offsetMs = available.lyrics.offsetMs,
        )
    }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1)

    // Sheet / Modal State
    private val _isPlayerExpanded = MutableStateFlow(false)
    val isPlayerExpanded: StateFlow<Boolean> = _isPlayerExpanded.asStateFlow()

    private val _showLyricsSearchForTrack = MutableStateFlow<Track?>(null)
    val showLyricsSearchForTrack: StateFlow<Track?> = _showLyricsSearchForTrack.asStateFlow()

    private val _showLyricsEditorForTrack = MutableStateFlow<Track?>(null)
    val showLyricsEditorForTrack: StateFlow<Track?> = _showLyricsEditorForTrack.asStateFlow()

    private val _pendingLyricsOverwrite = MutableStateFlow<PendingLyricsOverwrite?>(null)
    val pendingLyricsOverwrite: StateFlow<PendingLyricsOverwrite?> = _pendingLyricsOverwrite.asStateFlow()

    // Online Manual Search State
    private val _onlineSearchResults = MutableStateFlow<List<OnlineLyricCandidate>>(emptyList())
    val onlineSearchResults: StateFlow<List<OnlineLyricCandidate>> = _onlineSearchResults.asStateFlow()

    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    private val _onlineSearchError = MutableStateFlow<String?>(null)
    val onlineSearchError: StateFlow<String?> = _onlineSearchError.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>()
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private var lyricsResolveJob: Job? = null
    private var paletteJob: Job? = null
    private var eqPersistJob: Job? = null

    init {
        viewModelScope.launch {
            prefsStore.equalizerSettings.collect { saved ->
                _equalizerSettings.value = saved
                equalizerManager.applySettings(saved)
            }
        }

        viewModelScope.launch {
            allTracks.collect { tracks ->
                playbackController.registerTracks(tracks)
            }
        }

        viewModelScope.launch {
            currentTrack
                .map { it?.trackKey }
                .distinctUntilChanged()
                .collect { key ->
                    val track = currentTrack.value
                    if (track == null || key == null) {
                        _lyricsUiState.value = LyricsUiState.Idle
                        _adaptivePalette.value = AdaptivePalette()
                    } else {
                        resolveLyricsFor(track, forceOnlineRefresh = false)
                        extractPaletteFor(track)
                    }
                }
        }
    }

    // Theme switching
    fun cycleThemeMode() {
        val next = themeMode.value.next()
        viewModelScope.launch {
            prefsStore.setThemeMode(next)
            _snackbarEvents.emit("Tema: ${next.label}")
        }
    }

    // Equalizer actions
    fun toggleEqualizerEnabled(enabled: Boolean) {
        updateEqualizer(_equalizerSettings.value.copy(enabled = enabled), immediatePersist = true)
    }

    fun selectEqualizerPreset(preset: EqualizerPreset) {
        val updated = if (preset == EqualizerPreset.CUSTOM) {
            _equalizerSettings.value.copy(enabled = true, preset = preset)
        } else {
            _equalizerSettings.value.copy(
                enabled = true,
                preset = preset,
                bandLevelsMb = preset.bandOffsetsMb,
            )
        }
        updateEqualizer(updated, immediatePersist = true)
    }

    fun updateEqualizerBand(bandIndex: Int, levelMb: Int) {
        val current = _equalizerSettings.value
        val bands = current.bandLevelsMb.toMutableList()
        while (bands.size <= bandIndex) bands.add(0)
        bands[bandIndex] = levelMb
        updateEqualizer(
            current.copy(
                enabled = true,
                preset = EqualizerPreset.CUSTOM,
                bandLevelsMb = bands,
            ),
            immediatePersist = false,
        )
    }

    fun updateBassBoost(strength: Int) {
        updateEqualizer(
            _equalizerSettings.value.copy(
                enabled = true,
                bassBoostStrength = strength.coerceIn(0, 1000),
            ),
            immediatePersist = false,
        )
    }

    fun updateVirtualizer(strength: Int) {
        updateEqualizer(
            _equalizerSettings.value.copy(
                enabled = true,
                virtualizerStrength = strength.coerceIn(0, 1000),
            ),
            immediatePersist = false,
        )
    }

    fun resetEqualizer() {
        updateEqualizer(
            EqualizerSettings(
                enabled = _equalizerSettings.value.enabled,
                preset = EqualizerPreset.FLAT,
                bandLevelsMb = EqualizerPreset.FLAT.bandOffsetsMb,
                bassBoostStrength = 0,
                virtualizerStrength = 0,
            ),
            immediatePersist = true,
        )
    }

    private fun updateEqualizer(newSettings: EqualizerSettings, immediatePersist: Boolean) {
        _equalizerSettings.value = newSettings
        equalizerManager.applySettings(newSettings)
        eqPersistJob?.cancel()
        eqPersistJob = viewModelScope.launch {
            if (!immediatePersist) delay(250L)
            prefsStore.saveEqualizerSettings(newSettings)
        }
    }

    fun onAudioPermissionResult(granted: Boolean) {
        _hasAudioPermission.value = granted
        if (granted) {
            scanLibrary()
        }
    }

    fun scanLibrary() {
        viewModelScope.launch {
            _isScanning.value = true
            val scanned = musicRepository.scanDeviceMediaStore()
            mediaStoreTracks.value = scanned
            _isScanning.value = false
        }
    }

    fun importManualAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val count = musicRepository.importAudioUris(uris)
            if (count > 0) {
                _snackbarEvents.emit("$count file audio ditambahkan ke pustaka")
            }
        }
    }

    fun removeImportedTrack(track: Track) {
        viewModelScope.launch {
            musicRepository.removeImportedTrack(track)
            _snackbarEvents.emit("Lagu dihapus dari daftar impor")
        }
    }

    fun setSelectedTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun setLibraryFilter(filter: LibraryFilter) {
        _libraryFilter.value = filter
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openPlaylist(playlistId: Long?) {
        _selectedPlaylistId.value = playlistId
    }

    fun setPlayerExpanded(expanded: Boolean) {
        _isPlayerExpanded.value = expanded
        playbackController.setHighPrecisionTicker(expanded)
    }

    // Playback Actions
    fun playTrackList(tracks: List<Track>, startIndex: Int) {
        playbackController.playQueue(tracks, startIndex)
    }

    fun shuffleAllTracks(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        playbackController.playQueue(shuffled, 0)
        setPlayerExpanded(true)
    }

    fun playNext(track: Track) {
        playbackController.playNext(track)
        viewModelScope.launch { _snackbarEvents.emit("Akan diputar berikutnya: ${track.title}") }
    }

    fun addToQueue(track: Track) {
        playbackController.addToQueue(track)
        viewModelScope.launch { _snackbarEvents.emit("Ditambahkan ke antrean: ${track.title}") }
    }

    fun jumpToQueueIndex(index: Int) = playbackController.jumpToQueueIndex(index)
    fun moveQueueItem(from: Int, to: Int) = playbackController.moveQueueItem(from, to)
    fun removeQueueItem(index: Int) = playbackController.removeQueueItem(index)
    fun clearUpcomingQueue() = playbackController.clearUpcomingQueue()
    fun togglePlayPause() = playbackController.togglePlayPause()
    fun skipToNext() = playbackController.skipToNext()
    fun skipToPrevious() = playbackController.skipToPrevious()
    fun seekTo(ms: Long) = playbackController.seekTo(ms)
    fun toggleShuffle() = playbackController.toggleShuffle()
    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    // Sleep Timer
    fun startSleepTimer(minutes: Int) {
        playbackController.startSleepTimer(minutes)
        viewModelScope.launch { _snackbarEvents.emit("Timer tidur aktif: $minutes menit") }
    }

    fun startEndOfTrackSleepTimer() {
        playbackController.startEndOfTrackSleepTimer()
        viewModelScope.launch { _snackbarEvents.emit("Pemutaran akan berhenti setelah lagu ini") }
    }

    fun cancelSleepTimer() {
        playbackController.cancelSleepTimer()
        viewModelScope.launch { _snackbarEvents.emit("Timer tidur dibatalkan") }
    }

    // Lyrics Resolution, Overwrite Protection & Editing
    fun retryAutoLyrics(forceOnline: Boolean = true) {
        val track = currentTrack.value ?: return
        if (!forceOnline) {
            resolveLyricsFor(track, forceOnlineRefresh = false)
            return
        }
        viewModelScope.launch {
            val existingSource = lyricsRepository.getExistingLocalLyricsSource(track)
            if (existingSource != null) {
                _pendingLyricsOverwrite.value = PendingLyricsOverwrite(
                    track = track,
                    existingSource = existingSource,
                    candidate = null,
                    isRefreshOnline = true,
                )
            } else {
                resolveLyricsFor(track, forceOnlineRefresh = true)
            }
        }
    }

    private fun resolveLyricsFor(track: Track, forceOnlineRefresh: Boolean) {
        lyricsResolveJob?.cancel()
        lyricsResolveJob = viewModelScope.launch {
            _lyricsUiState.value = LyricsUiState.Loading(
                if (forceOnlineRefresh) "Mencari lirik terbaru di LRCLIB…"
                else "Memeriksa lirik lokal & LRCLIB…",
            )
            val result = lyricsRepository.resolveLyricsForTrack(track, forceOnlineRefresh)
            if (currentTrack.value?.trackKey == track.trackKey) {
                _lyricsUiState.value = result
            }
        }
    }

    private fun extractPaletteFor(track: Track) {
        paletteJob?.cancel()
        paletteJob = viewModelScope.launch {
            val palette = AlbumArtHelper.extractAdaptivePalette(app, track)
            if (currentTrack.value?.trackKey == track.trackKey) {
                _adaptivePalette.value = palette
            }
        }
    }

    fun openLyricsSearch(track: Track) {
        _showLyricsSearchForTrack.value = track
        _onlineSearchResults.value = emptyList()
        _onlineSearchError.value = null
        val initialQuery = buildString {
            append(track.title)
            if (!track.artist.contains("Tidak Diketahui", ignoreCase = true)) {
                append(" ")
                append(track.artist)
            }
        }
        searchOnlineLyrics(initialQuery)
    }

    fun dismissLyricsSearch() {
        _showLyricsSearchForTrack.value = null
    }

    fun searchOnlineLyrics(query: String, trackName: String = "", artistName: String = "") {
        if (query.isBlank() && trackName.isBlank()) return
        viewModelScope.launch {
            _isSearchingOnline.value = true
            _onlineSearchError.value = null
            val result = lyricsRepository.searchOnlineManual(query, trackName, artistName)
            _isSearchingOnline.value = false
            result.onSuccess { list ->
                _onlineSearchResults.value = list
                if (list.isEmpty()) {
                    _onlineSearchError.value = "Tidak ada hasil lirik untuk pencarian ini."
                }
            }.onFailure {
                _onlineSearchError.value = "Koneksi ke LRCLIB gagal. Coba lagi nanti."
            }
        }
    }

    fun requestApplyOnlineCandidate(track: Track, candidate: OnlineLyricCandidate) {
        viewModelScope.launch {
            val existingSource = lyricsRepository.getExistingLocalLyricsSource(track)
            if (existingSource != null) {
                _pendingLyricsOverwrite.value = PendingLyricsOverwrite(
                    track = track,
                    existingSource = existingSource,
                    candidate = candidate,
                    isRefreshOnline = false,
                )
            } else {
                applyOnlineCandidateConfirmed(track, candidate)
            }
        }
    }

    fun confirmPendingLyricsOverwrite() {
        val pending = _pendingLyricsOverwrite.value ?: return
        _pendingLyricsOverwrite.value = null
        if (pending.isRefreshOnline) {
            resolveLyricsFor(pending.track, forceOnlineRefresh = true)
        } else if (pending.candidate != null) {
            viewModelScope.launch {
                applyOnlineCandidateConfirmed(pending.track, pending.candidate)
            }
        }
    }

    fun dismissPendingLyricsOverwrite() {
        _pendingLyricsOverwrite.value = null
        viewModelScope.launch {
            _snackbarEvents.emit("Lirik lokal dipertahankan")
        }
    }

    private suspend fun applyOnlineCandidateConfirmed(track: Track, candidate: OnlineLyricCandidate) {
        val resolved = lyricsRepository.applyOnlineCandidate(track, candidate)
        if (currentTrack.value?.trackKey == track.trackKey) {
            _lyricsUiState.value = resolved
        }
        _showLyricsSearchForTrack.value = null
        _snackbarEvents.emit("Lirik online disimpan & menggantikan lirik lokal")
    }

    fun importLrcFile(track: Track, lrcUri: Uri) {
        viewModelScope.launch {
            val result = lyricsRepository.importLrcFromUri(track, lrcUri)
            result.onSuccess { resolved ->
                if (currentTrack.value?.trackKey == track.trackKey) {
                    _lyricsUiState.value = resolved
                }
                _showLyricsSearchForTrack.value = null
                _snackbarEvents.emit("File .lrc berhasil diimpor & disimpan lokal")
            }.onFailure {
                _snackbarEvents.emit("Gagal membaca file .lrc")
            }
        }
    }

    fun openLyricsEditor(track: Track) {
        _showLyricsEditorForTrack.value = track
    }

    fun dismissLyricsEditor() {
        _showLyricsEditorForTrack.value = null
    }

    fun saveEditedLyrics(track: Track, rawText: String, offsetMs: Long) {
        viewModelScope.launch {
            val resolved = lyricsRepository.saveManualLyrics(track, rawText, offsetMs)
            if (currentTrack.value?.trackKey == track.trackKey) {
                _lyricsUiState.value = resolved
            }
            _showLyricsEditorForTrack.value = null
            _snackbarEvents.emit("Perubahan lirik & waktu disimpan secara lokal")
        }
    }

    // Playlists
    fun createPlaylist(name: String, initialTrack: Track? = null) {
        viewModelScope.launch {
            val id = musicRepository.createPlaylist(name)
            if (id > 0 && initialTrack != null) {
                musicRepository.addTrackToPlaylist(id, initialTrack)
            }
            _snackbarEvents.emit("Daftar putar \"$name\" dibuat")
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            musicRepository.renamePlaylist(playlistId, newName)
            _snackbarEvents.emit("Daftar putar diperbarui")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            if (_selectedPlaylistId.value == playlistId) {
                _selectedPlaylistId.value = null
            }
            musicRepository.deletePlaylist(playlistId)
            _snackbarEvents.emit("Daftar putar dihapus")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            musicRepository.addTrackToPlaylist(playlistId, track)
            _snackbarEvents.emit("Ditambahkan ke daftar putar")
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            musicRepository.removeTrackFromPlaylist(playlistId, track)
        }
    }
}
