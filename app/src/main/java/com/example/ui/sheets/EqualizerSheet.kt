package com.example.ui.sheets

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.EqualizerPreset
import com.example.data.local.EqualizerSettings
import com.example.player.EqualizerHardwareInfo
import com.example.ui.theme.LocalAdaptivePalette
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerSheet(
    settings: EqualizerSettings,
    hardwareInfo: EqualizerHardwareInfo,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectPreset: (EqualizerPreset) -> Unit,
    onBandLevelChange: (bandIndex: Int, levelMb: Int) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptive = LocalAdaptivePalette.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val bandCount = hardwareInfo.bandCenterFreqsHz.size.coerceAtMost(5)
    val minMb = hardwareInfo.minBandLevelMb.toFloat()
    val maxMb = hardwareInfo.maxBandLevelMb.toFloat()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 650.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = adaptive.accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = adaptive.accent,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Equalizer Audio",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (settings.enabled) {
                                "Aktif • ${settings.preset.label}"
                            } else {
                                "Nonaktif (Bypass)"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onReset,
                        modifier = Modifier.testTag("eq_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset Equalizer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = adaptive.accent,
                        ),
                        modifier = Modifier.testTag("eq_master_switch"),
                    )
                }
            }

            if (!hardwareInfo.isAttached) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Pengaturan disimpan dan otomatis diterapkan saat musik diputar.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Preset chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp),
            ) {
                items(EqualizerPreset.entries, key = { it.name }) { preset ->
                    val selected = settings.preset == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectPreset(preset) },
                        label = { Text(preset.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = adaptive.accent.copy(alpha = 0.20f),
                            selectedLabelColor = adaptive.accent,
                        ),
                        modifier = Modifier.testTag("eq_preset_${preset.name}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Frequency response curve preview
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    EqualizerCurvePreview(
                        bandsMb = (0 until bandCount).map { settings.bandLevelsMb.getOrElse(it) { 0 } },
                        minMb = minMb,
                        maxMb = maxMb,
                        enabled = settings.enabled,
                        accentColor = adaptive.accent,
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // 5-Band controls
                    for (idx in 0 until bandCount) {
                        val freqHz = hardwareInfo.bandCenterFreqsHz[idx]
                        val freqLabel = if (freqHz >= 1000) {
                            String.format(Locale.US, "%.1f kHz", freqHz / 1000f)
                        } else {
                            "$freqHz Hz"
                        }
                        val levelMb = settings.bandLevelsMb.getOrElse(idx) { 0 }.coerceIn(
                            hardwareInfo.minBandLevelMb,
                            hardwareInfo.maxBandLevelMb,
                        )
                        val dbLabel = String.format(Locale.US, "%+.1f dB", levelMb / 100f)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = freqLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(68.dp),
                            )
                            Slider(
                                value = levelMb.toFloat(),
                                onValueChange = { value ->
                                    onBandLevelChange(idx, value.roundToInt())
                                },
                                valueRange = minMb..maxMb,
                                enabled = settings.enabled,
                                colors = SliderDefaults.colors(
                                    thumbColor = adaptive.accent,
                                    activeTrackColor = adaptive.accent,
                                    inactiveTrackColor = MaterialTheme.colorScheme.outline,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("eq_band_slider_$idx"),
                            )
                            Text(
                                text = dbLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (settings.enabled) adaptive.accent else adaptive.mutedText,
                                modifier = Modifier.width(64.dp),
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Bass Boost & Virtualizer card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EffectSliderRow(
                        icon = Icons.Rounded.Speaker,
                        title = "Bass Boost",
                        strength = settings.bassBoostStrength,
                        enabled = settings.enabled,
                        accent = adaptive.accent,
                        onValueChange = onBassBoostChange,
                        testTag = "eq_bass_slider",
                    )
                    EffectSliderRow(
                        icon = Icons.Rounded.SurroundSound,
                        title = "Virtualizer (3D Surround)",
                        strength = settings.virtualizerStrength,
                        enabled = settings.enabled,
                        accent = adaptive.secondaryAccent,
                        onValueChange = onVirtualizerChange,
                        testTag = "eq_virtualizer_slider",
                    )
                }
            }

            Spacer(modifier = Modifier.height(26.dp))
        }
    }
}

@Composable
private fun EqualizerCurvePreview(
    bandsMb: List<Int>,
    minMb: Float,
    maxMb: Float,
    enabled: Boolean,
    accentColor: Color,
) {
    val lineColor by animateColorAsState(
        targetValue = if (enabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        animationSpec = tween(250),
        label = "eqCurveColor",
    )
    val animatedFractions = bandsMb.mapIndexed { idx, mb ->
        val norm = ((mb - minMb) / (maxMb - minMb).coerceAtLeast(1f)).coerceIn(0f, 1f)
        val animated by animateFloatAsState(
            targetValue = norm,
            animationSpec = tween(220),
            label = "eqBandAnim_$idx",
        )
        animated
    }
    val gridColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(92.dp),
    ) {
        val midY = size.height / 2f
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.5f,
        )
        if (animatedFractions.size < 2) return@Canvas

        val stepX = size.width / (animatedFractions.size - 1)
        val points = animatedFractions.mapIndexed { i, frac ->
            val y = size.height - (frac * (size.height - 20f) + 10f)
            Offset(x = i * stepX, y = y)
        }

        val curvePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 0 until points.lastIndex) {
                val p0 = points[i]
                val p1 = points[i + 1]
                val midX = (p0.x + p1.x) / 2f
                cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
            }
        }

        val fillPath = Path().apply {
            addPath(curvePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
            ),
        )
        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 5f, cap = StrokeCap.Round),
        )
        points.forEach { pt ->
            drawCircle(color = lineColor, radius = 7f, center = pt)
        }
    }
}

@Composable
private fun EffectSliderRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    strength: Int,
    enabled: Boolean,
    accent: Color,
    onValueChange: (Int) -> Unit,
    testTag: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = "${(strength / 10f).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Slider(
            value = strength.toFloat(),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = 0f..1000f,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
        )
    }
}
