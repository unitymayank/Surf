package com.surf.music.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.AudioFidelityScore
import com.surf.music.core.model.AudioOutputDevice
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.EqualizerBand
import com.surf.music.core.model.EqualizerState
import com.surf.music.core.model.OutputDeviceType
import com.surf.music.core.model.UsbDacState
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ExtraEqPreset(val label: String, val gainsDb: List<Float>)

private val EXTRA_EQ_PRESETS = listOf(
    ExtraEqPreset("Pop", listOf(1.5f, 3f, 4f, 3.5f, 1.5f, 0f, 1f, 2f, 2.5f, 2f)),
    ExtraEqPreset("Jazz", listOf(3f, 2f, 1f, 1.5f, -1f, -1f, 0f, 1.5f, 2.5f, 3f)),
    ExtraEqPreset("R&B", listOf(4.5f, 5f, 3f, 0.5f, -1.5f, 0f, 1.5f, 2f, 2.5f, 3f)),
    ExtraEqPreset("Lo-Fi", listOf(3f, 2.5f, 1.5f, 0f, -1f, -2f, -2.5f, -3.5f, -4f, -5f)),
    ExtraEqPreset("Metal", listOf(4.5f, 3.5f, 1f, -2f, -2.5f, 0f, 2.5f, 4f, 4.5f, 3.5f)),
    ExtraEqPreset("Podcast", listOf(-4f, -3f, -1f, 2f, 4f, 4.5f, 3.5f, 1.5f, -1f, -2.5f)),
    ExtraEqPreset("Treble+", listOf(0f, 0f, 0f, 0f, 0.5f, 1.5f, 3f, 4.5f, 5.5f, 6f)),
    ExtraEqPreset("Deep Bass", listOf(8f, 6.5f, 4f, 1.5f, 0f, -0.5f, 0f, 0.5f, 1f, 1f))
)

private enum class ReverbPresetOption(val label: String) {
    OFF("Off"),
    SMALL_ROOM("Small Room"),
    STUDIO("Studio"),
    HALL("Concert Hall"),
    CLUB("Club"),
    CATHEDRAL("Cathedral")
}

private enum class SingVocalMode(val label: String) {
    VOICE_GATE("Voice Gate"),
    BAND_LIMITED("Band Limited")
}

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
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp),
    onPreampChange: ((Float) -> Unit)? = null,
    onBalanceChange: ((Float) -> Unit)? = null,
    onBassBoostChange: ((Float) -> Unit)? = null,
    onVirtualizerChange: ((Float) -> Unit)? = null,
    onResetEq: (() -> Unit)? = null,
    onOpenPipeline: (() -> Unit)? = null,
    connectedDevices: List<AudioOutputDevice> = emptyList(),
    playbackSpeed: Float = 1.0f,
    onPlaybackSpeedChange: ((Float) -> Unit)? = null
) {
    val colors = LocalSurfColors.current

    var showPipelineDialog by rememberSaveable { mutableStateOf(false) }
    var showBreakdown by rememberSaveable { mutableStateOf(true) }
    var selectedExtraPreset by rememberSaveable { mutableStateOf<String?>(null) }

    // Local mirrors for optional DSP callbacks so sliders feel instant even if host doesn't wire them.
    var localPreampDb by remember(equalizerState.preampDb) { mutableFloatStateOf(equalizerState.preampDb) }
    var localBalance by remember(equalizerState.balance) { mutableFloatStateOf(equalizerState.balance) }
    var localBassBoost by remember(equalizerState.bassBoostStrength) { mutableFloatStateOf(equalizerState.bassBoostStrength) }
    var localVirtualizer by remember(equalizerState.virtualizerStrength) { mutableFloatStateOf(equalizerState.virtualizerStrength) }
    var localSpeed by remember(playbackSpeed) { mutableFloatStateOf(playbackSpeed) }

    // Preview-only Pro DSP states (no missing model fields invented on EqualizerState/AppSettings).
    var singEnabled by rememberSaveable { mutableStateOf(false) }
    var singLevel by rememberSaveable { mutableFloatStateOf(0.7f) }
    var singMode by rememberSaveable { mutableStateOf(SingVocalMode.VOICE_GATE) }
    var crossfeedEnabled by rememberSaveable { mutableStateOf(false) }
    var crossfeedStrength by rememberSaveable { mutableFloatStateOf(0.5f) }
    var reverbPreset by rememberSaveable { mutableStateOf(ReverbPresetOption.OFF) }

    val activeDevice = remember(connectedDevices, usbDacState) {
        connectedDevices.firstOrNull { it.isActive }
            ?: if (usbDacState.isConnected) {
                AudioOutputDevice(
                    id = "usb_dac",
                    name = usbDacState.deviceName ?: "USB Audio DAC",
                    type = OutputDeviceType.USB_DAC,
                    sampleRateHz = usbDacState.negotiatedSampleRateHz.takeIf { it > 0 } ?: 96000,
                    bitDepth = usbDacState.negotiatedBitDepth.takeIf { it > 0 } ?: 24,
                    channels = 2,
                    isActive = true,
                    supportsBitPerfect = true
                )
            } else {
                null
            }
    }

    val isLossyRouteWarning = (usbDacState.bitPerfectEnabled || settings.usbBitPerfectPreferred) &&
        !usbDacState.isConnected &&
        (activeDevice == null || activeDevice.type == OutputDeviceType.BLUETOOTH_A2DP || activeDevice.type == OutputDeviceType.PHONE_SPEAKER)

    if (showPipelineDialog) {
        AudioPipelineInspectorDialog(
            fidelityScore = fidelityScore,
            equalizerEnabled = equalizerState.enabled,
            bassBoost = localBassBoost,
            virtualizer = localVirtualizer,
            crossfadeSeconds = settings.crossfadeSeconds,
            replayGainEnabled = settings.replayGainEnabled,
            normalizeEnabled = settings.normalizeAudio,
            usbDacState = usbDacState,
            activeDeviceName = activeDevice?.name ?: "Phone Speaker / System Route",
            onDismiss = { showPipelineDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio Lab",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.displaySmall
                    )
                    Text(
                        text = "Fidelity telemetry, 10-band EQ, DSP & USB DAC",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(50))
                        .toggleable(
                            value = equalizerState.enabled,
                            role = Role.Switch,
                            onValueChange = onToggleEq
                        )
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (equalizerState.enabled) "EQ ON" else "EQ OFF",
                        color = if (equalizerState.enabled) colors.accent else colors.textTertiary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = equalizerState.enabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                    )
                }
            }
        }

        // 1. Honest Lossless / NerdStats Card
        item(key = "fidelity_card") {
            HonestLosslessCard(
                fidelityScore = fidelityScore,
                activeRouteName = activeDevice?.name ?: "System Audio Output",
                activeRouteType = activeDevice?.type ?: OutputDeviceType.PHONE_SPEAKER,
                showBreakdown = showBreakdown,
                onToggleBreakdown = { showBreakdown = !showBreakdown },
                onInspectPipeline = {
                    if (onOpenPipeline != null) onOpenPipeline() else showPipelineDialog = true
                }
            )
        }

        // 2. 10-Band Parametric EQ Curve + Controls
        item(key = "eq_curve") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(22.dp), strong = true)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "10-Band Parametric EQ",
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = selectedExtraPreset ?: equalizerState.preset.label,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            selectedExtraPreset = null
                            localPreampDb = 0f
                            localBalance = 0f
                            onPreampChange?.invoke(0f)
                            onBalanceChange?.invoke(0f)
                            if (onResetEq != null) onResetEq() else onSelectPreset(EqPreset.FLAT)
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reset EQ",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }

                SmoothEqCurveCanvas(
                    bands = equalizerState.bands,
                    enabled = equalizerState.enabled,
                    accentColor = colors.accent,
                    gridColor = colors.glassBorder
                )

                // Preset Chips (19 total: 11 EqPreset + 8 Extra audiophile presets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EqPreset.entries.forEach { preset ->
                        GlassChip(
                            label = preset.label,
                            selected = selectedExtraPreset == null && equalizerState.preset == preset,
                            onClick = {
                                selectedExtraPreset = null
                                onSelectPreset(preset)
                            }
                        )
                    }
                    EXTRA_EQ_PRESETS.forEach { extra ->
                        GlassChip(
                            label = extra.label,
                            selected = selectedExtraPreset == extra.label,
                            onClick = {
                                selectedExtraPreset = extra.label
                                extra.gainsDb.forEachIndexed { idx, gain ->
                                    onBandChange(idx, gain)
                                }
                            }
                        )
                    }
                }

                // Preamp & Balance quick sliders
                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.4f))
                LabeledAudioSlider(
                    label = "Preamp",
                    valueText = "${if (localPreampDb >= 0f) "+" else ""}${"%.1f".format(localPreampDb)} dB",
                    value = localPreampDb,
                    valueRange = -12f..12f,
                    enabled = equalizerState.enabled,
                    onValueChange = {
                        localPreampDb = it
                        onPreampChange?.invoke(it)
                    }
                )
                LabeledAudioSlider(
                    label = "Balance",
                    valueText = when {
                        abs(localBalance) < 0.04f -> "Center"
                        localBalance < 0f -> "L ${(abs(localBalance) * 100).roundToInt()}%"
                        else -> "R ${(localBalance * 100).roundToInt()}%"
                    },
                    value = localBalance,
                    valueRange = -1f..1f,
                    enabled = true,
                    onValueChange = {
                        localBalance = it
                        onBalanceChange?.invoke(it)
                    }
                )
            }
        }

        // 10-band sliders card
        item(key = "eq_sliders") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(22.dp))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Band Gain (−12 dB to +12 dB) · Tap freq to zero",
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                equalizerState.bands.forEach { band ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${band.label}Hz",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            modifier = Modifier
                                .weight(0.20f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = equalizerState.enabled) {
                                    selectedExtraPreset = null
                                    onBandChange(band.index, 0f)
                                }
                                .padding(vertical = 8.dp)
                        )
                        Slider(
                            value = band.gainDb,
                            onValueChange = {
                                selectedExtraPreset = null
                                onBandChange(band.index, it)
                            },
                            valueRange = -12f..12f,
                            enabled = equalizerState.enabled,
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent
                            ),
                            modifier = Modifier.weight(0.62f)
                        )
                        Text(
                            text = "${if (band.gainDb >= 0f) "+" else ""}${"%.1f".format(band.gainDb)}",
                            color = if (equalizerState.enabled) colors.textPrimary else colors.textTertiary,
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(0.18f)
                        )
                    }
                }
            }
        }

        // 3. Pro DSP Controls (Bass Boost, Virtualizer/3D Spatial, Vocal Cut/Sing, Compressor, Crossfeed, Reverb)
        item(key = "pro_dsp") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionTitleRow(icon = Icons.Rounded.SurroundSound, title = "Pro DSP & Spatial Audio")

                LabeledAudioSlider(
                    label = "Bass Boost",
                    valueText = "${(localBassBoost * 100).roundToInt()}%",
                    value = localBassBoost,
                    valueRange = 0f..1f,
                    enabled = true,
                    onValueChange = {
                        localBassBoost = it
                        onBassBoostChange?.invoke(it)
                    }
                )
                LabeledAudioSlider(
                    label = "3D Spatial / Virtualizer",
                    valueText = "${(localVirtualizer * 100).roundToInt()}%",
                    value = localVirtualizer,
                    valueRange = 0f..1f,
                    enabled = true,
                    onValueChange = {
                        localVirtualizer = it
                        onVirtualizerChange?.invoke(it)
                    }
                )

                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.4f))

                AccessibleSwitchRow(
                    title = "Night Compressor / Loudness Normalizer",
                    subtitle = "Balances quiet passages and tames sudden peaks",
                    checked = settings.normalizeAudio,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(normalizeAudio = enabled) } }
                )

                AccessibleSwitchRow(
                    title = "Vocal Cut / Karaoke (Sing)",
                    subtitle = "Reduces centered lead vocals for sing-along mode",
                    checked = singEnabled,
                    onCheckedChange = { singEnabled = it }
                )
                AnimatedVisibility(visible = singEnabled) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SingVocalMode.entries.forEach { mode ->
                                GlassChip(
                                    label = mode.label,
                                    selected = singMode == mode,
                                    onClick = { singMode = mode }
                                )
                            }
                        }
                        LabeledAudioSlider(
                            label = "Vocal Attenuation",
                            valueText = "${(singLevel * 100).roundToInt()}%",
                            value = singLevel,
                            valueRange = 0f..1f,
                            enabled = true,
                            onValueChange = { singLevel = it }
                        )
                    }
                }

                AccessibleSwitchRow(
                    title = "Crossfeed (bs2b)",
                    subtitle = "Blends stereo channels for natural headphone staging",
                    checked = crossfeedEnabled,
                    onCheckedChange = { crossfeedEnabled = it }
                )
                AnimatedVisibility(visible = crossfeedEnabled) {
                    LabeledAudioSlider(
                        label = "Crossfeed Level",
                        valueText = "${(crossfeedStrength * 100).roundToInt()}%",
                        value = crossfeedStrength,
                        valueRange = 0f..1f,
                        enabled = true,
                        onValueChange = { crossfeedStrength = it }
                    )
                }

                // Reverb / Room preset selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Reverb / Room Acoustics",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReverbPresetOption.entries.forEach { preset ->
                            GlassChip(
                                label = preset.label,
                                selected = reverbPreset == preset,
                                onClick = { reverbPreset = preset }
                            )
                        }
                    }
                }
            }
        }

        // 4. USB DAC & Bit-Perfect Panel
        item(key = "usb_dac") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionTitleRow(icon = Icons.Rounded.Usb, title = "USB DAC & Bit-Perfect")

                // Status badge row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (usbDacState.isConnected) colors.accent.copy(alpha = 0.14f)
                            else colors.glassFillStrong.copy(alpha = 0.6f)
                        )
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (usbDacState.isConnected) {
                                usbDacState.deviceName ?: "USB DAC Connected"
                            } else {
                                "No USB DAC Connected"
                            },
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = usbDacState.statusMessage,
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (usbDacState.bitPerfectActive) Color(0xFF1DB954).copy(alpha = 0.22f)
                                else colors.glassBorder.copy(alpha = 0.28f)
                            )
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = when {
                                usbDacState.bitPerfectActive -> "EXCLUSIVE"
                                usbDacState.exclusiveModeRequested -> "REQUESTED"
                                else -> "SHARED"
                            },
                            color = if (usbDacState.bitPerfectActive) Color(0xFF5CE68B) else colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (usbDacState.isConnected) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MiniMetricTile(
                            label = "Sample Rate",
                            value = if (usbDacState.negotiatedSampleRateHz > 0) "${"%.1f".format(usbDacState.negotiatedSampleRateHz / 1000f)} kHz" else "Auto",
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricTile(
                            label = "Bit Depth",
                            value = if (usbDacState.negotiatedBitDepth > 0) "${usbDacState.negotiatedBitDepth}-bit" else "Auto",
                            modifier = Modifier.weight(1f)
                        )
                        MiniMetricTile(
                            label = "USB ID",
                            value = if (usbDacState.vendorId != null && usbDacState.productId != null) {
                                "${usbDacState.vendorId.toString(16)}:${usbDacState.productId.toString(16)}"
                            } else "UAC",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (usbDacState.supportedSampleRatesHz.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            usbDacState.supportedSampleRatesHz.forEach { rate ->
                                GlassChip(
                                    label = "${"%.1f".format(rate / 1000f)} kHz",
                                    selected = rate == usbDacState.negotiatedSampleRateHz,
                                    onClick = {}
                                )
                            }
                        }
                    }
                }

                if (isLossyRouteWarning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFFFB74D).copy(alpha = 0.14f))
                            .border(1.dp, Color(0xFFFFB74D).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Route Warning",
                            tint = Color(0xFFFFB74D),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Bit-perfect mode requires a wired USB DAC. Current Bluetooth or speaker route uses Android OS resampling.",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                AccessibleSwitchRow(
                    title = "Bit-Perfect Direct Output",
                    subtitle = "Bypass Android mixer resampling when DAC is attached",
                    checked = usbDacState.bitPerfectEnabled,
                    onCheckedChange = onToggleBitPerfect
                )
                AccessibleSwitchRow(
                    title = "Prefer USB DAC Automatically",
                    subtitle = "Route playback immediately when a USB DAC connects",
                    checked = settings.usbBitPerfectPreferred,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(usbBitPerfectPreferred = enabled) } }
                )

                // Connected Output Devices list
                val displayDevices = if (connectedDevices.isNotEmpty()) {
                    connectedDevices
                } else {
                    listOfNotNull(
                        activeDevice,
                        AudioOutputDevice(
                            id = "speaker",
                            name = "Phone Speaker",
                            type = OutputDeviceType.PHONE_SPEAKER,
                            sampleRateHz = 48000,
                            bitDepth = 16,
                            channels = 2,
                            isActive = activeDevice == null
                        )
                    )
                }
                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.4f))
                Text(
                    text = "Detected Output Routes",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
                displayDevices.forEach { device ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (device.isActive) colors.accent.copy(alpha = 0.12f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = deviceIcon(device.type),
                            contentDescription = null,
                            tint = if (device.isActive) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = device.name,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${"%.1f".format(device.sampleRateHz / 1000f)} kHz · ${device.bitDepth}-bit · ${device.channels}ch" +
                                    if (device.supportsBitPerfect) " · Bit-Perfect" else "",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.labelSmall.tabular()
                            )
                        }
                        if (device.isActive) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Active output",
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Transition & Playback Controls
        item(key = "transitions_playback") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionTitleRow(icon = Icons.Rounded.Tune, title = "Transitions & Playback")

                AccessibleSwitchRow(
                    title = "Gapless Playback",
                    subtitle = "Preload next track for seamless album transitions",
                    checked = settings.gaplessEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(gaplessEnabled = enabled) } }
                )
                AccessibleSwitchRow(
                    title = "Skip Silence",
                    subtitle = "Automatically trim quiet intros and pauses",
                    checked = settings.skipSilenceEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(skipSilenceEnabled = enabled) } }
                )

                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.4f))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Crossfade (Equal-Power)",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = if (settings.crossfadeSeconds < 0.5f) "Off" else "${settings.crossfadeSeconds.roundToInt()}s",
                            color = colors.accent,
                            style = MaterialTheme.typography.labelLarge.tabular()
                        )
                    }
                    Slider(
                        value = settings.crossfadeSeconds,
                        onValueChange = { secs -> onUpdateSettings { it.copy(crossfadeSeconds = secs) } },
                        valueRange = 0f..12f,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.accent,
                            activeTrackColor = colors.accent
                        )
                    )
                    if (settings.crossfadeSeconds >= 0.5f) {
                        EqualPowerCrossfadePreview(accentColor = colors.accent)
                    }
                }

                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.4f))

                AccessibleSwitchRow(
                    title = "ReplayGain Normalization",
                    subtitle = "Consistent loudness with peak-clipping guard",
                    checked = settings.replayGainEnabled,
                    onCheckedChange = { enabled -> onUpdateSettings { it.copy(replayGainEnabled = enabled) } }
                )
                AnimatedVisibility(visible = settings.replayGainEnabled) {
                    LabeledAudioSlider(
                        label = "ReplayGain Preamp",
                        valueText = "${if (settings.replayGainPreampDb >= 0f) "+" else ""}${"%.1f".format(settings.replayGainPreampDb)} dB",
                        value = settings.replayGainPreampDb,
                        valueRange = -12f..12f,
                        enabled = true,
                        onValueChange = { db -> onUpdateSettings { it.copy(replayGainPreampDb = db) } }
                    )
                }

                HorizontalDivider(color = colors.glassBorder.copy(alpha = 0.4f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Playback Speed",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0.75f, 1.0f, 1.15f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                            GlassChip(
                                label = "${if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()}×",
                                selected = abs(localSpeed - speed) < 0.02f,
                                onClick = {
                                    localSpeed = speed
                                    onPlaybackSpeedChange?.invoke(speed)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HonestLosslessCard(
    fidelityScore: AudioFidelityScore?,
    activeRouteName: String,
    activeRouteType: OutputDeviceType,
    showBreakdown: Boolean,
    onToggleBreakdown: () -> Unit,
    onInspectPipeline: () -> Unit
) {
    val colors = LocalSurfColors.current
    val score = fidelityScore?.totalScore ?: 0
    val rawSweepFrac = score / 100f
    val animatedSweep by animateFloatAsState(
        targetValue = (if (rawSweepFrac.isFinite()) rawSweepFrac.coerceIn(0f, 1f) else 0f) * 270f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 240f),
        label = "fidelitySweep"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .liquidGlass(RoundedCornerShape(22.dp), strong = true)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Circular 0-100 Score Gauge
            Box(
                modifier = Modifier.size(82.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    val inset = 6.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(
                        color = colors.glassBorder.copy(alpha = 0.35f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = stroke
                    )
                    if (fidelityScore != null) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(colors.accent, colors.accent.copy(alpha = 0.7f), colors.accent)
                            ),
                            startAngle = 135f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = stroke
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = fidelityScore?.totalScore?.toString() ?: "--",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleLarge.tabular(),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "/ 100",
                        color = colors.textTertiary,
                        style = MaterialTheme.typography.labelSmall.tabular()
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Honest Fidelity & NerdStats",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (fidelityScore != null) {
                    FidelityBadge(
                        tier = fidelityScore.tier,
                        label = "${fidelityScore.tier.badgeText} · ${fidelityScore.codec.displayName}"
                    )
                    Text(
                        text = fidelityScore.detailLine,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall.tabular()
                    )
                } else {
                    Text(
                        text = "Play a track to measure codec, sample rate, bit depth & route.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = deviceIcon(activeRouteType),
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = activeRouteName,
                        color = colors.textTertiary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (fidelityScore != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniMetricTile("Codec", fidelityScore.codec.displayName, Modifier.weight(1f))
                MiniMetricTile("Bitrate", if (fidelityScore.bitrateKbps > 0) "${fidelityScore.bitrateKbps}k" else "--", Modifier.weight(1f))
                MiniMetricTile("Rate", "${"%.1f".format(fidelityScore.sampleRateHz / 1000f)}k", Modifier.weight(1f))
                MiniMetricTile("Depth", "${fidelityScore.bitDepth}-bit", Modifier.weight(1f))
                MiniMetricTile("Ch", "${fidelityScore.channels}ch", Modifier.weight(0.75f))
            }

            AnimatedVisibility(visible = showBreakdown) {
                val b = fidelityScore.breakdown
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BreakdownBar("Codec Integrity", b.codecScore, 30, colors.accent)
                    BreakdownBar("Sample Rate", b.sampleRateScore, 20, colors.accent)
                    BreakdownBar("Bit Depth", b.bitDepthScore, 15, colors.accent)
                    BreakdownBar("Bitrate", b.bitrateScore, 20, colors.accent)
                    BreakdownBar("Channels", b.channelScore, 5, colors.accent)
                    BreakdownBar("USB DAC Bit-Perfect", b.usbDacBonus, 10, Color(0xFF5CE68B))
                    if (b.dynamicRangeNote.isNotBlank()) {
                        Text(
                            text = b.dynamicRangeNote,
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (fidelityScore != null) {
                TextButton(
                    onClick = onToggleBreakdown,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (showBreakdown) "Hide Breakdown" else "Show Breakdown")
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }
            TextButton(
                onClick = onInspectPipeline,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.accent),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Router,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Inspect Signal Path")
            }
        }
    }
}

@Composable
private fun SmoothEqCurveCanvas(
    bands: List<EqualizerBand>,
    enabled: Boolean,
    accentColor: Color,
    gridColor: Color
) {
    val activeColor = if (enabled) accentColor else gridColor.copy(alpha = 0.7f)
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
    ) {
        val midY = size.height / 2f
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        // dB horizontal grid lines (+12, +6, 0, -6, -12)
        listOf(-1f, -0.5f, 0f, 0.5f, 1f).forEach { norm ->
            val y = midY - norm * (size.height * 0.42f)
            drawLine(
                color = if (norm == 0f) gridColor.copy(alpha = 0.65f) else gridColor.copy(alpha = 0.25f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (norm == 0f) 1.5f else 1f,
                pathEffect = if (norm == 0f) null else dashEffect
            )
        }

        if (bands.isNotEmpty()) {
            val stepX = if (bands.size > 1) size.width / (bands.size - 1) else size.width
            val pts = bands.mapIndexed { idx, band ->
                val x = idx * stepX
                val rawNorm = band.gainDb / 12f
                val norm = if (rawNorm.isFinite()) rawNorm.coerceIn(-1f, 1f) else 0f
                Offset(x, midY - norm * (size.height * 0.42f))
            }

            val curvePath = Path().apply {
                moveTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val cx = (p0.x + p1.x) / 2f
                    cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                }
            }

            val fillPath = Path().apply {
                addPath(curvePath)
                lineTo(pts.last().x, midY)
                lineTo(pts.first().x, midY)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(activeColor.copy(alpha = 0.28f), activeColor.copy(alpha = 0.02f))
                )
            )
            drawPath(
                path = curvePath,
                color = activeColor,
                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
            )
            pts.forEach { pt ->
                drawCircle(
                    color = activeColor.copy(alpha = 0.25f),
                    radius = 9f,
                    center = pt
                )
                drawCircle(
                    color = activeColor,
                    radius = 4.5f,
                    center = pt
                )
            }
        }
    }
}

@Composable
private fun EqualPowerCrossfadePreview(accentColor: Color) {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.16f))
    ) {
        val steps = 32
        val outPath = Path()
        val inPath = Path()
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = t * size.width
            val outGain = cos(t * PI / 2.0).toFloat()
            val inGain = sin(t * PI / 2.0).toFloat()
            val yOut = size.height - outGain * (size.height - 8f) - 4f
            val yIn = size.height - inGain * (size.height - 8f) - 4f
            if (i == 0) {
                outPath.moveTo(x, yOut)
                inPath.moveTo(x, yIn)
            } else {
                outPath.lineTo(x, yOut)
                inPath.lineTo(x, yIn)
            }
        }
        drawPath(outPath, accentColor.copy(alpha = 0.55f), style = Stroke(2.5f, cap = StrokeCap.Round))
        drawPath(inPath, accentColor, style = Stroke(2.5f, cap = StrokeCap.Round))
    }
}

@Composable
private fun BreakdownBar(label: String, value: Int, max: Int, barColor: Color) {
    val colors = LocalSurfColors.current
    val frac = (value.toFloat() / max.coerceAtLeast(1)).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.weight(0.42f)
        )
        Box(
            modifier = Modifier
                .weight(0.42f)
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(colors.glassBorder.copy(alpha = 0.25f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(barColor)
            )
        }
        Text(
            text = "$value/$max",
            color = colors.textPrimary,
            style = MaterialTheme.typography.labelSmall.tabular(),
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.16f)
        )
    }
}

@Composable
private fun MiniMetricTile(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalSurfColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(colors.glassFillStrong.copy(alpha = 0.45f))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = colors.textPrimary,
            style = MaterialTheme.typography.labelMedium.tabular(),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            color = colors.textTertiary,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

@Composable
private fun SectionTitleRow(icon: ImageVector, title: String) {
    val colors = LocalSurfColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun LabeledAudioSlider(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit
) {
    val colors = LocalSurfColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (enabled) colors.textPrimary else colors.textTertiary,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = valueText,
                color = if (enabled) colors.accent else colors.textTertiary,
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = if (value.isFinite()) value.coerceIn(valueRange.start, valueRange.endInclusive) else valueRange.start,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent
            )
        )
    }
}

@Composable
private fun AccessibleSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalSurfColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
        )
    }
}

@Composable
private fun AudioPipelineInspectorDialog(
    fidelityScore: AudioFidelityScore?,
    equalizerEnabled: Boolean,
    bassBoost: Float,
    virtualizer: Float,
    crossfadeSeconds: Float,
    replayGainEnabled: Boolean,
    normalizeEnabled: Boolean,
    usbDacState: UsbDacState,
    activeDeviceName: String,
    onDismiss: () -> Unit
) {
    val colors = LocalSurfColors.current
    val stages = listOf(
        Triple(
            "1. Decoder",
            fidelityScore?.let { "${it.codec.displayName} · ${it.sampleRateHz / 1000f} kHz · ${it.bitDepth}-bit" }
                ?: "Media3 ExoPlayer (PCM Float32)",
            true
        ),
        Triple(
            "2. DSP / EQ",
            buildList {
                if (equalizerEnabled) add("10-Band EQ")
                if (bassBoost > 0.01f) add("Bass ${(bassBoost * 100).roundToInt()}%")
                if (virtualizer > 0.01f) add("Spatial ${(virtualizer * 100).roundToInt()}%")
                if (replayGainEnabled) add("ReplayGain")
                if (normalizeEnabled) add("Normalizer")
            }.ifEmpty { listOf("Bypassed (clean path)") }.joinToString(" · "),
            equalizerEnabled || bassBoost > 0.01f || virtualizer > 0.01f || replayGainEnabled || normalizeEnabled
        ),
        Triple(
            "3. Resampler",
            if (usbDacState.bitPerfectActive) "Bypassed (Bit-Perfect direct)" else "Android OS Mixer (48 kHz)",
            !usbDacState.bitPerfectActive
        ),
        Triple(
            "4. Mixer",
            if (crossfadeSeconds >= 0.5f) "Equal-Power Crossfade (${crossfadeSeconds.roundToInt()}s)" else "Gapless Direct",
            crossfadeSeconds >= 0.5f
        ),
        Triple(
            "5. Output",
            activeDeviceName + if (usbDacState.bitPerfectActive) " · Exclusive" else "",
            true
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceElevated,
        title = {
            Text(
                text = "5-Stage Audio Pipeline",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                stages.forEachIndexed { idx, (name, detail, active) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (active) colors.accent.copy(alpha = 0.12f)
                                else colors.glassFillStrong.copy(alpha = 0.45f)
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (active) colors.accent else colors.textTertiary)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = name,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = detail,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall.tabular()
                            )
                        }
                    }
                    if (idx < stages.lastIndex) {
                        Box(
                            modifier = Modifier
                                .padding(start = 16.dp)
                                .width(2.dp)
                                .height(8.dp)
                                .background(colors.glassBorder.copy(alpha = 0.5f))
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = colors.accent)
            }
        }
    )
}

private fun deviceIcon(type: OutputDeviceType): ImageVector = when (type) {
    OutputDeviceType.USB_DAC -> Icons.Rounded.Usb
    OutputDeviceType.WIRED_HEADPHONES,
    OutputDeviceType.BLUETOOTH_A2DP,
    OutputDeviceType.BLUETOOTH_LE_AUDIO -> Icons.Rounded.Headphones
    OutputDeviceType.CAST_OR_REMOTE -> Icons.Rounded.Router
    OutputDeviceType.PHONE_SPEAKER -> Icons.Rounded.Speaker
}
