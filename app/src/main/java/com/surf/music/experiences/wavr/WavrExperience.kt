package com.surf.music.experiences.wavr

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.ListeningStats
import com.surf.music.core.model.PlayerExperience
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

private val WavrBg = Color(0xFF06070A)
private val WavrSilver = Color(0xFFE2E8F0)
private val WavrCyan = Color(0xFF38BDF8)

/**
 * wavr-inspired obsidian black-silver glass experience:
 * Dot Matrix progress bar, Dial rotary player control, 3-band crossover waveform
 * (<200Hz / 200-2500Hz / >2500Hz), Spotify Library Sync hub, and Replay/Wrapped launcher.
 */
object WavrExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.WAVR)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data

        val playbackState by player.playbackState.collectAsState()
        val bands by player.visualizerBands.collectAsState()
        val spotify by data.spotifySyncManager.state.collectAsState()
        val stats by data.libraryRepository.listeningStats.collectAsState(initial = ListeningStats())
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)

        var showReplay by rememberSaveable { mutableStateOf(false) }
        val catalog = allTracks.ifEmpty { data.demoTracks }
        val track = playbackState.currentTrack

        val progress = if (playbackState.durationMs > 0L) (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) else 0f

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(WavrBg)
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
                    Text("wavr", color = WavrSilver, style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold))
                    Text("Obsidian · Dial · Dot Matrix · Spotify Sync", color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = context.onOpenExperienceSettings, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = WavrSilver)
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Dial Rotary Player + Dot Matrix progress bar
                if (track != null) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(RoundedCornerShape(26.dp), strong = true)
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Rotary Dial around Artwork
                            Box(modifier = Modifier.size(188.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = 6.dp.toPx()
                                    drawArc(
                                        color = Color(0xFF1E293B),
                                        startAngle = -90f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = Stroke(stroke, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = WavrCyan,
                                        startAngle = -90f,
                                        sweepAngle = progress * 360f,
                                        useCenter = false,
                                        style = Stroke(stroke, cap = StrokeCap.Round)
                                    )
                                }
                                ArtworkCard(
                                    track = track,
                                    shape = CircleShape,
                                    showGlyph = false,
                                    modifier = Modifier
                                        .size(144.dp)
                                        .border(1.dp, WavrSilver.copy(alpha = 0.25f), CircleShape)
                                )
                            }

                            Text(track.title, color = WavrSilver, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = Color(0xFF94A3B8), style = MaterialTheme.typography.bodySmall)

                            // Dot Matrix progress bar
                            Canvas(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clickable { player.seekTo((playbackState.durationMs * 0.5f).toLong()) }
                            ) {
                                val dots = 28
                                val step = size.width / dots
                                for (i in 0 until dots) {
                                    val filled = (i.toFloat() / dots) <= progress
                                    drawCircle(
                                        color = if (filled) WavrSilver else Color(0xFF334155),
                                        radius = if (filled) 3.8f else 2.6f,
                                        center = Offset(step * i + step / 2f, size.height / 2f)
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(formatDurationMs(playbackState.positionMs), color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall.tabular())
                                Text(formatDurationMs(playbackState.durationMs), color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall.tabular())
                            }

                            // 3-Band Crossover Waveform (<200Hz / 200-2500Hz / >2500Hz)
                            val low = if (bands.isNotEmpty()) bands.take(8).average().toFloat().coerceIn(0.1f, 1f) else 0.2f
                            val mid = if (bands.size >= 20) bands.copyOfRange(8, 20).average().toFloat().coerceIn(0.1f, 1f) else 0.2f
                            val high = if (bands.size >= 32) bands.copyOfRange(20, 32).average().toFloat().coerceIn(0.1f, 1f) else 0.2f
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CrossoverBar("<200Hz", low, Color(0xFF38BDF8), Modifier.weight(1f))
                                CrossoverBar("200–2.5k", mid, Color(0xFF818CF8), Modifier.weight(1f))
                                CrossoverBar(">2.5kHz", high, Color(0xFFE2E8F0), Modifier.weight(1f))
                            }

                            // Transport
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                IconButton(onClick = player::skipPrevious, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = WavrSilver)
                                }
                                IconButton(
                                    onClick = player::togglePlayPause,
                                    modifier = Modifier.size(52.dp).clip(CircleShape).background(WavrSilver)
                                ) {
                                    Icon(if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = WavrBg)
                                }
                                IconButton(onClick = player::skipNext, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = WavrSilver)
                                }
                            }
                        }
                    }
                }

                // Spotify Library Sync Hub
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = Color(0xFF34D399))
                            Column {
                                Text("Spotify Library Sync", color = WavrSilver, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (spotify.isConnected) "${spotify.totalMatchedTracks} matched" else "CSV & snapshot cache ready",
                                    color = Color(0xFF94A3B8),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        GlassChip(label = "Replay", selected = showReplay, onClick = { showReplay = !showReplay })
                    }
                }

                if (showReplay) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF111827))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = WavrCyan)
                            Column {
                                Text("wavr Replay · ${formatDurationMs(stats.totalListeningTimeMs)}", color = WavrSilver, style = MaterialTheme.typography.titleSmall.tabular())
                                Text("${stats.totalTracksPlayed} plays · Avg Fidelity ${stats.averageFidelityScore}/100 · ${stats.hiResPercentage.toInt()}% Hi-Res", color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                items(catalog, key = { "wavr_${it.id}" }) { t ->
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

@Composable
private fun CrossoverBar(label: String, value: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Canvas(modifier = Modifier.fillMaxWidth().height(10.dp)) {
            drawRect(Color(0xFF1E293B), size = size)
            drawRect(color, topLeft = Offset.Zero, size = Size(size.width * value.coerceIn(0f, 1f), size.height))
        }
        Text(label, color = Color(0xFF94A3B8), style = MaterialTheme.typography.labelSmall.tabular())
    }
}
