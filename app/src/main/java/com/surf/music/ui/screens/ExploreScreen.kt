package com.surf.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Track
import com.surf.music.ui.components.SectionHeader
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tvFocusHighlight

private data class GenreCardSpec(val title: String, val subtitle: String, val c1: Color, val c2: Color)

private val ExploreGenres = listOf(
    GenreCardSpec("Hi-Res Masters", "24-bit / 96kHz+", Color(0xFF06B6D4), Color(0xFF3B82F6)),
    GenreCardSpec("Synthwave", "Neon night drives", Color(0xFFA855F7), Color(0xFFEC4899)),
    GenreCardSpec("Lo-Fi Jazz", "Warm vinyl textures", Color(0xFFF59E0B), Color(0xFFEA580C)),
    GenreCardSpec("Ambient", "Spatial focus sound", Color(0xFF10B981), Color(0xFF06B6D4)),
    GenreCardSpec("Neo-Classical", "Acoustic precision", Color(0xFF6366F1), Color(0xFF8B5CF6)),
    GenreCardSpec("Deep House", "Sub-bass club mixes", Color(0xFFE11D48), Color(0xFF7C3AED))
)

@Composable
fun ExploreScreen(
    tracks: List<Track>,
    playbackState: PlaybackState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Explore", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                Text("Charts, genres, new releases & live radio", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Genre grid (2-column pairs)
        item {
            SectionHeader(title = "Moods & Genres")
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExploreGenres.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { spec ->
                            val shape = RoundedCornerShape(18.dp)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(86.dp)
                                    .clip(shape)
                                    .tvFocusHighlight(shape)
                                    .background(Brush.linearGradient(listOf(spec.c1, spec.c2)))
                                    .clickable {
                                        val match = tracks.firstOrNull {
                                            it.genre?.contains(spec.title.split(" ").first(), true) == true
                                        } ?: tracks.firstOrNull()
                                        if (match != null) onPlayTrack(match, tracks)
                                    }
                                    .padding(14.dp)
                            ) {
                                Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                    Text(spec.title, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                    Text(spec.subtitle, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Live Radio Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp), strong = true)
                    .clickable { tracks.firstOrNull()?.let { onPlayTrack(it, tracks.shuffled()) } }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Rounded.Radio, contentDescription = null, tint = colors.accent)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Surf Endless Radio", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("Auto-curated Hi-Res & acoustic blend", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Text("PLAY", color = colors.accent, style = MaterialTheme.typography.labelLarge)
            }
        }

        // Charts / Trending
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionHeader(title = "Top Charts", subtitle = "Most played across Surf this week")
                tracks.sortedByDescending { it.playCount }.forEach { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying,
                        onClick = { onPlayTrack(track, tracks) },
                        onToggleLike = { onToggleLike(track) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }
}
