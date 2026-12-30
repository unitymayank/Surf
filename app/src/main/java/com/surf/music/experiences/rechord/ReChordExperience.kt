package com.surf.music.experiences.rechord

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Authentic ReChord dark palette (from ReChord/app/.../ui/theme/Theme.kt & BITPERFECT-ROUTING.md)
private val RcSurface = Color(0xFF0D0D0F)
private val RcContainer = Color(0xFF141416)
private val RcContainerHigh = Color(0xFF1C1C1E)
private val RcContainerHighest = Color(0xFF242426)
private val RcOutline = Color(0xFF2C2C2E)
private val RcTextPrimary = Color(0xFFFFFFFF)
private val RcTextSecondary = Color(0xFFD1D1D6)
private val RcTextMuted = Color(0xFF8E8E93)
private val RcAccentRed = Color(0xFFFA2D48)
private val RcMintBitPerfect = Color(0xFF34D399)
private val RcTapeBrown = Color(0xFF5C3A21)

private enum class ReChordNavTab(val label: String) {
    DECK("Deck"),
    LIBRARY("Library"),
    PIPELINE("DAC"),
    SEARCH("Search")
}

private enum class ReChordDeckMode(val label: String) {
    VINYL("Vinyl"),
    POSTER("Poster"),
    TAPE_DECK("Tape deck"),
    SPEAKER("Speaker")
}

private enum class ReChordVinylFinish(val label: String, val outer: Color, val mid: Color, val sheen: Color) {
    BLACK("Black", Color(0xFF09090B), Color(0xFF1D1D22), Color(0xFF4B4B55)),
    GOLD_RECORD("Gold", Color(0xFF5A400D), Color(0xFFCFA238), Color(0xFFF6E08B)),
    COBALT("Cobalt", Color(0xFF091B3A), Color(0xFF1E4C9A), Color(0xFF60A5FA)),
    CRIMSON("Crimson", Color(0xFF320810), Color(0xFF8C142B), Color(0xFFFA2D48)),
    GALAXY("Galaxy", Color(0xFF140C29), Color(0xFF432078), Color(0xFFA78BFA)),
    EMERALD("Smoked Mint", Color(0xFF07231A), Color(0xFF116149), Color(0xFF34D399))
}

/**
 * ReChord visual-parity experience (clean-room implementation using Surf's single PlaybackService):
 * - Authentic ReChord obsidian dark hierarchy (`#0D0D0F`..`#2C2C2E`), `AccentRed` (`#FA2D48`), mint Bit-Perfect badge
 * - iOS 26-inspired floating liquid-glass nav pill with standalone circular Search button
 * - 4 Now Playing skins: Vinyl (6 finishes + polar law-of-cosines tonearm), Poster (Mochy-inspired display typography
 *   + rim visualizer), Tape Deck (dual metallic reels + brown tape pack + transport head/capstan), Speaker (8-screw cone)
 * - Direct USB DAC Bit-Perfect pipeline panel & Local Hi-Res scanner
 */
object ReChordExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.RECHORD)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val scope = rememberCoroutineScope()

        val playbackState by player.playbackState.collectAsState()
        val dacState by player.usbDacState.collectAsState()
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)

        var activeTab by rememberSaveable { mutableStateOf(ReChordNavTab.DECK) }
        var deckMode by rememberSaveable { mutableStateOf(ReChordDeckMode.VINYL) }
        var finish by rememberSaveable { mutableStateOf(ReChordVinylFinish.BLACK) }
        var showLocalOnly by rememberSaveable { mutableStateOf(false) }
        var searchQuery by rememberSaveable { mutableStateOf("") }
        var isScanning by remember { mutableStateOf(false) }

        // Continuous 28 deg/s turntable spin matching ReChord VinylRecord.kt
        var spinDeg by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(playbackState.isPlaying) {
            if (!playbackState.isPlaying) return@LaunchedEffect
            var lastNs = 0L
            while (true) {
                withFrameNanos { ns ->
                    if (lastNs != 0L) {
                        val dt = (ns - lastNs) / 1_000_000_000f
                        spinDeg = (spinDeg + dt * 28f) % 360f
                    }
                    lastNs = ns
                }
            }
        }

        val catalog = remember(allTracks, showLocalOnly) {
            val base = allTracks.ifEmpty { data.demoTracks }
            if (showLocalOnly) base.filter { it.source == TrackSource.LOCAL_HIRES } else base
        }
        val searchResults = remember(searchQuery, allTracks) {
            val base = allTracks.ifEmpty { data.demoTracks }
            if (searchQuery.isBlank()) base else FuzzySearchEngine.rankTracks(searchQuery, base)
        }
        val activeTrack = playbackState.currentTrack ?: catalog.firstOrNull()
        val isBitPerfect = dacState.isConnected && dacState.bitPerfectActive

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(RcSurface)
                .statusBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Sleek ReChord top header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "ReChord",
                                color = RcTextPrimary,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.5).sp
                                )
                            )
                            if (isBitPerfect) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(RcMintBitPerfect.copy(alpha = 0.16f))
                                        .border(1.dp, RcMintBitPerfect.copy(alpha = 0.55f), CircleShape)
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "BIT-PERFECT",
                                        color = RcMintBitPerfect,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (dacState.isConnected) {
                                dacState.deviceName ?: "Direct USB DAC"
                            } else {
                                "Audiophile skins · USB DAC · Hi-Res"
                            },
                            color = RcTextMuted,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = context.onOpenExperienceSettings,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(RcContainerHigh)
                            .border(1.dp, RcOutline, CircleShape)
                    ) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = "Switch experience",
                            tint = RcTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Tab content
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "rcTab",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        ReChordNavTab.DECK -> LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Skin switcher pill row
                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ReChordDeckMode.entries.forEach { m ->
                                        RcPillChip(
                                            label = m.label,
                                            selected = deckMode == m,
                                            onClick = { deckMode = m }
                                        )
                                    }
                                }
                            }

                            // Active Now Playing Skin Stage
                            if (activeTrack != null) {
                                item {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(28.dp))
                                            .background(RcContainer)
                                            .border(1.dp, RcOutline, RoundedCornerShape(28.dp))
                                            .padding(horizontal = 18.dp, vertical = 20.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(14.dp)
                                    ) {
                                        when (deckMode) {
                                            ReChordDeckMode.VINYL -> ReChordVinylStage(
                                                track = activeTrack,
                                                finish = finish,
                                                spinDeg = spinDeg,
                                                isPlaying = playbackState.isPlaying,
                                                progress = if (playbackState.durationMs > 0L) {
                                                    (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
                                                } else 0f,
                                                onSelectFinish = { finish = it }
                                            )

                                            ReChordDeckMode.POSTER -> ReChordPosterStage(
                                                track = activeTrack,
                                                spinDeg = spinDeg,
                                                isPlaying = playbackState.isPlaying
                                            )

                                            ReChordDeckMode.TAPE_DECK -> ReChordTapeDeckStage(
                                                track = activeTrack,
                                                spinDeg = spinDeg
                                            )

                                            ReChordDeckMode.SPEAKER -> ReChordSpeakerStage(
                                                track = activeTrack,
                                                spinDeg = spinDeg,
                                                isPlaying = playbackState.isPlaying
                                            )
                                        }

                                        // Track title + artist + lossless badge
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Text(
                                                text = activeTrack.title,
                                                color = RcTextPrimary,
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center
                                            )
                                            Text(
                                                text = activeTrack.artist,
                                                color = RcTextMuted,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            val fidelity = playbackState.audioFidelity
                                            val pillColor = if (isBitPerfect) RcMintBitPerfect else RcTextSecondary
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(pillColor.copy(alpha = 0.14f))
                                                    .border(1.dp, pillColor.copy(alpha = 0.35f), CircleShape)
                                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    if (isBitPerfect) Icons.Rounded.Verified else Icons.Rounded.GraphicEq,
                                                    contentDescription = null,
                                                    tint = pillColor,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = buildString {
                                                        append(if (isBitPerfect) "Bit-Perfect" else (fidelity?.tier?.label ?: activeTrack.codec))
                                                        append(" · ")
                                                        append(if (activeTrack.sampleRateHz >= 1000) "${activeTrack.sampleRateHz / 1000} kHz" else "${activeTrack.sampleRateHz} Hz")
                                                        append(" / ${activeTrack.bitDepth}-bit")
                                                        if (fidelity != null) append(" · ${fidelity.totalScore}")
                                                    },
                                                    color = pillColor,
                                                    style = MaterialTheme.typography.labelSmall.tabular()
                                                )
                                            }
                                        }

                                        // Scrubber
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            val dur = playbackState.durationMs.coerceAtLeast(1L)
                                            val pos = playbackState.positionMs.coerceIn(0L, dur)
                                            Slider(
                                                value = pos.toFloat() / dur.toFloat(),
                                                onValueChange = { frac ->
                                                    if (playbackState.durationMs > 0L) {
                                                        player.seekTo((frac * playbackState.durationMs).toLong())
                                                    }
                                                },
                                                colors = SliderDefaults.colors(
                                                    thumbColor = RcTextPrimary,
                                                    activeTrackColor = RcAccentRed,
                                                    inactiveTrackColor = RcOutline
                                                ),
                                                modifier = Modifier.fillMaxWidth().height(24.dp)
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(formatDurationMs(playbackState.positionMs), color = RcTextMuted, style = MaterialTheme.typography.labelSmall.tabular())
                                                Text(formatDurationMs(playbackState.durationMs), color = RcTextMuted, style = MaterialTheme.typography.labelSmall.tabular())
                                            }
                                        }

                                        // Transport row
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(22.dp)
                                        ) {
                                            IconButton(
                                                onClick = player::skipPrevious,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = RcTextPrimary, modifier = Modifier.size(30.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (playbackState.currentTrack == null) {
                                                        player.playTrack(activeTrack, catalog)
                                                    } else {
                                                        player.togglePlayPause()
                                                    }
                                                },
                                                modifier = Modifier
                                                    .size(60.dp)
                                                    .clip(CircleShape)
                                                    .background(RcAccentRed)
                                            ) {
                                                Icon(
                                                    if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Play/Pause",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(32.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = player::skipNext,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = RcTextPrimary, modifier = Modifier.size(30.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            // Up Next preview
                            item {
                                Text(
                                    text = "Hi-Res Picks",
                                    color = RcTextPrimary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            items(catalog.take(5), key = { "rc_deck_${it.id}" }) { t ->
                                TrackRow(
                                    track = t,
                                    isCurrent = playbackState.currentTrack?.id == t.id,
                                    isPlaying = playbackState.isPlaying,
                                    onClick = { player.playTrack(t, catalog) }
                                )
                            }
                        }

                        ReChordNavTab.LIBRARY -> LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RcPillChip("All", !showLocalOnly) { showLocalOnly = false }
                                        RcPillChip("Local Hi-Res", showLocalOnly) { showLocalOnly = true }
                                    }
                                    Button(
                                        onClick = {
                                            isScanning = true
                                            scope.launch(Dispatchers.IO) {
                                                val scanned = data.localHiResScanner.scan()
                                                if (scanned.isNotEmpty()) data.libraryRepository.upsertTracks(scanned)
                                                isScanning = false
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = RcContainerHighest, contentColor = RcTextPrimary),
                                        enabled = !isScanning,
                                        modifier = Modifier.height(44.dp)
                                    ) {
                                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isScanning) "Scanning…" else "Scan")
                                    }
                                }
                            }
                            item {
                                Text(
                                    text = "FLAC · ALAC · AIFF · MKA · WAV · DSD (.cue split)",
                                    color = RcTextMuted,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            items(catalog, key = { "rc_lib_${it.id}" }) { t ->
                                TrackRow(
                                    track = t,
                                    isCurrent = playbackState.currentTrack?.id == t.id,
                                    isPlaying = playbackState.isPlaying,
                                    onClick = { player.playTrack(t, catalog) }
                                )
                            }
                        }

                        ReChordNavTab.PIPELINE -> LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                val score = playbackState.audioFidelity?.totalScore ?: if (isBitPerfect) 100 else 86
                                val grade = if (isBitPerfect) "Bit-Perfect" else (playbackState.audioFidelity?.tier?.label ?: "Original Quality")
                                val accent = if (isBitPerfect) RcMintBitPerfect else RcAccentRed
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(RcContainer)
                                        .border(1.dp, RcOutline, RoundedCornerShape(24.dp))
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("AUDIO FIDELITY", color = RcTextMuted, style = MaterialTheme.typography.labelSmall)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        Text(
                                            text = "$score / 100",
                                            color = accent,
                                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold).tabular()
                                        )
                                        Text(grade, color = RcTextPrimary, style = MaterialTheme.typography.titleMedium)
                                    }
                                    Text(
                                        text = if (isBitPerfect) {
                                            "Direct mixer-bypassing USB path active. Exact sample rate & lossless depth."
                                        } else {
                                            "Standard Android output path. Connect a USB DAC to unlock Bit-Perfect PCM / DSD."
                                        },
                                        color = RcTextMuted,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(RcContainerHigh)
                                        .border(1.dp, RcOutline, RoundedCornerShape(20.dp))
                                        .toggleable(
                                            value = dacState.bitPerfectEnabled,
                                            role = Role.Switch,
                                            onValueChange = player::setBitPerfectEnabled
                                        )
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Usb,
                                            contentDescription = null,
                                            tint = if (dacState.isConnected) RcMintBitPerfect else RcTextMuted
                                        )
                                        Column {
                                            Text("Direct USB Bit-Perfect", color = RcTextPrimary, style = MaterialTheme.typography.titleSmall)
                                            Text(dacState.statusMessage, color = RcTextMuted, style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                    Switch(
                                        checked = dacState.bitPerfectEnabled,
                                        onCheckedChange = null,
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = RcMintBitPerfect
                                        )
                                    )
                                }
                            }

                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(RcContainer)
                                        .border(1.dp, RcOutline, RoundedCornerShape(20.dp))
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Signal Chain", color = RcTextPrimary, style = MaterialTheme.typography.titleMedium)
                                    RcPipelineRow("Driver", if (isBitPerfect) "Direct USB (Exclusive)" else "Android AudioTrack")
                                    RcPipelineRow("Format", activeTrack?.let { "${it.codec} · ${it.sampleRateHz / 1000} kHz / ${it.bitDepth}-bit" } ?: "Idle")
                                    RcPipelineRow("DSD Mode", if (isBitPerfect) "Auto (Native / DoP)" else "PCM Decimation")
                                    RcPipelineRow("Buffer Profile", "Balanced (30 ms / 15 transfers)")
                                    RcPipelineRow("Volume Safety", "Hardware Gain · -40 dB start")
                                }
                            }
                        }

                        ReChordNavTab.SEARCH -> LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search tracks, Hi-Res albums, artists…", color = RcTextMuted) },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = RcAccentRed) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = RcTextMuted)
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = RcAccentRed,
                                        unfocusedBorderColor = RcOutline,
                                        focusedTextColor = RcTextPrimary,
                                        unfocusedTextColor = RcTextPrimary,
                                        focusedContainerColor = RcContainerHigh,
                                        unfocusedContainerColor = RcContainerHigh
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            items(searchResults, key = { "rc_s_${it.id}" }) { t ->
                                TrackRow(
                                    track = t,
                                    isCurrent = playbackState.currentTrack?.id == t.id,
                                    isPlaying = playbackState.isPlaying,
                                    onClick = { player.playTrack(t, searchResults) }
                                )
                            }
                        }
                    }
                }
            }

            // ReChord iOS 26-inspired floating glass tab pill + separate circular Search button
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp)
                        .clip(CircleShape)
                        .background(RcContainerHigh.copy(alpha = 0.92f))
                        .border(1.dp, RcOutline, CircleShape)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    listOf(
                        ReChordNavTab.DECK to Icons.Rounded.Album,
                        ReChordNavTab.LIBRARY to Icons.Rounded.LibraryMusic,
                        ReChordNavTab.PIPELINE to Icons.Rounded.Usb
                    ).forEach { (tab, icon) ->
                        val selected = activeTab == tab
                        Row(
                            modifier = Modifier
                                .height(46.dp)
                                .clip(CircleShape)
                                .background(if (selected) RcContainerHighest else Color.Transparent)
                                .clickable { activeTab = tab }
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                icon,
                                contentDescription = tab.label,
                                tint = if (selected) RcAccentRed else RcTextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = tab.label,
                                color = if (selected) RcTextPrimary else RcTextMuted,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }

                // Standalone circular Search button (matches GlassNavBar.kt iOS 26 layout)
                val searchSelected = activeTab == ReChordNavTab.SEARCH
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(CircleShape)
                        .background(if (searchSelected) RcAccentRed else RcContainerHigh.copy(alpha = 0.92f))
                        .border(1.dp, if (searchSelected) RcAccentRed else RcOutline, CircleShape)
                        .clickable { activeTab = ReChordNavTab.SEARCH },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "Search",
                        tint = if (searchSelected) Color.White else RcTextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReChordVinylStage(
    track: Track,
    finish: ReChordVinylFinish,
    spinDeg: Float,
    isPlaying: Boolean,
    progress: Float,
    onSelectFinish: (ReChordVinylFinish) -> Unit
) {
    val targetRFrac = if (isPlaying) 0.952f - progress * 0.387f else 1.07f
    val animRFrac by animateFloatAsState(
        targetValue = targetRFrac,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 110f),
        label = "rcTonearm"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            // Spinning wax disc with grooves + sheen
            Box(
                modifier = Modifier
                    .fillMaxSize(0.88f)
                    .rotate(spinDeg),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    drawCircle(
                        Brush.radialGradient(listOf(finish.mid, finish.outer, finish.mid, finish.outer)),
                        radius = r
                    )
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(
                                Color.Transparent,
                                finish.sheen.copy(alpha = 0.25f),
                                Color.Transparent,
                                finish.sheen.copy(alpha = 0.18f),
                                Color.Transparent
                            )
                        ),
                        radius = r
                    )
                    for (i in 1..14) {
                        drawCircle(
                            Color.White.copy(alpha = if (i % 3 == 0) 0.10f else 0.045f),
                            radius = r * (0.40f + i * 0.041f),
                            style = Stroke(1.1f)
                        )
                    }
                    drawCircle(RcOutline, radius = r - 1f, style = Stroke(2.2f))
                }
                ArtworkCard(
                    track = track,
                    shape = CircleShape,
                    showGlyph = false,
                    modifier = Modifier
                        .fillMaxSize(0.37f)
                        .border(2.dp, finish.sheen.copy(alpha = 0.7f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(RcSurface)
                        .border(1.5.dp, RcTextSecondary, CircleShape)
                )
            }

            // Polar law-of-cosines tonearm matching ReChord RecordGeometry
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val discR = size.minDimension * 0.44f
                val pivot = Offset(size.width * 0.89f, size.height * 0.12f)
                val dist = hypot((pivot.x - c.x).toDouble(), (pivot.y - c.y).toDouble()).toFloat()
                val armLen = dist * 0.92f
                val targetR = (discR * animRFrac).coerceAtLeast(discR * 0.50f)
                val cosA = ((dist * dist + armLen * armLen - targetR * targetR) / (2f * dist * armLen)).coerceIn(-1f, 1f)
                val a = atan2(c.y - pivot.y, c.x - pivot.x) - acos(cosA.toDouble()).toFloat()
                val head = Offset(
                    pivot.x + cos(a.toDouble()).toFloat() * armLen,
                    pivot.y + sin(a.toDouble()).toFloat() * armLen
                )
                // Pivot assembly
                drawCircle(Color(0xFF2C2C2E), radius = 20f, center = pivot)
                drawCircle(Color(0xFF8E8E93), radius = 12f, center = pivot)
                // Arm wand
                drawLine(Color(0xFFD1D1D6), pivot, head, strokeWidth = 6f, cap = StrokeCap.Round)
                // Cartridge & red stylus indicator
                drawCircle(Color(0xFF1C1C1E), radius = 10f, center = head)
                drawCircle(RcAccentRed, radius = 4.5f, center = head)
            }
        }

        // Vinyl Studio finish chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReChordVinylFinish.entries.forEach { f ->
                RcPillChip(
                    label = f.label,
                    selected = finish == f,
                    onClick = { onSelectFinish(f) }
                )
            }
        }
    }
}

@Composable
private fun ReChordPosterStage(
    track: Track,
    spinDeg: Float,
    isPlaying: Boolean
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = (track.genre ?: "HIGH RESOLUTION AUDIO").uppercase(),
            color = RcAccentRed,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = track.title.uppercase(),
            color = RcTextPrimary,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.1).sp,
                lineHeight = 32.sp
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center
        ) {
            // Subtle rim audio-reactive visualizer rings (PosterSpectrumTap visual language)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val baseR = size.minDimension * 0.43f
                val bars = 36
                for (i in 0 until bars) {
                    val angle = (i.toFloat() / bars) * (2f * PI.toFloat())
                    val energy = if (isPlaying) {
                        0.25f + 0.75f * kotlin.math.abs(sin(spinDeg * 0.14f + i * 0.7f))
                    } else 0.15f
                    val inner = baseR
                    val outer = baseR + 14f * energy
                    drawLine(
                        color = RcAccentRed.copy(alpha = 0.25f + 0.55f * energy),
                        start = Offset(center.x + cos(angle) * inner, center.y + sin(angle) * inner),
                        end = Offset(center.x + cos(angle) * outer, center.y + sin(angle) * outer),
                        strokeWidth = 3f,
                        cap = StrokeCap.Round
                    )
                }
            }
            ArtworkCard(
                track = track,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .size(126.dp)
                    .border(1.dp, RcOutline, RoundedCornerShape(18.dp))
            )
        }
    }
}

@Composable
private fun ReChordTapeDeckStage(
    track: Track,
    spinDeg: Float
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xFF1A1A1D))
            .border(1.dp, RcOutline, RoundedCornerShape(20.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(1.0f to "SUPPLY", 1.35f to "TAKE-UP").forEach { (speed, label) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .size(84.dp)
                            .rotate(spinDeg * speed),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val r = size.minDimension / 2f
                            // Machined aluminum flange
                            drawCircle(Color(0xFF2C2C2E), radius = r)
                            // Wound brown magnetic tape pack
                            drawCircle(RcTapeBrown, radius = r * 0.78f)
                            drawCircle(Color(0xFF1F1F23), radius = r * 0.44f)
                            // 3 reel window cutouts
                            for (i in 0..2) {
                                val angle = (i * 120f) * (PI.toFloat() / 180f)
                                val p = Offset(
                                    size.width / 2f + cos(angle) * r * 0.62f,
                                    size.height / 2f + sin(angle) * r * 0.62f
                                )
                                drawCircle(Color(0xFFD1D1D6).copy(alpha = 0.85f), radius = r * 0.14f, center = p)
                            }
                            drawCircle(Color(0xFF8E8E93), radius = r - 1f, style = Stroke(2.2f))
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(RcAccentRed)
                        )
                    }
                    Text(label, color = RcTextMuted, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                }
            }
        }
        // Lower transport bar (guide rollers, head & capstan)
        Canvas(modifier = Modifier.fillMaxWidth().height(18.dp)) {
            val y = size.height / 2f
            drawLine(RcTapeBrown, Offset(size.width * 0.14f, y), Offset(size.width * 0.86f, y), strokeWidth = 4f)
            drawRoundRect(
                color = Color(0xFF8E8E93),
                topLeft = Offset(size.width * 0.42f, 2f),
                size = Size(size.width * 0.16f, size.height - 4f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawCircle(Color(0xFFD1D1D6), radius = 6f, center = Offset(size.width * 0.16f, y))
            drawCircle(Color(0xFFD1D1D6), radius = 6f, center = Offset(size.width * 0.84f, y))
        }
        Text(
            text = "${track.codec} · ${track.sampleRateHz / 1000} kHz / ${track.bitDepth}-bit MASTER",
            color = RcTextSecondary,
            style = MaterialTheme.typography.labelSmall.tabular()
        )
    }
}

@Composable
private fun ReChordSpeakerStage(
    track: Track,
    spinDeg: Float,
    isPlaying: Boolean
) {
    val excursion = if (isPlaying) 1.0f + sin(spinDeg * 0.28f) * 0.045f else 1.0f
    Box(
        modifier = Modifier.size(192.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.minDimension / 2f
            // Frame & surround
            drawCircle(Color(0xFF1F1F23), radius = r)
            drawCircle(Color(0xFF2C2C2E), radius = r * 0.90f, style = Stroke(8f))
            // 8 perimeter screws matching ReChord SPEAKER_SCREWS
            val screws = floatArrayOf(-10f, 35f, 80f, 125f, 170f, 215f, 260f, 305f)
            screws.forEach { deg ->
                val rad = deg * (PI.toFloat() / 180f)
                drawCircle(
                    color = Color(0xFF8E8E93),
                    radius = 4.5f,
                    center = Offset(c.x + cos(rad) * r * 0.94f, c.y + sin(rad) * r * 0.94f)
                )
            }
            // Woofer cone with concentric ridges
            val coneR = r * 0.72f * excursion
            drawCircle(
                Brush.radialGradient(listOf(Color(0xFF2A2A2E), Color(0xFF141416), Color(0xFF0A0A0C))),
                radius = coneR
            )
            for (i in 1..6) {
                drawCircle(Color.White.copy(alpha = 0.06f), radius = coneR * (0.45f + i * 0.085f), style = Stroke(1.2f))
            }
        }
        ArtworkCard(
            track = track,
            shape = CircleShape,
            showGlyph = false,
            modifier = Modifier
                .size((66f * excursion).dp)
                .border(2.dp, RcAccentRed.copy(alpha = 0.7f), CircleShape)
        )
    }
}

@Composable
private fun RcPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (selected) RcAccentRed else RcContainerHigh)
            .border(1.dp, if (selected) RcAccentRed else RcOutline, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else RcTextSecondary,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        )
    }
}

@Composable
private fun RcPipelineRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = RcTextMuted, style = MaterialTheme.typography.bodySmall)
        Text(value, color = RcTextPrimary, style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium).tabular())
    }
}
