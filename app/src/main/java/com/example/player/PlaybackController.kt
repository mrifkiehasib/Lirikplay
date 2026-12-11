package com.example.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.RepeatMode
import com.example.model.SleepTimerState
import com.example.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class PlaybackController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controller: MediaController? = null
    private var connectJob: Job? = null
    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    @Volatile
    private var highPrecisionTicker: Boolean = false

    private val knownTracks = mutableMapOf<String, Track>()

    private val _currentTrack = MutableStateFlow<Track?>(null)
    val currentTrack: StateFlow<Track?> = _currentTrack.asStateFlow()

    private val _queue = MutableStateFlow<List<Track>>(emptyList())
    val queue: StateFlow<List<Track>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPositionMs = MutableStateFlow(0L)
    val currentPositionMs: StateFlow<Long> = _currentPositionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatMode.OFF)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _sleepTimerState = MutableStateFlow<SleepTimerState>(SleepTimerState.Off)
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
            if (isPlaying) {
                startPositionTicker()
            } else {
                stopPositionTicker()
                syncPositionNow()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                _sleepTimerState.value is SleepTimerState.EndOfTrack
            ) {
                controller?.pause()
                _sleepTimerState.value = SleepTimerState.Off
            }
            syncPlayerState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED &&
                _sleepTimerState.value is SleepTimerState.EndOfTrack
            ) {
                _sleepTimerState.value = SleepTimerState.Off
            }
            syncPlayerState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                else -> RepeatMode.OFF
            }
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            syncQueueFromPlayer()
        }
    }

    fun registerTracks(tracks: List<Track>) {
        tracks.forEach { knownTracks[it.trackKey] = it }
    }

    fun ensureConnected(onReady: ((MediaController) -> Unit)? = null) {
        val existing = controller
        if (existing != null && existing.isConnected) {
            onReady?.invoke(existing)
            return
        }
        if (connectJob?.isActive == true) {
            if (onReady != null) {
                scope.launch {
                    connectJob?.join()
                    controller?.let(onReady)
                }
            }
            return
        }

        connectJob = scope.launch {
            val sessionToken = SessionToken(
                context,
                ComponentName(context, MediaPlaybackService::class.java),
            )
            val future = MediaController.Builder(context, sessionToken).buildAsync()
            val connected = suspendCancellableCoroutine<MediaController?> { cont ->
                future.addListener(
                    {
                        val result = runCatching { future.get() }.getOrNull()
                        if (cont.isActive) cont.resume(result)
                    },
                    ContextCompat.getMainExecutor(context),
                )
            }
            if (connected != null) {
                controller = connected
                connected.addListener(playerListener)
                syncPlayerState()
                if (connected.isPlaying) {
                    startPositionTicker()
                }
                onReady?.invoke(connected)
            }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        registerTracks(tracks)
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        ensureConnected { player ->
            val mediaItems = tracks.map { it.toMediaItem() }
            player.setMediaItems(mediaItems, safeIndex, 0L)
            player.prepare()
            player.play()
            syncPlayerState()
        }
    }

    fun playNext(track: Track) {
        registerTracks(listOf(track))
        ensureConnected { player ->
            if (player.mediaItemCount == 0) {
                playQueue(listOf(track), 0)
            } else {
                val insertIndex = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
                player.addMediaItem(insertIndex, track.toMediaItem())
                syncQueueFromPlayer()
            }
        }
    }

    fun addToQueue(track: Track) {
        registerTracks(listOf(track))
        ensureConnected { player ->
            if (player.mediaItemCount == 0) {
                playQueue(listOf(track), 0)
            } else {
                player.addMediaItem(track.toMediaItem())
                syncQueueFromPlayer()
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        ensureConnected { player ->
            if (index in 0 until player.mediaItemCount) {
                player.seekToDefaultPosition(index)
                player.play()
                syncPlayerState()
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        ensureConnected { player ->
            if (fromIndex in 0 until player.mediaItemCount &&
                toIndex in 0 until player.mediaItemCount &&
                fromIndex != toIndex
            ) {
                player.moveMediaItem(fromIndex, toIndex)
                syncQueueFromPlayer()
                _currentIndex.value = player.currentMediaItemIndex
            }
        }
    }

    fun removeQueueItem(index: Int) {
        ensureConnected { player ->
            if (index in 0 until player.mediaItemCount) {
                player.removeMediaItem(index)
                syncPlayerState()
            }
        }
    }

    fun clearUpcomingQueue() {
        ensureConnected { player ->
            val currentIdx = player.currentMediaItemIndex
            if (currentIdx >= 0 && player.mediaItemCount > currentIdx + 1) {
                player.removeMediaItems(currentIdx + 1, player.mediaItemCount)
                syncQueueFromPlayer()
            }
        }
    }

    fun togglePlayPause() {
        ensureConnected { player ->
            if (player.isPlaying) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekTo(0L)
                }
                player.play()
            }
        }
    }

    fun skipToNext() {
        ensureConnected { player ->
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.play()
            }
        }
    }

    fun skipToPrevious() {
        ensureConnected { player ->
            if (player.currentPosition > 3_500L) {
                player.seekTo(0L)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
                player.play()
            } else {
                player.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        ensureConnected { player ->
            val clamped = positionMs.coerceIn(0L, player.duration.coerceAtLeast(0L))
            player.seekTo(clamped)
            _currentPositionMs.value = clamped
        }
    }

    fun toggleShuffle() {
        ensureConnected { player ->
            player.shuffleModeEnabled = !player.shuffleModeEnabled
        }
    }

    fun cycleRepeatMode() {
        ensureConnected { player ->
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun startSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        val totalMs = minutes * 60_000L
        _sleepTimerState.value = SleepTimerState.Countdown(remainingMs = totalMs, totalMs = totalMs)
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _sleepTimerState.value = SleepTimerState.Countdown(remainingMs = remaining, totalMs = totalMs)
            }
            if (isActive) {
                controller?.pause()
                _sleepTimerState.value = SleepTimerState.Off
            }
        }
    }

    fun startEndOfTrackSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimerState.value = SleepTimerState.EndOfTrack
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        _sleepTimerState.value = SleepTimerState.Off
    }

    fun setHighPrecisionTicker(enabled: Boolean) {
        highPrecisionTicker = enabled
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                syncPositionNow()
                delay(if (highPrecisionTicker) 33L else 150L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    private fun syncPositionNow() {
        val player = controller ?: return
        _currentPositionMs.value = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration
        if (dur > 0L) {
            _durationMs.value = dur
        }
    }

    private fun syncPlayerState() {
        val player = controller ?: return
        syncQueueFromPlayer()
        val idx = player.currentMediaItemIndex
        _currentIndex.value = idx
        val activeItem = player.currentMediaItem
        val resolvedTrack = activeItem?.let { item ->
            knownTracks[item.mediaId] ?: item.toFallbackTrack()
        }
        _currentTrack.value = resolvedTrack
        _isPlaying.value = player.isPlaying
        _shuffleEnabled.value = player.shuffleModeEnabled
        _repeatMode.value = when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            else -> RepeatMode.OFF
        }
        val dur = player.duration
        _durationMs.value = if (dur > 0L) dur else (resolvedTrack?.durationMs ?: 0L)
        _currentPositionMs.value = player.currentPosition.coerceAtLeast(0L)
    }

    private fun syncQueueFromPlayer() {
        val player = controller ?: return
        val list = buildList {
            for (i in 0 until player.mediaItemCount) {
                val item = player.getMediaItemAt(i)
                add(knownTracks[item.mediaId] ?: item.toFallbackTrack())
            }
        }
        _queue.value = list
    }

    private fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putString("album", album)
            putLong("durationMs", durationMs)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .setExtras(extras)
            .build()

        return MediaItem.Builder()
            .setMediaId(trackKey)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }

    private fun MediaItem.toFallbackTrack(): Track {
        val meta = mediaMetadata
        val uri = localConfiguration?.uri ?: android.net.Uri.parse(mediaId)
        val duration = meta.extras?.getLong("durationMs") ?: 0L
        return Track(
            id = "media_$mediaId",
            uri = uri,
            title = meta.title?.toString() ?: "Lagu Lokal",
            artist = meta.artist?.toString() ?: "Artis Tidak Diketahui",
            album = meta.albumTitle?.toString() ?: "Album",
            durationMs = duration,
            albumArtUri = meta.artworkUri,
        )
    }
}
