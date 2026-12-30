package com.surf.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.Album
import com.surf.music.core.model.Artist
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.SectionHeader
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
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

private val ChartTabs = listOf("Songs", "Videos", "Artists")

private data class RadioShowSpec(val id: String, val title: String, val host: String, val tag: String)

private val TrendingShows = listOf(
    RadioShowSpec("pod_1", "Signal & Sound", "Weekly Hi-Res Audio Lab", "AUDIO"),
    RadioShowSpec("pod_2", "Late Frequency", "Ambient & Synth Sessions", "LIVE"),
    RadioShowSpec("pod_3", "Behind the Master", "Producers break down stems", "PODCAST")
)

@Composable
fun ExploreScreen(
    tracks: List<Track>,
    playbackState: PlaybackState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onOpenDetail: (DetailPayload) -> Unit = {},
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    var selectedChartTab by rememberSaveable { mutableIntStateOf(0) }

    val albums = remember(tracks) {
        tracks
            .groupBy { it.album ?: it.title }
            .entries
            .mapIndexed { idx, (albumTitle, items) ->
                val lead = items.first()
                Album(
                    id = lead.albumId ?: "exp_alb_$idx",
                    title = albumTitle,
                    artist = lead.artist,
                    artistId = lead.artistId,
                    artworkUrl = lead.artworkUrl,
                    year = lead.year ?: 2026,
                    trackCount = items.size,
                    totalDurationMs = items.sumOf { it.durationMs },
                    tracks = items
                )
            }
    }

    val artists = remember(tracks) {
        tracks
            .groupBy { it.artist }
            .entries
            .mapIndexed { idx, (artistName, items) ->
                val lead = items.first()
                Artist(
                    id = lead.artistId ?: "exp_art_$idx",
                    name = artistName,
                    imageUrl = lead.artworkUrl,
                    monthlyListeners = "${(items.sumOf { it.playCount } + 12) * 14}K monthly listeners",
                    topTracks = items.sortedByDescending { it.playCount },
                    albums = albums.filter { it.artist == artistName }
                )
            }
            .sortedByDescending { artist -> artist.topTracks.sumOf { it.playCount } }
    }

    val rankedSongs = remember(tracks) { tracks.sortedByDescending { it.playCount } }
    val rankedVideos = remember(tracks) { tracks.filter { it.hasVideo }.sortedByDescending { it.playCount }.ifEmpty { rankedSongs } }
    val hiResPicks = remember(tracks) {
        tracks.filter {
            val score = AudioFidelityEngine.score(it)
            score.tier == AudioQualityTier.HI_RES || score.tier == AudioQualityTier.LOSSLESS || it.source == TrackSource.LOCAL_HIRES
        }.ifEmpty { tracks.take(4) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Explore", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                Text("New releases, charts, moods & lossless picks", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // 1. New Releases Carousel
        if (albums.isNotEmpty()) {
            item {
                SectionHeader(title = "New Releases", subtitle = "Fresh albums & singles")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(albums, key = { "exp_rel_${it.id}" }) { album ->
                        Column(
                            modifier = Modifier
                                .width(152.dp)
                                .liquidGlass(RoundedCornerShape(18.dp))
                                .tvFocusHighlight(RoundedCornerShape(18.dp))
                                .clickable { onOpenDetail(DetailPayload.AlbumDetail(album)) }
                                .padding(10.dp)
                        ) {
                            ArtworkCard(
                                track = album.tracks.firstOrNull(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(132.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(album.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${album.artist} · ${album.year ?: 2026}", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall.tabular(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // 2. Top Charts (Songs / Videos / Artists with Rank Badges)
        item {
            SectionHeader(title = "Top Charts", subtitle = "Most played across Surf this week")
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChartTabs.forEachIndexed { index, label ->
                    GlassChip(
                        label = label,
                        selected = selectedChartTab == index,
                        onClick = { selectedChartTab = index }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp))
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                when (selectedChartTab) {
                    0 -> rankedSongs.take(6).forEachIndexed { idx, track ->
                        RankedChartTrackRow(
                            rank = idx + 1,
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            showVideoBadge = false,
                            onClick = { onPlayTrack(track, rankedSongs) }
                        )
                    }
                    1 -> rankedVideos.take(6).forEachIndexed { idx, track ->
                        RankedChartTrackRow(
                            rank = idx + 1,
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            showVideoBadge = true,
                            onClick = { onPlayTrack(track, rankedVideos) }
                        )
                    }
                    else -> artists.take(6).forEachIndexed { idx, artist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .tvFocusHighlight(RoundedCornerShape(14.dp))
                                .clickable { onOpenDetail(DetailPayload.ArtistDetail(artist)) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RankBadge(rank = idx + 1)
                            Spacer(Modifier.width(10.dp))
                            ArtworkCard(
                                track = artist.topTracks.firstOrNull(),
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artist.name, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(artist.monthlyListeners ?: "Trending artist", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 3. Moods & Genres vibrant color grid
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
                                    .height(88.dp)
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
                                    Text(spec.title, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                    Text(spec.subtitle, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Trending Podcasts & Radio
        item {
            SectionHeader(title = "Trending Podcasts & Radio", subtitle = "Live stations & audiophile shows")
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(RoundedCornerShape(20.dp), strong = true)
                    .tvFocusHighlight(RoundedCornerShape(20.dp))
                    .clickable { tracks.firstOrNull()?.let { onPlayTrack(it, tracks.shuffled()) } }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(Icons.Rounded.Radio, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Surf Endless Radio", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text("Auto-curated Hi-Res & acoustic blend", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Text("PLAY", color = colors.accent, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.height(10.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(TrendingShows, key = { it.id }) { show ->
                    Row(
                        modifier = Modifier
                            .width(236.dp)
                            .liquidGlass(RoundedCornerShape(18.dp))
                            .clickable { tracks.firstOrNull()?.let { onPlayTrack(it, tracks.shuffled()) } }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Podcasts, contentDescription = null, tint = colors.accent)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(show.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(show.host, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(show.tag, color = colors.accent, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // 5. Lossless / Hi-Res Picks
        if (hiResPicks.isNotEmpty()) {
            item {
                SectionHeader(title = "Lossless & Hi-Res Picks", subtitle = "Studio-grade 24-bit masters")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(hiResPicks, key = { "hires_pick_${it.id}" }) { track ->
                        val fidelity = remember(track.id, track.codec, track.bitrateKbps, track.sampleRateHz, track.bitDepth) {
                            AudioFidelityEngine.score(track)
                        }
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .liquidGlass(RoundedCornerShape(18.dp))
                                .tvFocusHighlight(RoundedCornerShape(18.dp))
                                .clickable { onPlayTrack(track, hiResPicks) }
                                .padding(10.dp)
                        ) {
                            Box(modifier = Modifier.size(136.dp)) {
                                ArtworkCard(track = track, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxSize())
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.62f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                                        Text("${fidelity.totalScore}", color = Color.White, style = MaterialTheme.typography.labelSmall.tabular())
                                    }
                                }
                                FidelityBadge(
                                    tier = fidelity.tier,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(6.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(track.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${track.codec} · ${track.sampleRateHz / 1000}kHz", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall.tabular(), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RankBadge(rank: Int) {
    val colors = LocalSurfColors.current
    val badgeColor = when (rank) {
        1 -> Color(0xFFF59E0B)
        2 -> Color(0xFF94A3B8)
        3 -> Color(0xFFB45309)
        else -> colors.textTertiary
    }
    Box(
        modifier = Modifier.width(26.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "#$rank",
            color = badgeColor,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold).tabular()
        )
    }
}

@Composable
private fun RankedChartTrackRow(
    rank: Int,
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    showVideoBadge: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalSurfColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .tvFocusHighlight(RoundedCornerShape(14.dp))
            .background(if (isCurrent) colors.accentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RankBadge(rank = rank)
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.size(46.dp)) {
            ArtworkCard(track = track, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxSize())
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = if (isCurrent) colors.accent else colors.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (showVideoBadge) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "Video", tint = colors.accent, modifier = Modifier.size(13.dp))
                }
                Text(
                    text = "${track.artist} · ${formatDurationMs(track.durationMs)}",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
