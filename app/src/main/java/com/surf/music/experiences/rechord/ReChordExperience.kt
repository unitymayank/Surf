package com.surf.music.experiences.rechord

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.TrackSource
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class ReChordDeckMode(val label: String) {
    VINYL("Vinyl"),
    POSTER("Poster"),
    TAPE_DECK("Tape Deck"),
    SPEAKER("Speaker")
}

private enum class ReChordVinylFinish(val label: String, val outer: Color, val mid: Color) {
    OBSIDIAN("Obsidian", Color(0xFF0A0B0E), Color(0xFF1F232C)),
    COBALT("Cobalt", Color(0xFF0B1A33), Color(0xFF1D3F73)),
    CRIMSON("Crimson", Color(0xFF2D0B12), Color(0xFF6B1E2E)),
    AMBER("Amber", Color(0xFF2E1E08), Color(0xFF7A5012)),
    ICE("Ice", Color(0xFF172532), Color(0xFF395B78)),
    EMERALD("Emerald", Color(0xFF08241C), Color(0xFF14644B))
}

private val ReChordAccent = Color(0xFFFBBF24)
private val ReChordBg = Color(0xFF0C0A08)

/**
 * ReChord-inspired audiophile Hi-Res experience:
 * Interactive Vinyl (6 finishes + polar tonearm), Poster editorial skin,
 * dual-reel Tape Deck, Speaker cone, USB DAC bit-perfect panel, and local Hi-Res scanner.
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

        var deckMode by rememberSaveable { mutableStateOf(ReChordDeckMode.VINYL) }
        var finish by rememberSaveable { mutableStateOf(ReChordVinylFinish.OBSIDIAN) }
        var showLocalOnly by rememberSaveable { mutableStateOf(false) }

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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ReChordBg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("ReChord", color = ReChordAccent, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black))
                    Text("Audiophile · Vinyl · USB DAC Bit-Perfect", color = Color(0xFFA8A29E), style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = context.onOpenExperienceSettings, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = ReChordAccent)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // USB DAC Bit-Perfect Status Banner
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(RoundedCornerShape(18.dp), strong = true)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Usb, contentDescription = null, tint = if (dacState.isConnected) ReChordAccent else Color(0xFF78716C))
                            Column {
                                Text(dacState.deviceName ?: "USB DAC Direct", color = Color.White, style = MaterialTheme.typography.titleSmall)
                                Text(dacState.statusMessage, color = Color(0xFFA8A29E), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Switch(checked = dacState.bitPerfectEnabled, onCheckedChange = player::setBitPerfectEnabled)
                    }
                }

                // Deck mode selector (Vinyl / Poster / Tape Deck / Speaker)
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ReChordDeckMode.entries.forEach { m ->
                            GlassChip(label = m.label, selected = deckMode == m, onClick = { deckMode = m })
                        }
                    }
                }

                // Active Deck Stage
                val track = playbackState.currentTrack
                if (track != null) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(Color(0xFF171310))
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            when (deckMode) {
                                ReChordDeckMode.VINYL -> {
                                    val prog = if (playbackState.durationMs > 0L) (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) else 0f
                                    val targetRFrac = if (playbackState.isPlaying) 0.90f - prog * 0.47f else 1.08f
                                    val animRFrac by animateFloatAsState(targetRFrac, spring(dampingRatio = 0.8f, stiffness = 120f), label = "rcArm")

                                    Box(modifier = Modifier.fillMaxWidth(0.76f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                        Box(modifier = Modifier.fillMaxSize(0.86f).rotate(spinDeg), contentAlignment = Alignment.Center) {
                                            Canvas(modifier = Modifier.fillMaxSize()) {
                                                val r = size.minDimension / 2f
                                                drawCircle(Brush.radialGradient(listOf(finish.mid, finish.outer, finish.mid, finish.outer)), radius = r)
                                                for (i in 1..12) {
                                                    drawCircle(Color.White.copy(alpha = 0.08f), radius = r * (0.42f + i * 0.045f), style = Stroke(1.2f))
                                                }
                                            }
                                            ArtworkCard(track = track, shape = CircleShape, showGlyph = false, modifier = Modifier.fillMaxSize(0.36f).border(2.dp, ReChordAccent, CircleShape))
                                        }
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            val c = Offset(size.width / 2f, size.height / 2f)
                                            val discR = size.minDimension * 0.43f
                                            val pivot = Offset(size.width * 0.88f, size.height * 0.14f)
                                            val dist = hypot((pivot.x - c.x).toDouble(), (pivot.y - c.y).toDouble()).toFloat()
                                            val armLen = dist * 0.90f
                                            val targetR = (discR * animRFrac).coerceAtLeast(discR * 0.41f)
                                            val cosA = ((dist * dist + armLen * armLen - targetR * targetR) / (2f * dist * armLen)).coerceIn(-1f, 1f)
                                            val a = atan2(c.y - pivot.y, c.x - pivot.x) - acos(cosA.toDouble()).toFloat()
                                            val head = Offset(pivot.x + cos(a.toDouble()).toFloat() * armLen, pivot.y + sin(a.toDouble()).toFloat() * armLen)
                                            drawLine(Color(0xFFD6D3D1), pivot, head, strokeWidth = 6.5f, cap = StrokeCap.Round)
                                            drawCircle(Color(0xFFA8A29E), radius = 14f, center = pivot)
                                            drawCircle(ReChordAccent, radius = 8f, center = head)
                                        }
                                    }
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        ReChordVinylFinish.entries.forEach { f ->
                                            GlassChip(label = f.label, selected = finish == f, onClick = { finish = f })
                                        }
                                    }
                                }

                                ReChordDeckMode.POSTER -> {
                                    Text((track.genre ?: "MASTER TAPE").uppercase(), color = ReChordAccent, style = MaterialTheme.typography.labelMedium)
                                    Text(track.title.uppercase(), color = Color.White, textAlign = TextAlign.Center, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black, lineHeight = 32.sp))
                                    Text(track.artist, color = Color(0xFFD6D3D1), style = MaterialTheme.typography.titleMedium)
                                    ArtworkCard(track = track, shape = RoundedCornerShape(16.dp), modifier = Modifier.size(130.dp))
                                }

                                ReChordDeckMode.TAPE_DECK -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(120.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(Color(0xFF231F1C))
                                            .border(1.dp, ReChordAccent.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                                            .padding(20.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        repeat(2) {
                                            Box(
                                                modifier = Modifier
                                                    .size(64.dp)
                                                    .rotate(spinDeg * 1.4f)
                                                    .clip(CircleShape)
                                                    .background(Color(0xFF0A0A0A))
                                                    .border(3.dp, ReChordAccent, CircleShape),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Album, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                            }
                                        }
                                    }
                                    Text("${track.codec} · ${track.sampleRateHz / 1000}kHz / ${track.bitDepth}-bit", color = ReChordAccent, style = MaterialTheme.typography.labelLarge.tabular())
                                }

                                ReChordDeckMode.SPEAKER -> {
                                    val pulse = if (playbackState.isPlaying) 1.0f + sin(spinDeg * 0.25f) * 0.05f else 1.0f
                                    Box(
                                        modifier = Modifier
                                            .size((150f * pulse).dp)
                                            .clip(CircleShape)
                                            .background(Brush.radialGradient(listOf(ReChordAccent.copy(alpha = 0.35f), Color(0xFF1F1C19), Color(0xFF0A0908))))
                                            .border(4.dp, Color(0xFF3A3531), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(ReChordAccent)
                                        )
                                    }
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                playbackState.audioFidelity?.let { FidelityBadge(tier = it.tier, label = "${it.tier.badgeText} · ${it.totalScore}") }
                                IconButton(
                                    onClick = player::togglePlayPause,
                                    modifier = Modifier.size(48.dp).clip(CircleShape).background(ReChordAccent)
                                ) {
                                    Icon(if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color(0xFF1A1205))
                                }
                                IconButton(onClick = player::skipNext, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                                }
                            }
                        }
                    }
                }

                // Local Hi-Res Scanner Bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassChip(label = "All", selected = !showLocalOnly, onClick = { showLocalOnly = false })
                            GlassChip(label = "Local Hi-Res", selected = showLocalOnly, onClick = { showLocalOnly = true })
                        }
                        Button(onClick = {
                            scope.launch(Dispatchers.IO) {
                                val scanned = data.localHiResScanner.scan()
                                if (scanned.isNotEmpty()) data.libraryRepository.upsertTracks(scanned)
                            }
                        }) {
                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("Scan")
                        }
                    }
                }

                items(catalog, key = { "rc_${it.id}" }) { t ->
                    TrackRow(
                        track = t,
                        isCurrent = playbackState.currentTrack?.id == t.id,
                        isPlaying = playbackState.isPlaying,
                        onClick = { player.playTrack(t, catalog) }
                    )
                }
            }
        }
    }
}
