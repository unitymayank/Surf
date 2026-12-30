package com.surf.music.experiences.simpmusic

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.Track
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.core.rust.LyricsEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.WavySeekBar
import com.surf.music.ui.components.formatCompactCount
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.lyrics.SyncedLyricsPanel
import com.surf.music.ui.theme.tabular

/** Matches SimpMusic's real LiquidGlassAppBottomNavigationBar destinations. */
private enum class SimpTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    SEARCH("Search", Icons.Rounded.Search),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    ANALYTICS("Analytics", Icons.Rounded.Insights)
}

/** Real SimpMusic Theme.kt / Color.kt palette (MaterialKolor TonalSpot from seed #8ECAE6). */
private val SimpSeed = Color(0xFF8ECAE6)
private val SimpSeedContainer = Color(0xFF1F4252)
private val SimpOnSeed = Color(0xFF062533)
private val SimpBg = Color(0xFF0C1215)
private val SimpSurface = Color(0xFF141C20)
private val SimpSurfaceHigh = Color(0xFF1C262B)
private val SimpGlass = Color(0xCC161F24)
private val SimpGlassBorder = Color(0x338ECAE6)
private val SimpTextPrimary = Color(0xFFE7EFF3)
private val SimpTextMuted = Color(0xFF9FB2BC)
private val SimpArtworkShape = RoundedCornerShape(4.dp)

private val SimpMoodChips = listOf("All", "Energize", "Relax", "Workout", "Focus", "Feel good")

/**
 * SimpMusic visual-parity experience inspired by maxrave-dev/SimpMusic:
 * - Authentic #8ECAE6 Sky Cyan Material 3 Expressive dark palette
 * - 4dp rounded artwork sleeves (`ArtworkShape`)
 * - Floating Liquid Glass capsule bottom bar (`Home / Search / Library / Analytics`)
 * - Docked floating mini-player with live WavySeekBar hairline
 * - Quick Picks, Mix for You, Moods, SponsorBlock/RYD badges, Lyrics sheet & EQ presets
 */
object SimpMusicExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.SIMPMUSIC)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings
        val scope = rememberCoroutineScope()

        val playbackState by player.playbackState.collectAsState()
        val lyrics by player.lyrics.collectAsState()
        val sponsorSegments by player.sponsorSegments.collectAsState()
        val voteInfo by player.voteInfo.collectAsState()
        val visualizerBands by player.visualizerBands.collectAsState()
        val eqState by player.equalizerState.collectAsState()
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)
        val likedTracks by data.libraryRepository.likedTracks.collectAsState(initial = emptyList())

        var tab by rememberSaveable { mutableStateOf(SimpTab.HOME) }
        var selectedMood by rememberSaveable { mutableStateOf("All") }
        var searchQuery by rememberSaveable { mutableStateOf("") }
        var showLyricsSheet by rememberSaveable { mutableStateOf(false) }

        BackHandler(enabled = showLyricsSheet) { showLyricsSheet = false }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF102029), SimpBg, Color(0xFF070A0C))
                    )
                )
        ) {
            if (showLyricsSheet) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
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
                            Text(
                                text = "Lyrics",
                                color = SimpSeed,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = playbackState.currentTrack?.title ?: "SimpMusic",
                                color = SimpTextMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { showLyricsSheet = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close lyrics", tint = SimpTextPrimary)
                        }
                    }
                    SyncedLyricsPanel(
                        lyrics = lyrics,
                        track = playbackState.currentTrack,
                        positionMs = playbackState.positionMs,
                        style = settings.lyricsStyle,
                        showTranslation = settings.showTranslations,
                        showRomanization = settings.showRomanization,
                        onSelectStyle = { st -> context.onUpdateSettings { it.copy(lyricsStyle = st) } },
                        onToggleTranslation = { context.onUpdateSettings { it.copy(showTranslations = !it.showTranslations) } },
                        onSeekTo = player::seekTo,
                        onRefresh = { player.refreshLyrics(true) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // Authentic SimpMusic top bar (Greeting + Notifications + Experience Switcher)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SimpSeedContainer)
                                    .border(1.dp, SimpSeed.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = SimpSeed, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(
                                    text = "SimpMusic",
                                    color = SimpTextPrimary,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                                )
                                Text(
                                    text = "M3 Expressive · Sky Cyan",
                                    color = SimpSeed.copy(alpha = 0.85f),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { tab = SimpTab.ANALYTICS }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Notifications, contentDescription = "Insights", tint = SimpTextMuted)
                            }
                            IconButton(onClick = context.onOpenExperienceSettings, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = SimpSeed)
                            }
                        }
                    }

                    // Active tab content
                    Box(modifier = Modifier.weight(1f)) {
                        when (tab) {
                            SimpTab.HOME -> {
                                val activeTrack = playbackState.currentTrack
                                val activeLine = remember(lyrics, playbackState.positionMs) {
                                    val idx = LyricsEngine.findActiveLineIndex(lyrics, playbackState.positionMs)
                                    lyrics.lines.getOrNull(idx)?.text
                                }
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 168.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Mood filter chips (SimpMusic Home top strip)
                                    item {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            SimpMoodChips.forEach { mood ->
                                                GlassChip(
                                                    label = mood,
                                                    selected = selectedMood == mood,
                                                    onClick = { selectedMood = mood }
                                                )
                                            }
                                        }
                                    }

                                    // M3 Expressive Hero Player Card (WavySeekBar + SoundCloud waveform + SponsorBlock/RYD)
                                    if (activeTrack != null) {
                                        item {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(24.dp))
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(SimpSeedContainer.copy(alpha = 0.72f), SimpSurface)
                                                        )
                                                    )
                                                    .border(1.dp, SimpGlassBorder, RoundedCornerShape(24.dp))
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    ArtworkCard(track = activeTrack, shape = SimpArtworkShape, modifier = Modifier.size(56.dp))
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            activeTrack.title,
                                                            color = SimpTextPrimary,
                                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            activeTrack.artist,
                                                            color = SimpTextMuted,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            maxLines = 1
                                                        )
                                                        playbackState.audioFidelity?.let {
                                                            Spacer(Modifier.height(4.dp))
                                                            FidelityBadge(tier = it.tier, label = "${it.tier.badgeText} · ${it.totalScore}")
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = player::togglePlayPause,
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(CircleShape)
                                                            .background(SimpSeed)
                                                    ) {
                                                        Icon(
                                                            if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                            contentDescription = "Play or pause",
                                                            tint = SimpOnSeed
                                                        )
                                                    }
                                                }

                                                // SoundCloud-style amplitude bar preview
                                                Canvas(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(30.dp)
                                                ) {
                                                    val n = visualizerBands.size.coerceAtLeast(1)
                                                    val gap = 3.dp.toPx()
                                                    val bw = ((size.width - gap * (n - 1)) / n).coerceAtLeast(2f)
                                                    val prog = if (playbackState.durationMs > 0L) {
                                                        (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
                                                    } else 0f
                                                    for (i in 0 until n) {
                                                        val h = (visualizerBands[i].coerceIn(0.08f, 1f) * size.height)
                                                        val x = i * (bw + gap)
                                                        val played = i.toFloat() / n <= prog
                                                        drawRoundRect(
                                                            color = if (played) SimpSeed else SimpSeed.copy(alpha = 0.24f),
                                                            topLeft = Offset(x, (size.height - h) / 2f),
                                                            size = Size(bw, h),
                                                            cornerRadius = CornerRadius(3f, 3f)
                                                        )
                                                    }
                                                }

                                                // Authentic M3 Expressive WavySeekBar
                                                val progress = if (playbackState.durationMs > 0L) {
                                                    (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
                                                } else 0f
                                                val buffered = if (playbackState.durationMs > 0L) {
                                                    (playbackState.bufferedPositionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
                                                } else 0f
                                                WavySeekBar(
                                                    progress = progress,
                                                    bufferedProgress = buffered,
                                                    isPlaying = playbackState.isPlaying,
                                                    durationMs = playbackState.durationMs,
                                                    sponsorSegments = sponsorSegments,
                                                    activeColor = SimpSeed,
                                                    inactiveColor = Color.White.copy(alpha = 0.16f),
                                                    bufferedColor = SimpSeed.copy(alpha = 0.35f),
                                                    sponsorColor = Color(0xFFFFB703),
                                                    onSeekToFraction = { p -> player.seekTo((p * playbackState.durationMs).toLong()) }
                                                )
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(formatDurationMs(playbackState.positionMs), color = SimpTextMuted, style = MaterialTheme.typography.labelSmall.tabular())
                                                    Text(formatDurationMs(playbackState.durationMs), color = SimpTextMuted, style = MaterialTheme.typography.labelSmall.tabular())
                                                }

                                                // SponsorBlock + ReturnYouTubeDislike badges
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(8.dp))
                                                            .background(SimpSeed.copy(alpha = 0.14f))
                                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    ) {
                                                        Text(
                                                            text = "SponsorBlock: ${sponsorSegments.size} skips",
                                                            color = SimpSeed,
                                                            style = MaterialTheme.typography.labelSmall.tabular()
                                                        )
                                                    }
                                                    voteInfo?.let { votes ->
                                                        Row(
                                                            modifier = Modifier
                                                                .clip(RoundedCornerShape(8.dp))
                                                                .background(Color.White.copy(alpha = 0.08f))
                                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(Icons.Rounded.ThumbUp, contentDescription = null, tint = SimpSeed, modifier = Modifier.size(12.dp))
                                                            Text(formatCompactCount(votes.likes), color = SimpTextPrimary, style = MaterialTheme.typography.labelSmall.tabular())
                                                            Spacer(Modifier.width(4.dp))
                                                            Icon(Icons.Rounded.ThumbDown, contentDescription = null, tint = SimpTextMuted, modifier = Modifier.size(12.dp))
                                                            Text(formatCompactCount(votes.dislikes), color = SimpTextMuted, style = MaterialTheme.typography.labelSmall.tabular())
                                                        }
                                                    }
                                                }

                                                // Quick synced lyric line bar
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(Color.Black.copy(alpha = 0.25f))
                                                        .clickable { showLyricsSheet = true }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = SimpSeed, modifier = Modifier.size(18.dp))
                                                    Text(
                                                        text = activeLine ?: "Tap to open synced lyrics & romanization",
                                                        color = SimpTextPrimary,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Horizontal Mix For You / Replay Mix shelf (SimpMusic signature)
                                    item {
                                        Text(
                                            text = "Mix for you",
                                            color = SimpTextPrimary,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    item {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            items(allTracks.take(6), key = { "mix_${it.id}" }) { track ->
                                                SimpSquareCard(
                                                    track = track,
                                                    onClick = { player.playTrack(track, allTracks) }
                                                )
                                            }
                                        }
                                    }

                                    // Quick Picks section
                                    item {
                                        Text(
                                            text = "Quick picks",
                                            color = SimpTextPrimary,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    items(allTracks.take(10), key = { "qp_${it.id}" }) { track ->
                                        TrackRow(
                                            track = track,
                                            isCurrent = playbackState.currentTrack?.id == track.id,
                                            isPlaying = playbackState.isPlaying,
                                            onClick = { player.playTrack(track, allTracks) },
                                            onToggleLike = { scope.launch { data.libraryRepository.toggleLike(track) } },
                                            onMoreClick = { player.playNextInQueue(track) }
                                        )
                                    }
                                }
                            }

                            SimpTab.SEARCH -> {
                                val results = remember(searchQuery, allTracks) {
                                    if (searchQuery.isBlank()) allTracks
                                    else FuzzySearchEngine.rankTracks(searchQuery, allTracks)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .imePadding()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Search songs, artists, lyrics…", color = SimpTextMuted) },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SimpSeed) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(28.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = SimpSeed,
                                            unfocusedBorderColor = SimpGlassBorder,
                                            focusedTextColor = SimpTextPrimary,
                                            unfocusedTextColor = SimpTextPrimary,
                                            focusedContainerColor = SimpSurface,
                                            unfocusedContainerColor = SimpSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    LazyColumn(
                                        contentPadding = PaddingValues(bottom = 168.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        items(results, key = { "s_${it.id}" }) { track ->
                                            TrackRow(
                                                track = track,
                                                isCurrent = playbackState.currentTrack?.id == track.id,
                                                isPlaying = playbackState.isPlaying,
                                                onClick = { player.playTrack(track, results) },
                                                onToggleLike = { scope.launch { data.libraryRepository.toggleLike(track) } },
                                                onMoreClick = { player.playNextInQueue(track) }
                                            )
                                        }
                                    }
                                }
                            }

                            SimpTab.LIBRARY -> {
                                val libList = likedTracks.ifEmpty { allTracks }
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 168.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    item {
                                        Text(
                                            text = if (likedTracks.isEmpty()) "Your Library" else "Liked Songs (${likedTracks.size})",
                                            color = SimpTextPrimary,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    items(libList, key = { "l_${it.id}" }) { track ->
                                        TrackRow(
                                            track = track,
                                            isCurrent = playbackState.currentTrack?.id == track.id,
                                            isPlaying = playbackState.isPlaying,
                                            onClick = { player.playTrack(track, libList) },
                                            onToggleLike = { scope.launch { data.libraryRepository.toggleLike(track) } },
                                            onMoreClick = { player.playNextInQueue(track) }
                                        )
                                    }
                                }
                            }

                            SimpTab.ANALYTICS -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 168.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // On-device Listening Analytics summary (SimpMusic AnalyticsDestination)
                                    item {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(SimpSurface)
                                                .border(1.dp, SimpGlassBorder, RoundedCornerShape(22.dp))
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = SimpSeed, modifier = Modifier.size(20.dp))
                                                Text("Listening Analytics", color = SimpTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            }
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                SimpStatTile("Tracks", allTracks.size.toString(), Modifier.weight(1f))
                                                SimpStatTile("Liked", likedTracks.size.toString(), Modifier.weight(1f))
                                                SimpStatTile("Skips", sponsorSegments.size.toString(), Modifier.weight(1f))
                                            }
                                        }
                                    }

                                    // 10-band EQ Preset Switcher (SimpMusic EqualizerSection)
                                    item {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(SimpSurface)
                                                .border(1.dp, SimpGlassBorder, RoundedCornerShape(22.dp))
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text("10-Band Equalizer", color = SimpTextPrimary, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                EqPreset.entries.forEach { preset ->
                                                    GlassChip(
                                                        label = preset.label,
                                                        selected = eqState.preset == preset,
                                                        onClick = { player.selectEqPreset(preset) }
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                eqState.bands.forEach { band ->
                                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                        Text("${band.gainDb.toInt()}dB", color = SimpSeed, style = MaterialTheme.typography.labelSmall.tabular())
                                                        Spacer(Modifier.height(4.dp))
                                                        Box(
                                                            modifier = Modifier
                                                                .width(6.dp)
                                                                .height(46.dp)
                                                                .clip(CircleShape)
                                                                .background(SimpSurfaceHigh)
                                                        ) {
                                                            val norm = ((band.gainDb + 12f) / 24f).coerceIn(0.08f, 1f)
                                                            Box(
                                                                modifier = Modifier
                                                                    .align(Alignment.BottomCenter)
                                                                    .fillMaxWidth()
                                                                    .height((46 * norm).dp)
                                                                    .clip(CircleShape)
                                                                    .background(SimpSeed)
                                                            )
                                                        }
                                                        Spacer(Modifier.height(4.dp))
                                                        Text(band.label, color = SimpTextMuted, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom docked Floating Mini-Player + Liquid Glass Capsule Bottom Navigation Bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    playbackState.currentTrack?.let { current ->
                        SimpFloatingMiniPlayer(
                            track = current,
                            isPlaying = playbackState.isPlaying,
                            progress = if (playbackState.durationMs > 0L) {
                                (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
                            } else 0f,
                            onClick = { showLyricsSheet = true },
                            onTogglePlay = player::togglePlayPause,
                            onNext = player::skipNext
                        )
                    }

                    // Authentic SimpMusic LiquidGlassAppBottomNavigationBar capsule
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(30.dp))
                            .background(SimpGlass)
                            .border(1.dp, SimpGlassBorder, RoundedCornerShape(30.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SimpTab.entries.forEach { t ->
                            val selected = t == tab
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(if (selected) SimpSeedContainer.copy(alpha = 0.85f) else Color.Transparent)
                                    .clickable { tab = t }
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = t.icon,
                                    contentDescription = t.label,
                                    tint = if (selected) SimpSeed else SimpTextMuted,
                                    modifier = Modifier.size(21.dp)
                                )
                                Text(
                                    text = t.label,
                                    color = if (selected) SimpSeed else SimpTextMuted,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SimpSquareCard(track: Track, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(128.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        ArtworkCard(track = track, shape = SimpArtworkShape, modifier = Modifier.size(128.dp))
        Spacer(Modifier.height(6.dp))
        Text(
            text = track.title,
            color = SimpTextPrimary,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = track.artist,
            color = SimpTextMuted,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SimpStatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SimpSurfaceHigh)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = SimpSeed, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold).tabular())
        Text(label, color = SimpTextMuted, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun SimpFloatingMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onClick: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(SimpGlass)
            .border(1.dp, SimpGlassBorder, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkCard(track = track, shape = SimpArtworkShape, modifier = Modifier.size(42.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = SimpTextPrimary, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = SimpTextMuted, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(48.dp)) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play or pause",
                    tint = SimpSeed
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next track", tint = SimpTextPrimary)
            }
        }
        // Subtle progress hairline along bottom edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(2.dp)
                    .background(SimpSeed)
            )
        }
    }
}
