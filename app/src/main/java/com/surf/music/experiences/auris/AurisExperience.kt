package com.surf.music.experiences.auris

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.player.AudioFidelityDialog
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

private val AurisBg = Color(0xFF0A0E12)
private val AurisAccent = Color(0xFF22D3EE)

/**
 * Auris-inspired experience: Honest Lossless / NerdStats telemetry dashboard,
 * 5-stage live AudioPipelineDialog, interactive Classipod (iPod Classic) Click-Wheel mode,
 * and Cover Flow horizontal artwork deck.
 */
object AurisExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.AURIS)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data

        val playbackState by player.playbackState.collectAsState()
        val dacState by player.usbDacState.collectAsState()
        val activeDevice by player.activeOutputDevice.collectAsState()
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)

        var clickWheelMode by rememberSaveable { mutableStateOf(false) }
        var showPipeline by rememberSaveable { mutableStateOf(false) }
        var selectedIdx by rememberSaveable { mutableIntStateOf(0) }

        val catalog = allTracks.ifEmpty { data.demoTracks }
        val safeIdx = if (catalog.isEmpty()) 0 else selectedIdx.coerceIn(0, catalog.lastIndex)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AurisBg)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Auris", color = AurisAccent, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold))
                    Text("Honest Lossless · Classipod · Cover Flow", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlassChip(
                        label = if (clickWheelMode) "Classic" else "Modern",
                        selected = clickWheelMode,
                        onClick = { clickWheelMode = !clickWheelMode }
                    )
                    IconButton(onClick = context.onOpenExperienceSettings, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = AurisAccent)
                    }
                }
            }

            if (clickWheelMode) {
                // Interactive Classipod (iPod Classic) Click-Wheel Mode
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Retro LCD Screen
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFFE5EAF0))
                            .border(3.dp, Color(0xFF64748B), RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("SURF · CLASSIPOD", color = Color(0xFF0F172A), style = MaterialTheme.typography.labelSmall)
                            Text(if (playbackState.isPlaying) "▶" else "⏸", color = Color(0xFF0F172A), style = MaterialTheme.typography.labelSmall)
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF94A3B8)))
                        catalog.take(6).forEachIndexed { idx, t ->
                            val highlighted = idx == safeIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (highlighted) Color(0xFF0284C7) else Color.Transparent)
                                    .clickable {
                                        selectedIdx = idx
                                        player.playTrack(t, catalog)
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${t.title} — ${t.artist}",
                                    color = if (highlighted) Color.White else Color(0xFF0F172A),
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // Physical Click-Wheel Control
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCBD5E1))
                            .border(2.dp, Color(0xFF64748B), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "MENU",
                            color = Color(0xFF1E293B),
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { clickWheelMode = false }
                                .padding(14.dp)
                        )
                        IconButton(
                            onClick = {
                                selectedIdx = if (safeIdx > 0) safeIdx - 1 else catalog.lastIndex
                                player.skipPrevious()
                            },
                            modifier = Modifier.align(Alignment.CenterStart).padding(start = 10.dp).size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color(0xFF0F172A))
                        }
                        IconButton(
                            onClick = {
                                selectedIdx = if (safeIdx < catalog.lastIndex) safeIdx + 1 else 0
                                player.skipNext()
                            },
                            modifier = Modifier.align(Alignment.CenterEnd).padding(end = 10.dp).size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color(0xFF0F172A))
                        }
                        IconButton(
                            onClick = player::togglePlayPause,
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp).size(48.dp)
                        ) {
                            Icon(if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color(0xFF0F172A))
                        }
                        // Center select button
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF94A3B8))
                                .clickable {
                                    catalog.getOrNull(safeIdx)?.let { player.playTrack(it, catalog) }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text("OK", color = Color(0xFF0F172A), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Honest Lossless / NerdStats Card
                    item {
                        val fidelity = playbackState.audioFidelity
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(RoundedCornerShape(22.dp), strong = true)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Honest Lossless Telemetry", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                if (fidelity != null) {
                                    FidelityBadge(tier = fidelity.tier, label = "${fidelity.totalScore}/100")
                                }
                            }
                            Text(
                                text = fidelity?.detailLine ?: "Select a track to inspect PCM signal path",
                                color = AurisAccent,
                                style = MaterialTheme.typography.bodySmall.tabular()
                            )
                            Text(
                                text = "Output: ${activeDevice?.name ?: "Speaker"} · DAC: ${if (dacState.bitPerfectActive) "Bit-Perfect Active" else "Shared Mixer"}",
                                color = Color(0xFF94A3B8),
                                style = MaterialTheme.typography.labelSmall
                            )
                            if (fidelity != null) {
                                Button(onClick = { showPipeline = true }) {
                                    Text("Inspect 5-Stage Pipeline")
                                }
                            }
                        }
                    }

                    // Cover Flow horizontal artwork deck
                    item {
                        Text("Cover Flow", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(catalog, key = { "cf_${it.id}" }) { t ->
                                val active = playbackState.currentTrack?.id == t.id
                                Column(
                                    modifier = Modifier
                                        .width(if (active) 168.dp else 142.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (active) Color(0xFF13222E) else Color(0xFF11161D))
                                        .border(if (active) 1.5.dp else 0.dp, if (active) AurisAccent else Color.Transparent, RoundedCornerShape(18.dp))
                                        .clickable { player.playTrack(t, catalog) }
                                        .padding(10.dp)
                                ) {
                                    ArtworkCard(track = t, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().height(126.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text(t.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(t.artist, color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                            }
                        }
                    }

                    items(catalog, key = { "auris_${it.id}" }) { t ->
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

        if (showPipeline && playbackState.audioFidelity != null) {
            AudioFidelityDialog(score = playbackState.audioFidelity!!, onDismiss = { showPipeline = false })
        }
    }
}
