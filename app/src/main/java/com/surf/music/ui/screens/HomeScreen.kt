package com.surf.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.HomeSection
import com.surf.music.core.model.MoodChip
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.SectionHeader
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import com.surf.music.ui.theme.tvFocusHighlight
import kotlinx.coroutines.launch
import java.util.Calendar

private val DefaultStreamingMoods = listOf(
    MoodChip("energize", "Energize"),
    MoodChip("relax", "Relax"),
    MoodChip("workout", "Workout"),
    MoodChip("focus", "Focus"),
    MoodChip("commute", "Commute"),
    MoodChip("sad", "Sad"),
    MoodChip("party", "Party"),
    MoodChip("romance", "Romance"),
    MoodChip("hires", "Hi-Res"),
    MoodChip("late_night", "Late Night")
)

private data class EditorialMixSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val c1: Color,
    val c2: Color
)

private val EditorialMixes = listOf(
    EditorialMixSpec("supermix", "My Supermix", "Endless blend tailored to your taste", Color(0xFF0EA5E9), Color(0xFF6366F1)),
    EditorialMixSpec("discover_mix", "Discover Mix", "Fresh tracks & rising artists weekly", Color(0xFFEC4899), Color(0xFFF97316)),
    EditorialMixSpec("hires_mix", "Hi-Res Replay", "Your sharpest 24-bit studio masters", Color(0xFF10B981), Color(0xFF06B6D4)),
    EditorialMixSpec("chill_mix", "Midnight Chill", "Ambient synth, jazz & late-night cuts", Color(0xFF8B5CF6), Color(0xFF3B82F6))
)

private fun greetingForHour(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good morning"
        hour < 18 -> "Good afternoon"
        else -> "Good evening"
    }
}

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
    onOpenSearch: () -> Unit = {},
    onOpenDetail: (DetailPayload) -> Unit = {},
    libraryPlaylists: List<Playlist> = emptyList(),
    onLoadLiveHome: (suspend () -> List<HomeSection>)? = null,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    val scope = rememberCoroutineScope()
    var selectedMoodId by rememberSaveable { mutableStateOf<String?>(null) }
    var liveSections by remember { mutableStateOf<List<HomeSection>>(emptyList()) }
    var isRefreshing by remember { mutableStateOf(false) }

    val refreshLive: () -> Unit = {
        if (onLoadLiveHome != null && !isRefreshing) {
            scope.launch {
                isRefreshing = true
                val fetched = runCatching { onLoadLiveHome() }.getOrDefault(emptyList())
                if (fetched.isNotEmpty()) {
                    liveSections = fetched
                }
                isRefreshing = false
            }
        }
    }

    LaunchedEffect(onLoadLiveHome) {
        if (onLoadLiveHome != null && liveSections.isEmpty()) {
            refreshLive()
        }
    }

    val effectiveSections = remember(liveSections, sections) {
        if (liveSections.isNotEmpty()) (liveSections + sections).distinctBy { it.id } else sections
    }

    val effectiveMoods = remember(moods) {
        (DefaultStreamingMoods + moods).distinctBy { it.id }
    }

    val allTracks = remember(effectiveSections, selectedMoodId) {
        val all = effectiveSections.flatMap { it.tracks }.distinctBy { it.id }
        when (selectedMoodId) {
            "hires" -> all.filter { it.source == TrackSource.LOCAL_HIRES }
            "late_night", "relax", "sad" -> all.filter {
                val g = it.genre.orEmpty()
                g.contains("Ambient", true) || g.contains("Jazz", true) || g.contains("Classical", true)
            }
            "energize", "workout", "party" -> all.filter {
                val g = it.genre.orEmpty()
                g.contains("Synth", true) || g.contains("House", true) || g.contains("Electronic", true)
            }
            else -> all
        }.ifEmpty { all }
    }

    val videoTracks = remember(allTracks) { allTracks.filter { it.hasVideo } }

    val releaseAlbums = remember(allTracks) {
        allTracks
            .groupBy { it.album ?: it.title }
            .entries
            .mapIndexed { idx, (albumTitle, tracks) ->
                val lead = tracks.first()
                Album(
                    id = lead.albumId ?: "alb_home_$idx",
                    title = albumTitle,
                    artist = lead.artist,
                    artistId = lead.artistId,
                    artworkUrl = lead.artworkUrl,
                    year = lead.year ?: 2026,
                    trackCount = tracks.size,
                    totalDurationMs = tracks.sumOf { it.durationMs },
                    tracks = tracks
                )
            }
    }

    val quickPickColumns = remember(allTracks) { allTracks.chunked(4) }
    val quickPickListState = rememberLazyListState()
    val snapFling = rememberSnapFlingBehavior(lazyListState = quickPickListState)
    val greeting = remember { greetingForHour() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Greeting Header + Quick Action Buttons
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = greeting,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (liveSections.isNotEmpty()) "Surf · Live YouTube Music & Hi-Res" else "Surf · Streaming · Liquid Glass",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(12.dp)
                                .size(18.dp),
                            color = colors.accent,
                            strokeWidth = 2.dp
                        )
                    } else if (onLoadLiveHome != null) {
                        IconButton(onClick = refreshLive, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh live feed", tint = colors.textSecondary)
                        }
                    }
                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = colors.textPrimary)
                    }
                    IconButton(onClick = onOpenDownloads, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Download, contentDescription = "Downloads", tint = colors.textPrimary)
                    }
                    IconButton(onClick = onOpenStats, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.AutoGraph, contentDescription = "Listening Stats", tint = colors.textPrimary)
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = colors.textPrimary)
                    }
                }
            }
        }

        // Mood / Activity Chips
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
                effectiveMoods.forEach { mood ->
                    GlassChip(
                        label = mood.label,
                        selected = selectedMoodId == mood.id,
                        onClick = { selectedMoodId = if (selectedMoodId == mood.id) null else mood.id }
                    )
                }
            }
        }

        // 1. Listen Again Horizontal Artwork Carousel
        if (allTracks.isNotEmpty()) {
            item {
                SectionHeader(title = "Listen Again", subtitle = "Your recent rotation & favorites")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(allTracks, key = { "listen_again_${it.id}" }) { track ->
                        val isCurrent = playbackState.currentTrack?.id == track.id
                        val fidelity = remember(track.id, track.codec, track.bitrateKbps, track.sampleRateHz, track.bitDepth) {
                            AudioFidelityEngine.score(track)
                        }
                        Column(
                            modifier = Modifier
                                .width(148.dp)
                                .liquidGlass(RoundedCornerShape(18.dp))
                                .tvFocusHighlight(RoundedCornerShape(18.dp))
                                .clickable { onPlayTrack(track, allTracks) }
                                .padding(10.dp)
                        ) {
                            Box(modifier = Modifier.size(128.dp)) {
                                ArtworkCard(track = track, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxSize())
                                if (isCurrent) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.42f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (playbackState.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                                            contentDescription = "Current track",
                                            tint = colors.accent,
                                            modifier = Modifier.size(28.dp)
                                        )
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
                            Text(
                                text = track.title,
                                color = if (isCurrent) colors.accent else colors.textPrimary,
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

        // 2. Quick Picks — 4-row horizontal snap grid (YTM style)
        if (quickPickColumns.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Quick Picks",
                    subtitle = "Tap any track to start endless radio",
                    actionLabel = "Play All",
                    onAction = { allTracks.firstOrNull()?.let { onPlayTrack(it, allTracks) } }
                )
                Spacer(Modifier.height(6.dp))
                LazyRow(
                    state = quickPickListState,
                    flingBehavior = snapFling,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(quickPickColumns.size, key = { "qp_col_$it" }) { colIndex ->
                        val columnTracks = quickPickColumns[colIndex]
                        Column(
                            modifier = Modifier
                                .width(310.dp)
                                .liquidGlass(RoundedCornerShape(20.dp))
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            columnTracks.forEach { track ->
                                TrackRow(
                                    track = track,
                                    isCurrent = playbackState.currentTrack?.id == track.id,
                                    isPlaying = playbackState.isPlaying,
                                    onClick = { onPlayTrack(track, allTracks) },
                                    onToggleLike = { onToggleLike(track) },
                                    artworkSize = 46.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Mixed For You / Made For You Editorial Cards
        item {
            SectionHeader(title = "Mixed For You", subtitle = "Curated daily blends & playlists")
            Spacer(Modifier.height(8.dp))
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(EditorialMixes, key = { it.id }) { mix ->
                    val mixTracks = remember(mix.id, allTracks) {
                        when (mix.id) {
                            "hires_mix" -> allTracks.filter { it.source == TrackSource.LOCAL_HIRES }.ifEmpty { allTracks }
                            "chill_mix" -> allTracks.reversed()
                            "discover_mix" -> allTracks.shuffled()
                            else -> allTracks
                        }
                    }
                    val shape = RoundedCornerShape(22.dp)
                    Box(
                        modifier = Modifier
                            .width(220.dp)
                            .height(142.dp)
                            .clip(shape)
                            .tvFocusHighlight(shape)
                            .background(Brush.linearGradient(listOf(mix.c1, mix.c2)))
                            .clickable {
                                onOpenDetail(
                                    DetailPayload.PlaylistDetail(
                                        Playlist(
                                            id = mix.id,
                                            title = mix.title,
                                            description = mix.subtitle,
                                            author = "Surf Radio",
                                            trackCount = mixTracks.size,
                                            isEditable = false,
                                            tracks = mixTracks
                                        )
                                    )
                                )
                            }
                            .padding(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.24f))
                                .align(Alignment.TopEnd),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Open mix", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                            Text(
                                text = mix.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = mix.subtitle,
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 4. New Releases Carousel (opens Album DetailScreen)
        if (releaseAlbums.isNotEmpty()) {
            item {
                SectionHeader(title = "New Releases", subtitle = "Albums & singles worth exploring")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(releaseAlbums, key = { "rel_${it.id}" }) { album ->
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
                            Text(
                                text = album.title,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${album.artist} · ${album.year ?: 2026}",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 5. Trending Music Videos (16:9 wide cards)
        if (videoTracks.isNotEmpty()) {
            item {
                SectionHeader(title = "Trending Music Videos", subtitle = "Switch seamlessly to 4K Video Mode")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(videoTracks, key = { "vid_${it.id}" }) { track ->
                        Column(
                            modifier = Modifier
                                .width(248.dp)
                                .liquidGlass(RoundedCornerShape(18.dp))
                                .tvFocusHighlight(RoundedCornerShape(18.dp))
                                .clickable { onPlayTrack(track, videoTracks) }
                                .padding(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(128.dp)
                            ) {
                                ArtworkCard(
                                    track = track,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.6f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                        Text("VIDEO", color = Color.White, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(8.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = formatDurationMs(track.durationMs),
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall.tabular()
                                    )
                                }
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

        // 6. From Your Library (Playlists + Liked)
        if (libraryPlaylists.isNotEmpty()) {
            item {
                SectionHeader(title = "From Your Library", subtitle = "Jump into your saved playlists")
                Spacer(Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(libraryPlaylists, key = { "lib_pl_${it.id}" }) { playlist ->
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .liquidGlass(RoundedCornerShape(18.dp))
                                .tvFocusHighlight(RoundedCornerShape(18.dp))
                                .clickable { onOpenDetail(DetailPayload.PlaylistDetail(playlist)) }
                                .padding(10.dp)
                        ) {
                            ArtworkCard(
                                track = playlist.tracks.firstOrNull(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(136.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = playlist.title,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${playlist.trackCount.takeIf { it > 0 } ?: playlist.tracks.size} songs · ${playlist.author}",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall.tabular(),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
