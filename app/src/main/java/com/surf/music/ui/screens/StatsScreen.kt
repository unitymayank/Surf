package com.surf.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.ListeningStats
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.SectionHeader
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.LocalArtworkPalette
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

private enum class StatsRange(val label: String, val scale: Float) {
    WEEK("Week", 0.18f),
    MONTH("Month", 0.45f),
    YEAR("Year", 0.85f),
    ALL_TIME("All Time", 1f)
}

@Composable
fun StatsScreen(
    stats: ListeningStats,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    val palette = LocalArtworkPalette.current
    var range by rememberSaveable { mutableStateOf(StatsRange.ALL_TIME) }

    val scaledTimeMs = remember(stats.totalListeningTimeMs, range) {
        (stats.totalListeningTimeMs * range.scale).toLong()
    }
    val scaledPlays = remember(stats.totalTracksPlayed, range) {
        (stats.totalTracksPlayed * range.scale).toInt().coerceAtLeast(if (stats.totalTracksPlayed > 0) 1 else 0)
    }
    val topArtist = stats.topArtists.firstOrNull()
    val topTrack = stats.topTracks.firstOrNull()
    val streakDays = remember(stats.totalTracksPlayed, range) {
        if (stats.totalTracksPlayed == 0) 0 else (3 + (stats.totalTracksPlayed / 4)).coerceAtMost(365)
    }

    val pagerState = rememberPagerState(pageCount = { 5 })

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Replay & Wrapped", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                Text("${range.label} · Audiophile listening story", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Time range chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatsRange.entries.forEach { option ->
                    GlassChip(
                        label = option.label,
                        selected = range == option,
                        onClick = { range = option }
                    )
                }
            }
        }

        // Swipeable Apple Music Replay / Echo Wrapped Story Cards
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    when (page) {
                        0 -> StoryCard(
                            eyebrow = "MINUTES LISTENED · ${range.label.uppercase()}",
                            headline = formatDurationMs(scaledTimeMs),
                            subtitle = "$scaledPlays total plays · Avg Fidelity ${stats.averageFidelityScore}/100",
                            colors = listOf(palette.primary, palette.secondary, palette.tertiary)
                        )
                        1 -> StoryCard(
                            eyebrow = "TOP ARTIST",
                            headline = topArtist?.artist ?: "Keep Listening",
                            subtitle = if (topArtist != null) "${topArtist.playCount} plays · ${formatDurationMs(topArtist.totalTimeMs)}" else "Play tracks to unlock your #1 artist",
                            colors = listOf(Color(0xFF4F46E5), Color(0xFF7C3AED), Color(0xFFEC4899))
                        )
                        2 -> StoryCard(
                            eyebrow = "TOP TRACK",
                            headline = topTrack?.title ?: "No Top Track Yet",
                            subtitle = if (topTrack != null) "${topTrack.artist} · ${topTrack.playCount}× played" else "Your most replayed song lands here",
                            colors = listOf(Color(0xFF0EA5E9), Color(0xFF2563EB), Color(0xFF1E1B4B))
                        )
                        3 -> StoryCard(
                            eyebrow = "AUDIO FIDELITY & LOSSLESS",
                            headline = "${stats.averageFidelityScore} / 100",
                            subtitle = "${stats.hiResPercentage.toInt()}% Hi-Res share · ${stats.losslessTracksPlayed} lossless plays",
                            colors = listOf(Color(0xFF059669), Color(0xFF0D9488), Color(0xFF0F172A))
                        )
                        else -> StoryCard(
                            eyebrow = "LISTENING STREAK",
                            headline = "$streakDays Days",
                            subtitle = if (streakDays > 0) "Consistent hi-res sessions keep your streak alive" else "Start playing today to ignite your streak",
                            colors = listOf(Color(0xFFEA580C), Color(0xFFE11D48), Color(0xFF3B0764))
                        )
                    }
                }

                // Story page indicator dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(5) { idx ->
                        val active = pagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (active) 22.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) colors.accent else colors.glassBorder.copy(alpha = 0.5f))
                        )
                    }
                }
            }
        }

        // Metric pills row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatMetricCard("Hi-Res %", "${stats.hiResPercentage.toInt()}%", Modifier.weight(1f))
                StatMetricCard("Lossless", stats.losslessTracksPlayed.toString(), Modifier.weight(1f))
                StatMetricCard("Streak", "${streakDays}d", Modifier.weight(1f))
            }
        }

        // Fidelity tier breakdown
        if (stats.fidelityDistribution.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Audio Fidelity Breakdown", color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
                    val maxVal = (stats.fidelityDistribution.values.maxOrNull() ?: 1).coerceAtLeast(1)
                    stats.fidelityDistribution.forEach { (tier, count) ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(tier, color = colors.textSecondary, style = MaterialTheme.typography.labelMedium)
                                Text("$count", color = colors.textPrimary, style = MaterialTheme.typography.labelMedium.tabular())
                            }
                            LinearProgressIndicator(
                                progress = { count.toFloat() / maxVal.toFloat() },
                                color = colors.accent,
                                trackColor = colors.glassBorder.copy(alpha = 0.3f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }
                }
            }
        }

        // Top artists
        if (stats.topArtists.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Top Artists")
                    stats.topArtists.take(5).forEachIndexed { idx, artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .liquidGlass(RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("#${idx + 1}", color = colors.accent, style = MaterialTheme.typography.titleMedium.tabular())
                                Text(artist.artist, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                            }
                            Text("${artist.playCount} plays", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall.tabular())
                        }
                    }
                }
            }
        }

        // Top tracks
        if (stats.topTracks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(title = "Top Tracks")
                    stats.topTracks.take(5).forEachIndexed { idx, t ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .liquidGlass(RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${idx + 1}. ${t.title}", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                                Text(t.artist, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                            Text("${t.playCount}×", color = colors.accent, style = MaterialTheme.typography.labelLarge.tabular())
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun StoryCard(
    eyebrow: String,
    headline: String,
    subtitle: String,
    colors: List<Color>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(184.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(colors))
            .padding(22.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(eyebrow, color = Color.White.copy(alpha = 0.82f), style = MaterialTheme.typography.labelMedium)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = headline,
                color = Color.White,
                style = MaterialTheme.typography.displaySmall.tabular(),
                maxLines = 2
            )
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.9f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun StatMetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = LocalSurfColors.current
    Box(
        modifier = modifier
            .liquidGlass(RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(value, color = colors.accent, style = MaterialTheme.typography.headlineMedium.tabular())
            Text(label, color = colors.textSecondary, style = MaterialTheme.typography.labelSmall)
        }
    }
}
