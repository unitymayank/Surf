package com.surf.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.ListeningStats
import com.surf.music.ui.components.SectionHeader
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.LocalArtworkPalette
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

@Composable
fun StatsScreen(
    stats: ListeningStats,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    val palette = LocalArtworkPalette.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Stats & Wrapped", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                Text("${stats.periodLabel} · Audiophile breakdown", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Wrapped hero card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(palette.primary, palette.secondary, palette.tertiary)))
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("SURF WRAPPED", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
                Text(
                    text = formatDurationMs(stats.totalListeningTimeMs),
                    color = Color.White,
                    style = MaterialTheme.typography.displayMedium.tabular()
                )
                Text(
                    text = "${stats.totalTracksPlayed} plays · Avg Fidelity ${stats.averageFidelityScore}/100",
                    color = Color.White.copy(alpha = 0.92f),
                    style = MaterialTheme.typography.titleMedium.tabular()
                )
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
                StatMetricCard("Hi-Res Share", "${stats.hiResPercentage.toInt()}%", Modifier.weight(1f))
                StatMetricCard("Lossless Plays", stats.losslessTracksPlayed.toString(), Modifier.weight(1f))
                StatMetricCard("Avg Score", "${stats.averageFidelityScore}", Modifier.weight(1f))
            }
        }

        // Fidelity distribution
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
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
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
