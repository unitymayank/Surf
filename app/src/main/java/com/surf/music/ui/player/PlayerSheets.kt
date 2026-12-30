package com.surf.music.ui.player

import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.getValue
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.surf.music.core.model.AudioFidelityScore
import com.surf.music.core.model.AudioOutputDevice
import com.surf.music.core.model.OutputDeviceType
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Track
import com.surf.music.core.model.UsbDacState
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.fidelityTierColor
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    playbackState: PlaybackState,
    onPlayTrack: (Track) -> Unit,
    onRemove: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSurfColors.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Up Next", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${playbackState.queue.size} tracks in queue",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close queue", tint = colors.textSecondary)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(
                    items = playbackState.queue,
                    key = { _, item -> item.id }
                ) { idx, track ->
                    val active = idx == playbackState.currentIndex
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) colors.accentSoft else Color.Transparent)
                            .clickable { onPlayTrack(track) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ArtworkCard(track = track, shape = RoundedCornerShape(8.dp), modifier = Modifier.size(44.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = if (active) colors.accent else colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1
                            )
                            Text(
                                text = "${track.artist} · ${formatDurationMs(track.durationMs)}",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                maxLines = 1
                            )
                        }
                        if (!active) {
                            IconButton(onClick = { onRemove(track.id) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove from queue", tint = colors.textTertiary)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutputDeviceSheet(
    devices: List<AudioOutputDevice>,
    usbDacState: UsbDacState,
    onToggleBitPerfect: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSurfColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceElevated) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Audio Output & USB DAC", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
            devices.forEach { device ->
                val icon = when (device.type) {
                    OutputDeviceType.USB_DAC -> Icons.Rounded.Usb
                    OutputDeviceType.BLUETOOTH_A2DP, OutputDeviceType.BLUETOOTH_LE_AUDIO -> Icons.Rounded.Bluetooth
                    OutputDeviceType.WIRED_HEADPHONES -> Icons.Rounded.Headphones
                    else -> Icons.Rounded.Speaker
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = if (device.isActive) colors.accent else colors.textSecondary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(device.name, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${device.sampleRateHz / 1000} kHz · ${device.bitDepth}-bit · ${device.channels}ch",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall.tabular()
                        )
                    }
                    if (device.isActive) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Active output", tint = colors.accent)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(RoundedCornerShape(16.dp))
                    .toggleable(
                        value = usbDacState.bitPerfectEnabled,
                        role = Role.Switch,
                        onValueChange = onToggleBitPerfect
                    )
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("USB DAC Bit-Perfect Mode", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(usbDacState.statusMessage, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = usbDacState.bitPerfectEnabled, onCheckedChange = null)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun AudioFidelityDialog(
    score: AudioFidelityScore,
    onDismiss: () -> Unit
) {
    val colors = LocalSurfColors.current
    val tierColor = fidelityTierColor(score.tier, colors.isDark)

    val pipelineTransition = androidx.compose.animation.core.rememberInfiniteTransition(label = "pipelinePulse")
    val pulseIndex by pipelineTransition.animateFloat(
        initialValue = 0f,
        targetValue = 5f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = androidx.compose.animation.core.tween(durationMillis = 2800, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Restart
        ),
        label = "pulseStage"
    )

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlass(RoundedCornerShape(26.dp), strong = true)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Audio Fidelity Inspector", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
                    Text(score.detailLine, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall.tabular())
                }
                FidelityBadge(tier = score.tier, label = "${score.totalScore}/100")
            }

            // 5-stage animated pipeline visualization (Auris AudioPipelineDialog style)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.background.copy(alpha = 0.55f))
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("Decoder", "DSP", "Resample", "Mixer", if (score.isBitPerfect) "DAC" else "Out").forEachIndexed { idx, stage ->
                    val active = kotlin.math.abs(pulseIndex - idx) < 0.85f
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tierColor.copy(alpha = if (active) 0.42f else 0.14f))
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                    ) {
                        Text(
                            stage,
                            color = if (active) Color.White else tierColor,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            val b = score.breakdown
            FidelityBarRow("Codec (${score.codec.displayName})", b.codecScore, 30, tierColor)
            FidelityBarRow("Bitrate (${score.bitrateKbps} kbps)", b.bitrateScore, 20, tierColor)
            FidelityBarRow("Sample Rate (${score.sampleRateHz / 1000} kHz)", b.sampleRateScore, 20, tierColor)
            FidelityBarRow("Bit Depth (${score.bitDepth}-bit)", b.bitDepthScore, 15, tierColor)
            FidelityBarRow("Channels (${score.channels}ch)", b.channelScore, 5, tierColor)
            FidelityBarRow("USB DAC Bit-Perfect Bonus", b.usbDacBonus, 10, colors.warning)

            Text(
                text = b.dynamicRangeNote,
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close")
            }
        }
    }
}

@Composable
private fun FidelityBarRow(label: String, value: Int, max: Int, tint: Color) {
    val colors = LocalSurfColors.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
            Text("$value / $max", color = colors.textPrimary, style = MaterialTheme.typography.labelSmall.tabular())
        }
        LinearProgressIndicator(
            progress = { (value.toFloat() / max.toFloat()).coerceIn(0f, 1f) },
            color = tint,
            trackColor = colors.glassBorder.copy(alpha = 0.3f),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeedPitchSheet(
    speed: Float,
    pitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSurfColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceElevated) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Speed & Pitch", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
            Text("Speed: ${"%.2f".format(speed)}x", color = colors.accent, style = MaterialTheme.typography.titleMedium.tabular())
            Slider(value = speed, onValueChange = onSpeedChange, valueRange = 0.5f..2.0f)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { preset ->
                    GlassChip(label = "${preset}x", selected = speed == preset, onClick = { onSpeedChange(preset) })
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("Pitch: ${"%.2f".format(pitch)}x", color = colors.accent, style = MaterialTheme.typography.titleMedium.tabular())
            Slider(value = pitch, onValueChange = onPitchChange, valueRange = 0.5f..2.0f)
            Spacer(Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    remainingMs: Long?,
    endOfTrack: Boolean,
    onSelectMinutes: (Int) -> Unit,
    onSelectEndOfTrack: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalSurfColors.current
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surfaceElevated) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Sleep Timer", color = colors.textPrimary, style = MaterialTheme.typography.headlineSmall)
            val statusText = when {
                endOfTrack -> "Stops at end of current track"
                remainingMs != null -> "Stops in ${formatDurationMs(remainingMs)}"
                else -> "Timer is off"
            }
            Text(statusText, color = colors.accent, style = MaterialTheme.typography.bodyMedium.tabular())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 15, 30, 60).forEach { mins ->
                    GlassChip(
                        label = "${mins}m",
                        selected = false,
                        onClick = { onSelectMinutes(mins); onDismiss() }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(
                    label = "End of track",
                    selected = endOfTrack,
                    onClick = { onSelectEndOfTrack(); onDismiss() }
                )
                GlassChip(
                    label = "Off",
                    selected = remainingMs == null && !endOfTrack,
                    onClick = { onCancel(); onDismiss() }
                )
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}
