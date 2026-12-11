package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ThemeMode
import com.example.lyrics.LrcParser
import com.example.model.LyricLine
import com.example.model.LyricsUiState
import com.example.model.RepeatMode
import com.example.model.SleepTimerState
import com.example.model.Track
import com.example.ui.components.TrackArtwork
import com.example.ui.theme.LocalAdaptivePalette
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.flow.StateFlow

@Composable
fun NowPlayingSheet(
    track: Track,
    isPlaying: Boolean,
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    sleepTimerState: SleepTimerState,
    equalizerActive: Boolean,
    themeMode: ThemeMode,
    lyricsUiState: LyricsUiState,
    activeLyricIndex: Int,
    onCollapse: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAddToPlaylist: () -> Unit,
    onOpenLyricsSearch: () -> Unit,
    onOpenLyricsEditor: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onImportLrcFile: () -> Unit,
    onRetryAutoLyrics: () -> Unit,
) {
    BackHandler(onBack = onCollapse)

    val adaptive = LocalAdaptivePalette.current
    var showFullLyricsMobile by remember { mutableStateOf(true) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        adaptive.ambientTop,
                        adaptive.ambientBottom,
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with Theme Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("collapse_player_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Tutup pemutar",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(30.dp),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "SEDANG DIPUTAR",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.2.sp,
                    )
                    Text(
                        text = track.album,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    ThemeToggleButton(
                        themeMode = themeMode,
                        onClick = onCycleThemeMode,
                        testTag = "player_theme_toggle",
                    )
                    IconButton(
                        onClick = onOpenAddToPlaylist,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("player_add_playlist_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            contentDescription = "Tambah ke daftar putar",
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }

            // Responsive Body
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val isWideLayout = maxWidth >= 700.dp

                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(0.46f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AnimatedContent(
                                targetState = track,
                                transitionSpec = {
                                    fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                        fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                                },
                                label = "wideArtworkTransition",
                            ) { current ->
                                TrackArtwork(
                                    track = current,
                                    contentDescription = "Sampul ${current.title}",
                                    modifier = Modifier
                                        .widthIn(max = 320.dp)
                                        .fillMaxWidth(0.85f)
                                        .aspectRatio(1f),
                                    shape = RoundedCornerShape(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            TrackTitleAndArtist(track = track, centered = true)
                            Spacer(modifier = Modifier.height(16.dp))
                            PlaybackControlsSection(
                                isPlaying = isPlaying,
                                positionFlow = positionFlow,
                                durationMs = durationMs,
                                shuffleEnabled = shuffleEnabled,
                                repeatMode = repeatMode,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onSeekTo = onSeekTo,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat,
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(0.54f)
                                .fillMaxHeight()
                                .padding(bottom = 12.dp),
                            shape = RoundedCornerShape(24.dp),
                            color = adaptive.glassSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            LyricsPanel(
                                lyricsUiState = lyricsUiState,
                                activeLyricIndex = activeLyricIndex,
                                positionFlow = positionFlow,
                                onSeekToLine = onSeekTo,
                                onOpenSearch = onOpenLyricsSearch,
                                onOpenEditor = onOpenLyricsEditor,
                                onImportLrc = onImportLrcFile,
                                onRetryAuto = onRetryAutoLyrics,
                            )
                        }
                    }
                } else {
                    // Compact Portrait Layout
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 20.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = adaptive.glassSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            ) {
                                Row(modifier = Modifier.padding(4.dp)) {
                                    ModePill(
                                        selected = !showFullLyricsMobile,
                                        label = "Pemutar",
                                        onClick = { showFullLyricsMobile = false },
                                        testTag = "mode_pill_player",
                                    )
                                    ModePill(
                                        selected = showFullLyricsMobile,
                                        label = "Lirik Real-Time",
                                        onClick = { showFullLyricsMobile = true },
                                        testTag = "mode_pill_lyrics",
                                    )
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = showFullLyricsMobile,
                            transitionSpec = {
                                fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                    fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                            },
                            label = "playerVsLyricsMode",
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) { lyricsMode ->
                            if (lyricsMode) {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        TrackArtwork(
                                            track = track,
                                            contentDescription = track.title,
                                            modifier = Modifier.size(48.dp),
                                            shape = RoundedCornerShape(10.dp),
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onBackground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = track.artist,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                        shape = RoundedCornerShape(22.dp),
                                        color = adaptive.glassSurface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    ) {
                                        LyricsPanel(
                                            lyricsUiState = lyricsUiState,
                                            activeLyricIndex = activeLyricIndex,
                                            positionFlow = positionFlow,
                                            onSeekToLine = onSeekTo,
                                            onOpenSearch = onOpenLyricsSearch,
                                            onOpenEditor = onOpenLyricsEditor,
                                            onImportLrc = onImportLrcFile,
                                            onRetryAuto = onRetryAutoLyrics,
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    AnimatedContent(
                                        targetState = track,
                                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                                        label = "portraitArtworkTransition",
                                    ) { current ->
                                        TrackArtwork(
                                            track = current,
                                            contentDescription = "Sampul ${current.title}",
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .widthIn(max = 310.dp)
                                                .fillMaxWidth(0.86f)
                                                .aspectRatio(1f),
                                            shape = RoundedCornerShape(24.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(18.dp))
                                    TrackTitleAndArtist(track = track, centered = false)
                                    Spacer(modifier = Modifier.height(10.dp))

                                    val activeText = (lyricsUiState as? LyricsUiState.Available)?.let { avail ->
                                        if (avail.lyrics.isSynced && activeLyricIndex in avail.lyrics.lines.indices) {
                                            avail.lyrics.lines[activeLyricIndex].text
                                        } else null
                                    }
                                    if (activeText != null) {
                                        Surface(
                                            onClick = { showFullLyricsMobile = true },
                                            shape = RoundedCornerShape(14.dp),
                                            color = adaptive.accent.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, adaptive.accent.copy(alpha = 0.30f)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Lyrics,
                                                    contentDescription = null,
                                                    tint = adaptive.accent,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = activeText,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        PlaybackControlsSection(
                            isPlaying = isPlaying,
                            positionFlow = positionFlow,
                            durationMs = durationMs,
                            shuffleEnabled = shuffleEnabled,
                            repeatMode = repeatMode,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious,
                            onSeekTo = onSeekTo,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat,
                        )
                    }
                }
            }

            // Bottom utility bar: Antrean, Timer, Cari Lirik, Equalizer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UtilityActionButton(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Antrean",
                    active = false,
                    onClick = onOpenQueue,
                    testTag = "player_queue_button",
                )
                val timerLabel = when (sleepTimerState) {
                    SleepTimerState.Off -> "Timer"
                    SleepTimerState.EndOfTrack -> "Akhir Lagu"
                    is SleepTimerState.Countdown -> LrcParser.formatDuration(sleepTimerState.remainingMs)
                }
                UtilityActionButton(
                    icon = Icons.Rounded.Bedtime,
                    label = timerLabel,
                    active = sleepTimerState !is SleepTimerState.Off,
                    onClick = onOpenSleepTimer,
                    testTag = "player_sleep_timer_button",
                )
                UtilityActionButton(
                    icon = Icons.Rounded.Search,
                    label = "Cari Lirik",
                    active = false,
                    onClick = onOpenLyricsSearch,
                    testTag = "player_search_lyrics_button",
                )
                UtilityActionButton(
                    icon = Icons.Rounded.Tune,
                    label = "Equalizer",
                    active = equalizerActive,
                    onClick = onOpenEqualizer,
                    testTag = "player_equalizer_button",
                )
            }
        }
    }
}

@Composable
private fun ModePill(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val adaptive = LocalAdaptivePalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) adaptive.accent else Color.Transparent,
        modifier = Modifier.testTag(testTag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun TrackTitleAndArtist(
    track: Track,
    centered: Boolean,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Text(
            text = track.title,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = track.artist,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        )
    }
}

@Composable
private fun PlaybackControlsSection(
    isPlaying: Boolean,
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    val adaptive = LocalAdaptivePalette.current

    Column(modifier = Modifier.fillMaxWidth()) {
        SeekProgressBar(
            positionFlow = positionFlow,
            durationMs = durationMs,
            onSeekTo = onSeekTo,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("player_shuffle_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Mode Acak",
                    tint = if (shuffleEnabled) adaptive.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(
                onClick = onSkipPrevious,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("player_prev_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Sebelumnya",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(34.dp),
                )
            }
            Surface(
                shape = CircleShape,
                color = adaptive.accent,
                modifier = Modifier.size(66.dp),
                shadowElevation = 8.dp,
            ) {
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("player_play_pause_button"),
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Jeda" else "Putar",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(36.dp),
                    )
                }
            }
            IconButton(
                onClick = onSkipNext,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("player_next_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Berikutnya",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(34.dp),
                )
            }
            IconButton(
                onClick = onCycleRepeat,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("player_repeat_button"),
            ) {
                Icon(
                    imageVector = if (repeatMode == RepeatMode.ONE) {
                        Icons.Rounded.RepeatOne
                    } else {
                        Icons.Rounded.Repeat
                    },
                    contentDescription = "Mode Ulang",
                    tint = if (repeatMode != RepeatMode.OFF) adaptive.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SeekProgressBar(
    positionFlow: StateFlow<Long>,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
) {
    val positionMs by positionFlow.collectAsStateWithLifecycle()
    val adaptive = LocalAdaptivePalette.current
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val sliderValue = if (isDragging) {
        dragFraction
    } else {
        (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val displayedPosition = if (isDragging) {
        (dragFraction * safeDuration).toLong()
    } else {
        positionMs
    }

    Slider(
        value = sliderValue,
        onValueChange = { fraction ->
            isDragging = true
            dragFraction = fraction
        },
        onValueChangeFinished = {
            isDragging = false
            onSeekTo((dragFraction * safeDuration).toLong())
        },
        colors = SliderDefaults.colors(
            thumbColor = adaptive.accent,
            activeTrackColor = adaptive.accent,
            inactiveTrackColor = MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("player_seek_slider"),
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = LrcParser.formatDuration(displayedPosition),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = LrcParser.formatDuration(durationMs),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun LyricsPanel(
    lyricsUiState: LyricsUiState,
    activeLyricIndex: Int,
    positionFlow: StateFlow<Long>,
    onSeekToLine: (Long) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenEditor: () -> Unit,
    onImportLrc: () -> Unit,
    onRetryAuto: () -> Unit,
) {
    val adaptive = LocalAdaptivePalette.current
    val listState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize()) {
        val sourceText = when (lyricsUiState) {
            is LyricsUiState.Available -> buildString {
                append(lyricsUiState.lyrics.source.displayLabel)
                if (lyricsUiState.lyrics.hasWordSync) {
                    append(" • Word-Sync")
                }
                if (lyricsUiState.lyrics.offsetMs != 0L) {
                    append(" • ${LrcParser.formatOffset(lyricsUiState.lyrics.offsetMs)}")
                }
            }
            is LyricsUiState.Loading -> lyricsUiState.statusText
            is LyricsUiState.Instrumental -> "Trek Instrumental"
            is LyricsUiState.NotFound -> "Lirik belum tersedia"
            is LyricsUiState.Error -> "Offline / Gagal memuat"
            LyricsUiState.Idle -> "Menunggu lagu"
        }

        // Header with Edit Lirik, Refresh Online, and Import .LRC
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = adaptive.accent.copy(alpha = 0.14f),
            ) {
                Text(
                    text = sourceText,
                    style = MaterialTheme.typography.labelSmall,
                    color = adaptive.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(
                    onClick = onOpenEditor,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("lyrics_header_edit_button"),
                ) {
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "Edit Lirik & Waktu",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onRetryAuto,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("lyrics_header_refresh_button"),
                ) {
                    Icon(
                        Icons.Rounded.CloudSync,
                        contentDescription = "Segarkan lirik LRCLIB",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = onImportLrc,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("lyrics_header_import_button"),
                ) {
                    Icon(
                        Icons.Rounded.UploadFile,
                        contentDescription = "Impor file .lrc",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            AnimatedContent(
                targetState = lyricsUiState,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "lyricsContentState",
            ) { state ->
                when (state) {
                    LyricsUiState.Idle -> Unit
                    is LyricsUiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = adaptive.accent)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = state.statusText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    is LyricsUiState.Instrumental -> {
                        LyricsFallbackView(
                            title = "Lagu Instrumental",
                            subtitle = "Trek ini ditandai sebagai musik instrumental tanpa vokal.",
                            onOpenSearch = onOpenSearch,
                            onImportLrc = onImportLrc,
                            onOpenEditor = onOpenEditor,
                        )
                    }

                    is LyricsUiState.NotFound -> {
                        LyricsFallbackView(
                            title = "Lirik Belum Ditemukan",
                            subtitle = state.reason,
                            onOpenSearch = onOpenSearch,
                            onImportLrc = onImportLrc,
                            onOpenEditor = onOpenEditor,
                        )
                    }

                    is LyricsUiState.Error -> {
                        LyricsFallbackView(
                            title = "Tidak Terhubung ke LRCLIB",
                            subtitle = state.message,
                            onOpenSearch = onOpenSearch,
                            onImportLrc = onImportLrc,
                            onOpenEditor = onOpenEditor,
                        )
                    }

                    is LyricsUiState.Available -> {
                        val lyrics = state.lyrics
                        if (lyrics.isSynced) {
                            LaunchedEffect(activeLyricIndex) {
                                if (activeLyricIndex >= 0 && activeLyricIndex < lyrics.lines.size) {
                                    listState.animateScrollToItem(
                                        index = activeLyricIndex,
                                        scrollOffset = -180,
                                    )
                                }
                            }

                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("synced_lyrics_list"),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 32.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                itemsIndexed(lyrics.lines) { index, line ->
                                    val isCurrent = index == activeLyricIndex
                                    val isPast = activeLyricIndex > index
                                    val scale by animateFloatAsState(
                                        targetValue = if (isCurrent) 1.04f else 1.0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                        label = "lyricLineScale",
                                    )
                                    val baseColor by animateColorAsState(
                                        targetValue = when {
                                            isCurrent -> MaterialTheme.colorScheme.onBackground
                                            isPast -> adaptive.mutedText
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                                        },
                                        label = "lyricLineColor",
                                    )

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                val targetMs = (line.timestampMs + lyrics.offsetMs).coerceAtLeast(0L)
                                                onSeekToLine(targetMs)
                                            }
                                            .background(
                                                if (isCurrent) adaptive.accent.copy(alpha = 0.14f)
                                                else Color.Transparent,
                                            )
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        if (isCurrent && line.isWordSynced) {
                                            KaraokeWordLine(
                                                line = line,
                                                offsetMs = lyrics.offsetMs,
                                                positionFlow = positionFlow,
                                                activeAccent = adaptive.accent,
                                                sungColor = MaterialTheme.colorScheme.onBackground,
                                                unsungColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.50f),
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                },
                                            )
                                        } else {
                                            Text(
                                                text = line.text.ifBlank { "♪ ♪ ♪" },
                                                fontFamily = OutfitFontFamily,
                                                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = if (isCurrent) 22.sp else 18.sp,
                                                lineHeight = if (isCurrent) 30.sp else 26.sp,
                                                color = baseColor,
                                                modifier = Modifier.graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Unsynced plain lyrics fallback
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.padding(bottom = 14.dp),
                                ) {
                                    Text(
                                        text = "Lirik teks biasa (tanpa cap waktu). Gunakan Edit Lirik untuk menyinkronkan waktu.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                                Text(
                                    text = lyrics.plainLyricsRaw.orEmpty(),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontSize = 18.sp,
                                        lineHeight = 28.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KaraokeWordLine(
    line: LyricLine,
    offsetMs: Long,
    positionFlow: StateFlow<Long>,
    activeAccent: Color,
    sungColor: Color,
    unsungColor: Color,
    modifier: Modifier = Modifier,
) {
    val positionMs by positionFlow.collectAsStateWithLifecycle()
    val effectivePos = positionMs - offsetMs

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Center,
    ) {
        line.words.forEach { token ->
            val duration = (token.endMs - token.startMs).coerceAtLeast(1L)
            val progress = ((effectivePos - token.startMs).toFloat() / duration.toFloat()).coerceIn(0f, 1f)
            val isActivelySweeping = progress in 0.01f..0.99f
            val wordScale by animateFloatAsState(
                targetValue = if (isActivelySweeping) 1.05f else 1.0f,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "karaokeWordScale",
            )

            val wordBrush = when {
                progress <= 0f -> Brush.horizontalGradient(listOf(unsungColor, unsungColor))
                progress >= 1f -> Brush.horizontalGradient(listOf(sungColor, sungColor))
                else -> {
                    val softEdge = (progress + 0.12f).coerceAtMost(1f)
                    Brush.horizontalGradient(
                        0.0f to sungColor,
                        progress to activeAccent,
                        softEdge to unsungColor,
                        1.0f to unsungColor,
                    )
                }
            }

            Text(
                text = token.text,
                style = TextStyle(
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    lineHeight = 31.sp,
                    brush = wordBrush,
                ),
                modifier = Modifier.graphicsLayer {
                    scaleX = wordScale
                    scaleY = wordScale
                },
            )
        }
    }
}

@Composable
private fun LyricsFallbackView(
    title: String,
    subtitle: String,
    onOpenSearch: () -> Unit,
    onImportLrc: () -> Unit,
    onOpenEditor: () -> Unit,
) {
    val adaptive = LocalAdaptivePalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = null,
            tint = adaptive.accent,
            modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onOpenSearch,
            colors = ButtonDefaults.buttonColors(containerColor = adaptive.accent),
        ) {
            Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Cari di LRCLIB")
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onImportLrc,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text("Impor .LRC")
            }
            OutlinedButton(
                onClick = onOpenEditor,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Text("Tulis Manual")
            }
        }
    }
}

@Composable
private fun UtilityActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val adaptive = LocalAdaptivePalette.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) adaptive.accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) adaptive.accent else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
