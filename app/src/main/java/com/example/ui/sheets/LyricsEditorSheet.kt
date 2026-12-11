package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.lyrics.LrcParser
import com.example.model.LyricLine
import com.example.model.LyricsUiState
import com.example.model.Track
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalAdaptivePalette
import kotlinx.coroutines.flow.StateFlow

@Composable
fun LyricsEditorSheet(
    track: Track,
    lyricsUiState: LyricsUiState,
    positionFlow: StateFlow<Long>,
    isPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSaveLyrics: (rawText: String, offsetMs: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)

    val adaptive = LocalAdaptivePalette.current
    val initialAvailable = (lyricsUiState as? LyricsUiState.Available)?.lyrics

    var offsetMs by remember(track.trackKey) {
        mutableLongStateOf(initialAvailable?.offsetMs ?: 0L)
    }

    val initialRaw = remember(track.trackKey) {
        initialAvailable?.syncedLyricsRaw?.takeIf { it.isNotBlank() }
            ?: initialAvailable?.plainLyricsRaw?.takeIf { it.isNotBlank() }
            ?: ""
    }

    var rawText by remember(track.trackKey) { mutableStateOf(initialRaw) }
    var editableLines by remember(track.trackKey) {
        val parsed = LrcParser.parse(initialRaw).lines
        mutableStateOf(
            if (parsed.isNotEmpty()) parsed
            else LrcParser.convertPlainTextToTimedSkeleton(initialRaw),
        )
    }
    var selectedSyncLineIndex by remember { mutableIntStateOf(0) }
    var isRawMode by remember { mutableStateOf(initialRaw.isBlank()) }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Top Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Batal",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Editor Lirik & Waktu",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = {
                        val finalRaw = if (isRawMode) {
                            rawText
                        } else {
                            LrcParser.serialize(editableLines)
                        }
                        onSaveLyrics(finalRaw, offsetMs)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = adaptive.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("save_edited_lyrics_button"),
                ) {
                    Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Simpan")
                }
            }

            // Global Offset Adjustment Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Penyesuaian Waktu Global (Offset)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Geser seluruh lirik lebih cepat (-) atau lebih lambat (+)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = LrcParser.formatOffset(offsetMs),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = adaptive.accent,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OffsetStepButton("-0.5s", { offsetMs = (offsetMs - 500L).coerceIn(-30_000L, 30_000L) }, Modifier.weight(1f))
                        OffsetStepButton("-0.1s", { offsetMs = (offsetMs - 100L).coerceIn(-30_000L, 30_000L) }, Modifier.weight(1f))
                        OffsetStepButton("Reset", { offsetMs = 0L }, Modifier.weight(1f))
                        OffsetStepButton("+0.1s", { offsetMs = (offsetMs + 100L).coerceIn(-30_000L, 30_000L) }, Modifier.weight(1f))
                        OffsetStepButton("+0.5s", { offsetMs = (offsetMs + 500L).coerceIn(-30_000L, 30_000L) }, Modifier.weight(1f))
                    }
                }
            }

            // Mode switcher + Mini Play Control (scoped position collection)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        onClick = {
                            if (isRawMode) {
                                val parsed = LrcParser.parse(rawText).lines
                                editableLines = if (parsed.isNotEmpty()) parsed
                                else LrcParser.convertPlainTextToTimedSkeleton(rawText)
                                isRawMode = false
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (!isRawMode) adaptive.accent else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            text = "Sinkron Per Baris",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (!isRawMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                    Surface(
                        onClick = {
                            if (!isRawMode && editableLines.isNotEmpty()) {
                                rawText = LrcParser.serialize(editableLines)
                            }
                            isRawMode = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isRawMode) adaptive.accent else MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Text(
                            text = "Edit Teks LRC",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isRawMode) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                EditorLiveClockControl(
                    positionFlow = positionFlow,
                    isPlaying = isPlaying,
                    accent = adaptive.accent,
                    onTogglePlayPause = onTogglePlayPause,
                )
            }

            if (isRawMode) {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = {
                        Text(
                            text = "[00:12.50] Masukkan lirik LRC, word-sync <00:12.80>, atau teks biasa…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = adaptive.accent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .testTag("raw_lyrics_editor_field"),
                )
            } else {
                if (editableLines.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "Belum ada baris lirik. Pindah ke \"Edit Teks LRC\" untuk menempelkan lirik terlebih dahulu.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = { isRawMode = true },
                            colors = ButtonDefaults.buttonColors(containerColor = adaptive.accent),
                        ) {
                            Text("Tulis / Tempel Teks")
                        }
                    }
                } else {
                    // Live "Stamp Current Time" CTA bar (scoped position access)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = adaptive.accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, adaptive.accent.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Baris aktif #${selectedSyncLineIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = adaptive.accent,
                                )
                                Text(
                                    text = editableLines.getOrNull(selectedSyncLineIndex)?.text.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    val idx = selectedSyncLineIndex
                                    if (idx in editableLines.indices) {
                                        val updated = editableLines.toMutableList()
                                        updated[idx] = shiftLineTimestamp(
                                            line = updated[idx],
                                            newTimestampMs = positionFlow.value,
                                        )
                                        editableLines = updated
                                        if (idx < updated.lastIndex) {
                                            selectedSyncLineIndex = idx + 1
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = adaptive.accent),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("stamp_current_time_button"),
                            ) {
                                Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tandai Waktu")
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(editableLines) { idx, line ->
                            val isSelected = idx == selectedSyncLineIndex
                            Surface(
                                onClick = {
                                    selectedSyncLineIndex = idx
                                    onSeekTo(line.timestampMs)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    adaptive.accent.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) adaptive.accent else MaterialTheme.colorScheme.outline,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = LrcParser.formatTimestamp(line.timestampMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = adaptive.accent,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = line.text.ifBlank { "♪" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            val updated = editableLines.toMutableList()
                                            val targetMs = (line.timestampMs - 200L).coerceAtLeast(0L)
                                            updated[idx] = shiftLineTimestamp(line, targetMs)
                                            editableLines = updated
                                        },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Remove,
                                            contentDescription = "Kurangi 0.2s",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val updated = editableLines.toMutableList()
                                            updated[idx] = shiftLineTimestamp(line, line.timestampMs + 200L)
                                            editableLines = updated
                                        },
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Add,
                                            contentDescription = "Tambah 0.2s",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorLiveClockControl(
    positionFlow: StateFlow<Long>,
    isPlaying: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onTogglePlayPause: () -> Unit,
) {
    val currentPositionMs by positionFlow.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = LrcParser.formatDuration(currentPositionMs),
            style = MaterialTheme.typography.labelMedium,
            color = accent,
        )
        IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Putar/Jeda",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

private fun shiftLineTimestamp(line: LyricLine, newTimestampMs: Long): LyricLine {
    val safeNew = newTimestampMs.coerceAtLeast(0L)
    if (line.words.isEmpty()) {
        return line.copy(timestampMs = safeNew)
    }
    val delta = safeNew - line.timestampMs
    val shiftedWords = line.words.map { token ->
        val newStart = (token.startMs + delta).coerceAtLeast(0L)
        val newEnd = (token.endMs + delta).coerceAtLeast(newStart + 150L)
        token.copy(startMs = newStart, endMs = newEnd)
    }
    return line.copy(timestampMs = safeNew, words = shiftedWords)
}

@Composable
private fun OffsetStepButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedButton(
        onClick = onClick,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
