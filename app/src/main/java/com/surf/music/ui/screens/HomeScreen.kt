package com.surf.music.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.HomeSection
import com.surf.music.core.model.MoodChip
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.SectionHeader
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tvFocusHighlight

@Composable
fun HomeScreen(
    sections: List<HomeSection>,
    moods: List<MoodChip>,
    playbackState: PlaybackState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    var selectedMoodId by rememberSaveable { mutableStateOf<String?>(null) }

    val quickTracks = remember(sections, selectedMoodId) {
        val all = sections.flatMap { it.tracks }.distinctBy { it.id }
        when (selectedMoodId) {
            "hires" -> all.filter { it.source == TrackSource.LOCAL_HIRES }
            "late_night" -> all.filter { it.genre?.contains("Ambient", true) == true || it.genre?.contains("Jazz", true) == true || it.genre?.contains("Synth", true) == true }
            else -> all
        }.ifEmpty { all }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(18.dp)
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
                    Text("Surf", color = colors.accent, style = MaterialTheme.typography.displaySmall)
                    Text("Hi-Res · Liquid Glass · Ad-Free", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Row {
                    IconButton(onClick = onOpenDownloads) {
                        Icon(Icons.Rounded.Download, contentDescription = "Downloads", tint = colors.textPrimary)
                    }
                    IconButton(onClick = onOpenStats) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = "Listening Stats", tint = colors.textPrimary)
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = colors.textPrimary)
                    }
                }
            }
        }

        // Mood chips row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlassChip(
                    label = "All",
                    selected = selectedMoodId == null,
                    onClick = { selectedMoodId = null }
                )
                moods.forEach { mood ->
                    GlassChip(
                        label = mood.label,
                        selected = selectedMoodId == mood.id,
                        onClick = { selectedMoodId = if (selectedMoodId == mood.id) null else mood.id }
                    )
                }
            }
        }

        // Featured Horizontal Cards
        if (quickTracks.isNotEmpty()) {
            item {
                SectionHeader(title = "Recently Played", subtitle = "Jump back into your Hi-Res rotation")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(quickTracks, key = { "recent_${it.id}" }) { track ->
                        val fidelity = remember(track.id, track.codec, track.bitrateKbps, track.sampleRateHz, track.bitDepth) {
                            AudioFidelityEngine.score(track)
                        }
                        Column(
                            modifier = Modifier
                                .width(148.dp)
                                .liquidGlass(RoundedCornerShape(18.dp))
                                .tvFocusHighlight(RoundedCornerShape(18.dp))
                                .clickable { onPlayTrack(track, quickTracks) }
                                .padding(10.dp)
                        ) {
                            Box(modifier = Modifier.size(128.dp)) {
                                ArtworkCard(track = track, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxSize())
                                FidelityBadge(
                                    tier = fidelity.tier,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = track.title,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Dynamic sections
        sections.forEach { section ->
            item(key = "section_${section.id}") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionHeader(title = section.title, subtitle = section.subtitle)
                    section.tracks.forEach { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            onClick = { onPlayTrack(track, section.tracks) },
                            onToggleLike = { onToggleLike(track) },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
