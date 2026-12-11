package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.TimerOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.lyrics.LrcParser
import com.example.model.PendingLyricsOverwrite
import com.example.model.PlaylistSummary
import com.example.model.SleepTimerPreset
import com.example.model.SleepTimerState
import com.example.model.Track
import com.example.ui.theme.LocalAdaptivePalette

@Composable
fun LyricsOverwriteConfirmDialog(
    pending: PendingLyricsOverwrite,
    onConfirmOverwrite: () -> Unit,
    onKeepLocal: () -> Unit,
) {
    val adaptive = LocalAdaptivePalette.current
    val candidateInfo = pending.candidate?.let {
        "\n\nLirik online baru: \"${it.trackName}\" — ${it.artistName}"
    }.orEmpty()

    AlertDialog(
        onDismissRequest = onKeepLocal,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = adaptive.secondaryAccent,
            )
        },
        title = {
            Text(
                text = "Timpa Lirik Lokal?",
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = "Lagu \"${pending.track.title}\" sudah memiliki lirik lokal (${pending.existingSource.displayLabel}). " +
                    "Menyimpan lirik online akan mengganti lirik lokal yang ada saat ini.$candidateInfo",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmOverwrite,
                colors = ButtonDefaults.buttonColors(containerColor = adaptive.accent),
                modifier = Modifier.testTag("confirm_overwrite_lyrics_button"),
            ) {
                Text("Ganti & Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onKeepLocal,
                modifier = Modifier.testTag("keep_local_lyrics_button"),
            ) {
                Text("Pertahankan Lokal", color = MaterialTheme.colorScheme.onSurface)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SleepTimerDialog(
    sleepTimerState: SleepTimerState,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancelTimer: () -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptive = LocalAdaptivePalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        icon = {
            Icon(Icons.Rounded.Bedtime, contentDescription = null, tint = adaptive.accent)
        },
        title = {
            Text("Pengatur Waktu Tidur", color = MaterialTheme.colorScheme.onSurface)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (sleepTimerState) {
                    SleepTimerState.Off -> {
                        Text(
                            text = "Pilih durasi sebelum musik dijeda secara otomatis.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    SleepTimerState.EndOfTrack -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = adaptive.accent.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Aktif: Berhenti setelah lagu ini selesai",
                                style = MaterialTheme.typography.labelLarge,
                                color = adaptive.accent,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    is SleepTimerState.Countdown -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = adaptive.accent.copy(alpha = 0.16f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Sisa waktu: ${LrcParser.formatDuration(sleepTimerState.remainingMs)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = adaptive.accent,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SleepTimerPreset.entries.forEach { preset ->
                        OutlinedButton(
                            onClick = {
                                onSelectMinutes(preset.minutes)
                                onDismiss()
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sleep_preset_${preset.minutes}"),
                        ) {
                            Text(preset.label, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onSelectEndOfTrack()
                            onDismiss()
                        },
                        border = BorderStroke(1.dp, adaptive.accent.copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("sleep_preset_end_of_track"),
                    ) {
                        Text("Akhir Lagu", color = adaptive.accent)
                    }
                }
            }
        },
        confirmButton = {
            if (sleepTimerState !is SleepTimerState.Off) {
                Button(
                    onClick = {
                        onCancelTimer()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Icon(Icons.Rounded.TimerOff, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Matikan Timer")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<PlaylistSummary>,
    onSelectPlaylist: (Long) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptive = LocalAdaptivePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newName by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(horizontal = 20.dp),
        ) {
            Text(
                text = "Tambah ke Daftar Putar",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Buat daftar putar baru…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreateAndAdd(newName.trim())
                            onDismiss()
                        }
                    },
                    enabled = newName.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = adaptive.accent),
                    modifier = Modifier.height(52.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Buat")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(playlists, key = { it.id }) { playlist ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelectPlaylist(playlist.id)
                                onDismiss()
                            },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = adaptive.accent,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    "${playlist.trackCount} lagu",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
