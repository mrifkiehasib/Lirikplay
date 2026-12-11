package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.MainTab
import com.example.model.Track
import com.example.ui.MusicPlayerViewModel
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.sheets.AddToPlaylistSheet
import com.example.ui.sheets.EqualizerSheet
import com.example.ui.sheets.LyricsEditorSheet
import com.example.ui.sheets.LyricsOverwriteConfirmDialog
import com.example.ui.sheets.LyricsSearchSheet
import com.example.ui.sheets.QueueSheet
import com.example.ui.sheets.SleepTimerDialog
import com.example.ui.theme.LirikPlayTheme
import com.example.ui.theme.LocalAdaptivePalette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        setContent {
            LirikPlayRoot()
        }
    }
}

@Composable
fun LirikPlayRoot(
    viewModel: MusicPlayerViewModel = viewModel(),
) {
    val context = LocalContext.current
    val adaptivePalette by viewModel.adaptivePalette.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    LirikPlayTheme(
        themeMode = themeMode,
        adaptivePalette = adaptivePalette,
    ) {
        val adaptive = LocalAdaptivePalette.current
        val snackbarHostState = remember { SnackbarHostState() }

        // Keep system status/navigation bar icon contrast in sync with active dark/light theme
        LaunchedEffect(adaptive.isDark) {
            val activity = context as? ComponentActivity ?: return@LaunchedEffect
            val barStyle = if (adaptive.isDark) {
                SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            } else {
                SystemBarStyle.light(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                )
            }
            activity.enableEdgeToEdge(
                statusBarStyle = barStyle,
                navigationBarStyle = barStyle,
            )
        }

        val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
        val filteredTracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
        val albumGroups by viewModel.albumGroups.collectAsStateWithLifecycle()
        val artistGroups by viewModel.artistGroups.collectAsStateWithLifecycle()
        val tracksWithLyrics by viewModel.tracksWithLyrics.collectAsStateWithLifecycle()
        val playlists by viewModel.playlists.collectAsStateWithLifecycle()
        val selectedPlaylistId by viewModel.selectedPlaylistId.collectAsStateWithLifecycle()
        val selectedPlaylistTracks by viewModel.selectedPlaylistTracks.collectAsStateWithLifecycle()

        val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
        val libraryFilter by viewModel.libraryFilter.collectAsStateWithLifecycle()
        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
        val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
        val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()

        val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
        val queue by viewModel.queue.collectAsStateWithLifecycle()
        val currentQueueIndex by viewModel.currentQueueIndex.collectAsStateWithLifecycle()
        val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
        val durationMs by viewModel.durationMs.collectAsStateWithLifecycle()
        val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
        val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
        val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()

        val equalizerSettings by viewModel.equalizerSettings.collectAsStateWithLifecycle()
        val equalizerHardwareInfo by viewModel.equalizerHardwareInfo.collectAsStateWithLifecycle()

        val lyricsUiState by viewModel.lyricsUiState.collectAsStateWithLifecycle()
        val activeLyricIndex by viewModel.activeLyricIndex.collectAsStateWithLifecycle()

        val isPlayerExpanded by viewModel.isPlayerExpanded.collectAsStateWithLifecycle()
        val searchLyricsTrack by viewModel.showLyricsSearchForTrack.collectAsStateWithLifecycle()
        val editLyricsTrack by viewModel.showLyricsEditorForTrack.collectAsStateWithLifecycle()
        val pendingLyricsOverwrite by viewModel.pendingLyricsOverwrite.collectAsStateWithLifecycle()
        val onlineResults by viewModel.onlineSearchResults.collectAsStateWithLifecycle()
        val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
        val onlineSearchError by viewModel.onlineSearchError.collectAsStateWithLifecycle()

        var showQueueSheet by remember { mutableStateOf(false) }
        var showSleepTimerDialog by remember { mutableStateOf(false) }
        var showEqualizerSheet by remember { mutableStateOf(false) }
        var playlistTargetTrack by remember { mutableStateOf<Track?>(null) }
        var lrcImportTargetTrack by remember { mutableStateOf<Track?>(null) }
        var askedNotificationPermission by remember { mutableStateOf(false) }

        val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        val audioPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted ->
            viewModel.onAudioPermissionResult(granted)
        }

        val notificationPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { /* Notification shown when granted; playback continues regardless */ }

        val audioFilesPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenMultipleDocuments(),
        ) { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importManualAudioFiles(uris)
            }
        }

        val lrcFilePicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument(),
        ) { uri ->
            val target = lrcImportTargetTrack ?: currentTrack
            if (uri != null && target != null) {
                viewModel.importLrcFile(target, uri)
            }
            lrcImportTargetTrack = null
        }

        // Check permission on first composition
        LaunchedEffect(Unit) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                audioPermission,
            ) == PackageManager.PERMISSION_GRANTED
            viewModel.onAudioPermissionResult(granted)
        }

        // Request POST_NOTIFICATIONS gracefully when user first plays a track on API 33+
        LaunchedEffect(currentTrack?.trackKey) {
            if (currentTrack != null && !askedNotificationPermission &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            ) {
                val notifGranted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
                if (!notifGranted) {
                    askedNotificationPermission = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }

        LaunchedEffect(Unit) {
            viewModel.snackbarEvents.collect { msg ->
                snackbarHostState.showSnackbar(msg)
            }
        }

        val sheetSpringSpec = remember {
            spring<IntOffset>(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && !isPlayerExpanded) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            AnimatedVisibility(
                                visible = currentTrack != null,
                                enter = slideInVertically(sheetSpringSpec) { it } + fadeIn(),
                                exit = slideOutVertically(sheetSpringSpec) { it } + fadeOut(),
                            ) {
                                currentTrack?.let { active ->
                                    MiniPlayerBar(
                                        track = active,
                                        isPlaying = isPlaying,
                                        positionFlow = viewModel.currentPositionMs,
                                        durationMs = durationMs,
                                        lyricsUiState = lyricsUiState,
                                        activeLyricIndex = activeLyricIndex,
                                        onExpand = { viewModel.setPlayerExpanded(true) },
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onSkipNext = viewModel::skipToNext,
                                    )
                                }
                            }
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets.navigationBars,
                            ) {
                                NavigationBarItem(
                                    selected = selectedTab == MainTab.LIBRARY,
                                    onClick = { viewModel.setSelectedTab(MainTab.LIBRARY) },
                                    icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
                                    label = { Text(stringResource(R.string.tab_library)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = adaptive.accent,
                                        selectedTextColor = adaptive.accent,
                                        indicatorColor = adaptive.accent.copy(alpha = 0.16f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("nav_tab_library"),
                                )
                                NavigationBarItem(
                                    selected = selectedTab == MainTab.PLAYLISTS,
                                    onClick = { viewModel.setSelectedTab(MainTab.PLAYLISTS) },
                                    icon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                                    label = { Text(stringResource(R.string.tab_playlists)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = adaptive.accent,
                                        selectedTextColor = adaptive.accent,
                                        indicatorColor = adaptive.accent.copy(alpha = 0.16f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("nav_tab_playlists"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavigationRail && !isPlayerExpanded) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            NavigationRailItem(
                                selected = selectedTab == MainTab.LIBRARY,
                                onClick = { viewModel.setSelectedTab(MainTab.LIBRARY) },
                                icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_library)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = adaptive.accent,
                                    selectedTextColor = adaptive.accent,
                                    indicatorColor = adaptive.accent.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                            NavigationRailItem(
                                selected = selectedTab == MainTab.PLAYLISTS,
                                onClick = { viewModel.setSelectedTab(MainTab.PLAYLISTS) },
                                icon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                                label = { Text(stringResource(R.string.tab_playlists)) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = adaptive.accent,
                                    selectedTextColor = adaptive.accent,
                                    indicatorColor = adaptive.accent.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val bottomSpacer = if (useNavigationRail && currentTrack != null) 84.dp else 0.dp
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith
                                    fadeOut(spring(stiffness = Spring.StiffnessMediumLow))
                            },
                            label = "mainTabTransition",
                        ) { tab ->
                            when (tab) {
                                MainTab.LIBRARY -> LibraryScreen(
                                    tracks = filteredTracks,
                                    albumGroups = albumGroups,
                                    artistGroups = artistGroups,
                                    tracksWithLyrics = tracksWithLyrics,
                                    currentTrack = currentTrack,
                                    isPlaying = isPlaying,
                                    isScanning = isScanning,
                                    hasAudioPermission = hasAudioPermission,
                                    selectedFilter = libraryFilter,
                                    searchQuery = searchQuery,
                                    themeMode = themeMode,
                                    bottomContentPadding = bottomSpacer,
                                    onCycleThemeMode = viewModel::cycleThemeMode,
                                    onSelectFilter = viewModel::setLibraryFilter,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                    onRequestAudioPermission = {
                                        audioPermissionLauncher.launch(audioPermission)
                                    },
                                    onImportAudioFiles = {
                                        audioFilesPicker.launch(arrayOf("audio/*"))
                                    },
                                    onRescanLibrary = {
                                        if (hasAudioPermission) {
                                            viewModel.scanLibrary()
                                        } else {
                                            audioPermissionLauncher.launch(audioPermission)
                                        }
                                    },
                                    onShuffleAll = viewModel::shuffleAllTracks,
                                    onPlayTrackList = viewModel::playTrackList,
                                    onPlayNext = viewModel::playNext,
                                    onAddToQueue = viewModel::addToQueue,
                                    onAddToPlaylist = { playlistTargetTrack = it },
                                    onSearchLyrics = viewModel::openLyricsSearch,
                                    onEditLyrics = viewModel::openLyricsEditor,
                                    onRemoveImportedTrack = viewModel::removeImportedTrack,
                                )

                                MainTab.PLAYLISTS -> PlaylistsScreen(
                                    playlists = playlists,
                                    selectedPlaylistId = selectedPlaylistId,
                                    selectedPlaylistTracks = selectedPlaylistTracks,
                                    allTracks = allTracks,
                                    currentTrack = currentTrack,
                                    bottomContentPadding = bottomSpacer,
                                    onOpenPlaylist = viewModel::openPlaylist,
                                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                    onRenamePlaylist = viewModel::renamePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onPlayTrackList = viewModel::playTrackList,
                                    onShuffleTracks = viewModel::shuffleAllTracks,
                                    onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                )
                            }
                        }

                        if (useNavigationRail && currentTrack != null && !isPlayerExpanded) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .windowInsetsPadding(WindowInsets.navigationBars),
                            ) {
                                MiniPlayerBar(
                                    track = currentTrack!!,
                                    isPlaying = isPlaying,
                                    positionFlow = viewModel.currentPositionMs,
                                    durationMs = durationMs,
                                    lyricsUiState = lyricsUiState,
                                    activeLyricIndex = activeLyricIndex,
                                    onExpand = { viewModel.setPlayerExpanded(true) },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipToNext,
                                )
                            }
                        }
                    }
                }
            }

            // Full-screen Now Playing & Real-Time Lyrics overlay
            AnimatedVisibility(
                visible = isPlayerExpanded && currentTrack != null,
                enter = slideInVertically(sheetSpringSpec) { it } + fadeIn(),
                exit = slideOutVertically(sheetSpringSpec) { it } + fadeOut(),
            ) {
                currentTrack?.let { activeTrack ->
                    NowPlayingSheet(
                        track = activeTrack,
                        isPlaying = isPlaying,
                        positionFlow = viewModel.currentPositionMs,
                        durationMs = durationMs,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        sleepTimerState = sleepTimerState,
                        equalizerActive = equalizerSettings.enabled,
                        themeMode = themeMode,
                        lyricsUiState = lyricsUiState,
                        activeLyricIndex = activeLyricIndex,
                        onCollapse = { viewModel.setPlayerExpanded(false) },
                        onCycleThemeMode = viewModel::cycleThemeMode,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipToNext,
                        onSkipPrevious = viewModel::skipToPrevious,
                        onSeekTo = viewModel::seekTo,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode,
                        onOpenQueue = { showQueueSheet = true },
                        onOpenSleepTimer = { showSleepTimerDialog = true },
                        onOpenAddToPlaylist = { playlistTargetTrack = activeTrack },
                        onOpenLyricsSearch = { viewModel.openLyricsSearch(activeTrack) },
                        onOpenLyricsEditor = { viewModel.openLyricsEditor(activeTrack) },
                        onOpenEqualizer = { showEqualizerSheet = true },
                        onImportLrcFile = {
                            lrcImportTargetTrack = activeTrack
                            lrcFilePicker.launch(arrayOf("*/*"))
                        },
                        onRetryAutoLyrics = { viewModel.retryAutoLyrics(forceOnline = true) },
                    )
                }
            }

            // Full-screen Lyrics & Timing Editor overlay
            val editorTrack = editLyricsTrack
            AnimatedVisibility(
                visible = editorTrack != null,
                enter = slideInVertically(sheetSpringSpec) { it } + fadeIn(),
                exit = slideOutVertically(sheetSpringSpec) { it } + fadeOut(),
            ) {
                if (editorTrack != null) {
                    LyricsEditorSheet(
                        track = editorTrack,
                        lyricsUiState = lyricsUiState,
                        positionFlow = viewModel.currentPositionMs,
                        isPlaying = isPlaying,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSeekTo = viewModel::seekTo,
                        onSaveLyrics = { rawText, offsetMs ->
                            viewModel.saveEditedLyrics(editorTrack, rawText, offsetMs)
                        },
                        onDismiss = viewModel::dismissLyricsEditor,
                    )
                }
            }

            // Equalizer Bottom Sheet
            if (showEqualizerSheet) {
                EqualizerSheet(
                    settings = equalizerSettings,
                    hardwareInfo = equalizerHardwareInfo,
                    onToggleEnabled = viewModel::toggleEqualizerEnabled,
                    onSelectPreset = viewModel::selectEqualizerPreset,
                    onBandLevelChange = viewModel::updateEqualizerBand,
                    onBassBoostChange = viewModel::updateBassBoost,
                    onVirtualizerChange = viewModel::updateVirtualizer,
                    onReset = viewModel::resetEqualizer,
                    onDismiss = { showEqualizerSheet = false },
                )
            }

            // Queue Bottom Sheet
            if (showQueueSheet) {
                QueueSheet(
                    queue = queue,
                    currentIndex = currentQueueIndex,
                    onDismiss = { showQueueSheet = false },
                    onJumpToIndex = viewModel::jumpToQueueIndex,
                    onMoveItem = viewModel::moveQueueItem,
                    onRemoveItem = viewModel::removeQueueItem,
                    onClearUpcoming = viewModel::clearUpcomingQueue,
                )
            }

            // Sleep Timer Dialog
            if (showSleepTimerDialog) {
                SleepTimerDialog(
                    sleepTimerState = sleepTimerState,
                    onSelectMinutes = viewModel::startSleepTimer,
                    onSelectEndOfTrack = viewModel::startEndOfTrackSleepTimer,
                    onCancelTimer = viewModel::cancelSleepTimer,
                    onDismiss = { showSleepTimerDialog = false },
                )
            }

            // Online LRCLIB Search Sheet
            val searchTarget = searchLyricsTrack
            if (searchTarget != null) {
                LyricsSearchSheet(
                    track = searchTarget,
                    results = onlineResults,
                    isSearching = isSearchingOnline,
                    errorMessage = onlineSearchError,
                    onDismiss = viewModel::dismissLyricsSearch,
                    onSearch = { q -> viewModel.searchOnlineLyrics(q) },
                    onSelectCandidate = { candidate ->
                        viewModel.requestApplyOnlineCandidate(searchTarget, candidate)
                    },
                    onImportLocalLrc = {
                        lrcImportTargetTrack = searchTarget
                        lrcFilePicker.launch(arrayOf("*/*"))
                    },
                )
            }

            // Local Lyrics Overwrite Confirmation Dialog
            pendingLyricsOverwrite?.let { pending ->
                LyricsOverwriteConfirmDialog(
                    pending = pending,
                    onConfirmOverwrite = viewModel::confirmPendingLyricsOverwrite,
                    onKeepLocal = viewModel::dismissPendingLyricsOverwrite,
                )
            }

            // Add to Playlist Sheet
            val playlistTrack = playlistTargetTrack
            if (playlistTrack != null) {
                AddToPlaylistSheet(
                    track = playlistTrack,
                    playlists = playlists,
                    onSelectPlaylist = { playlistId ->
                        viewModel.addTrackToPlaylist(playlistId, playlistTrack)
                    },
                    onCreateAndAdd = { newName ->
                        viewModel.createPlaylist(newName, initialTrack = playlistTrack)
                    },
                    onDismiss = { playlistTargetTrack = null },
                )
            }
        }
    }
}
