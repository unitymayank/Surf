package com.surf.music.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.AudioFidelityScore
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.EqualizerState
import com.surf.music.core.model.UsbDacState
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

@Composable
fun AudioLabScreen(
    equalizerState: EqualizerState,
    usbDacState: UsbDacState,
    fidelityScore: AudioFidelityScore?,
    settings: AppSettings,
    onToggleEq: (Boolean) -> Unit,
    onSelectPreset: (EqPreset) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Audio Lab", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                    Text("10-band EQ, ReplayGain & USB DAC", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = equalizerState.enabled, onCheckedChange = onToggleEq)
            }
        }

        // Audio Fidelity Badge Inspector Card
        if (fidelityScore != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(RoundedCornerShape(20.dp), strong = true)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Active Signal Fidelity", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(fidelityScore.detailLine, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall.tabular())
                    }
                    FidelityBadge(tier = fidelityScore.tier, label = "${fidelityScore.tier.badgeText} · ${fidelityScore.totalScore}")
                }
            }
        }

        // Live EQ Curve Preview
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(22.dp), strong = true)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Frequency Response", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(100.dp)
                ) {
                    val midY = size.height / 2f
                    // Zero dB hairline
                    drawLine(
                        color = colors.glassBorder.copy(alpha = 0.5f),
                        start = Offset(0f, midY),
                        end = Offset(size.width, midY),
                        strokeWidth = 1.5f
                    )
                    val bands = equalizerState.bands
                    if (bands.isNotEmpty()) {
                        val stepX = if (bands.size > 1) size.width / (bands.size - 1) else size.width
                        val path = Path()
                        bands.forEachIndexed { idx, band ->
                            val x = idx * stepX
                            val norm = (band.gainDb / 12f).coerceIn(-1f, 1f)
                            val y = midY - norm * (size.height * 0.40f)
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            drawCircle(
                                color = if (equalizerState.enabled) colors.accent else colors.textTertiary,
                                radius = 5.5f,
                                center = Offset(x, y)
                            )
                        }
                        drawPath(
                            path = path,
                            brush = Brush.horizontalGradient(listOf(colors.accent, colors.accent.copy(alpha = 0.65f))),
                            style = Stroke(width = 4f, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }

        // Presets row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EqPreset.entries.forEach { preset ->
                    GlassChip(
                        label = preset.label,
                        selected = equalizerState.preset == preset,
                        onClick = { onSelectPreset(preset) }
                    )
                }
            }
        }

        // 10-band sliders
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                equalizerState.bands.forEach { band ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "${band.label}Hz",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            modifier = Modifier.weight(0.18f)
                        )
                        Slider(
                            value = band.gainDb,
                            onValueChange = { onBandChange(band.index, it) },
                            valueRange = -12f..12f,
                            enabled = equalizerState.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent
                            ),
                            modifier = Modifier.weight(0.64f)
                        )
                        Text(
                            text = "${if (band.gainDb >= 0) "+" else ""}${"%.1f".format(band.gainDb)}",
                            color = if (equalizerState.enabled) colors.textPrimary else colors.textTertiary,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            modifier = Modifier.weight(0.18f)
                        )
                    }
                }
            }
        }

        // USB DAC Bit-Perfect panel
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("USB DAC Bit-Perfect Output", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(usbDacState.statusMessage, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = usbDacState.bitPerfectEnabled, onCheckedChange = onToggleBitPerfect)
            }
        }

        // ReplayGain & Crossfade
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("ReplayGain Normalization", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = settings.replayGainEnabled,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(replayGainEnabled = enabled) } }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Gapless Playback", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = settings.gaplessEnabled,
                        onCheckedChange = { enabled -> onUpdateSettings { it.copy(gaplessEnabled = enabled) } }
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Crossfade: ${settings.crossfadeSeconds.toInt()}s",
                    color = colors.accent,
                    style = MaterialTheme.typography.labelLarge.tabular()
                )
                Slider(
                    value = settings.crossfadeSeconds,
                    onValueChange = { secs -> onUpdateSettings { it.copy(crossfadeSeconds = secs) } },
                    valueRange = 0f..12f
                )
            }
        }
    }
}
