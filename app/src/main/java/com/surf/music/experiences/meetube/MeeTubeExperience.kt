package com.surf.music.experiences.meetube

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.lyrics.SyncedLyricsPanel
import com.surf.music.ui.theme.liquidGlass

private enum class MeeTubeTab(val label: String) {
    FEED("Feed"),
    VIDEOS("Videos"),
    SEARCH("Search"),
    LIBRARY("Library")
}

private val MeeTubeAccent = Color(0xFFFF4D4F)
private val MeeTubeBg = Color(0xFF090B10)

/**
 * MeeTube-inspired experience: Dual YouTube Video + MeeTune Music mode toggle,
 * Liquid Glass floating rod nav, 16:9 video shelf, live Media3 PlayerView VIDEO_MODE,
 * 4K quality picker, SponsorBlock skip notice, and Dual Captions/Lyrics toggle.
 */
object MeeTubeExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.MEETUBE)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings

        val playbackState by player.playbackState.collectAsState()
        val lyrics by player.lyrics.collectAsState()
        val sponsorSegments by player.sponsorSegments.collectAsState()
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)

        var tab by rememberSaveable { mutableStateOf(MeeTubeTab.FEED) }
        var isMusicMode by rememberSaveable { mutableStateOf(false) }
        var showCaptions by rememberSaveable { mutableStateOf(false) }
        var query by rememberSaveable { mutableStateOf("") }

        val catalog = allTracks.ifEmpty { data.demoTracks }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MeeTubeBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Header + Dual YouTube / MeeTune switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isMusicMode) "MeeTune" else "MeeTube",
                        color = MeeTubeAccent,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassChip(
                            label = if (isMusicMode) "Music" else "Video",
                            selected = true,
                            onClick = {
                                isMusicMode = !isMusicMode
                                player.toggleVideoMode(!isMusicMode)
                            }
                        )
                        IconButton(onClick = context.onOpenExperienceSettings, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = Color.White)
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (tab) {
                        MeeTubeTab.FEED, MeeTubeTab.VIDEOS -> {
                            val activeTrack = playbackState.currentTrack
                            val filtered = if (tab == MeeTubeTab.VIDEOS) catalog.filter { it.hasVideo }.ifEmpty { catalog } else catalog
                            LazyColumn(
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 110.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Live 16:9 Media3 PlayerView viewport
                                if (activeTrack != null) {
                                    item {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .liquidGlass(RoundedCornerShape(22.dp), strong = true)
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(16f / 9f)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color.Black),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                val exo = player.activePlayer
                                                if (exo != null && !isMusicMode) {
                                                    AndroidView(
                                                        factory = { ctx -> PlayerView(ctx).apply { useController = false; this.player = exo } },
                                                        update = { view -> if (view.player !== exo) view.player = exo },
                                                        onRelease = { view -> view.player = null },
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                } else {
                                                    ArtworkCard(track = activeTrack, shape = RoundedCornerShape(16.dp), showGlyph = false, modifier = Modifier.fillMaxSize())
                                                    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.3f)))
                                                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(activeTrack.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        text = "${activeTrack.artist} · ${playbackState.activeVideoQuality.label}" +
                                                            if (sponsorSegments.isNotEmpty()) " · ${sponsorSegments.size} skipped" else "",
                                                        color = Color(0xFF9CA3AF),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                                IconButton(onClick = { showCaptions = !showCaptions }, modifier = Modifier.size(48.dp)) {
                                                    Icon(Icons.Rounded.Lyrics, contentDescription = "Toggle captions", tint = if (showCaptions) MeeTubeAccent else Color.White)
                                                }
                                                IconButton(onClick = player::togglePlayPause, modifier = Modifier.size(48.dp)) {
                                                    Icon(if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color.White)
                                                }
                                                IconButton(onClick = player::skipNext, modifier = Modifier.size(48.dp)) {
                                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                                                }
                                            }
                                            // 4K Quality Picker
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                listOf(VideoQuality.AUTO, VideoQuality.P720, VideoQuality.P1080, VideoQuality.P1440, VideoQuality.P2160).forEach { q ->
                                                    GlassChip(
                                                        label = q.label,
                                                        selected = playbackState.activeVideoQuality == q,
                                                        onClick = { player.setVideoQuality(q) }
                                                    )
                                                }
                                            }
                                            if (showCaptions) {
                                                Box(modifier = Modifier.fillMaxWidth().height(200.dp)) {
                                                    SyncedLyricsPanel(
                                                        lyrics = lyrics,
                                                        track = activeTrack,
                                                        positionMs = playbackState.positionMs,
                                                        style = settings.lyricsStyle,
                                                        showTranslation = settings.showTranslations,
                                                        showRomanization = settings.showRomanization,
                                                        onSelectStyle = { st -> context.onUpdateSettings { it.copy(lyricsStyle = st) } },
                                                        onToggleTranslation = { context.onUpdateSettings { it.copy(showTranslations = !it.showTranslations) } },
                                                        onSeekTo = player::seekTo,
                                                        onRefresh = { player.refreshLyrics(true) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                item {
                                    Text(
                                        text = if (tab == MeeTubeTab.VIDEOS) "4K Music Videos" else "Up Next Feed",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                }
                                items(filtered, key = { "mt_${it.id}" }) { track ->
                                    TrackRow(
                                        track = track,
                                        isCurrent = playbackState.currentTrack?.id == track.id,
                                        isPlaying = playbackState.isPlaying,
                                        onClick = { player.playTrack(track, filtered) }
                                    )
                                }
                            }
                        }

                        MeeTubeTab.SEARCH -> {
                            val results = remember(query, catalog) {
                                if (query.isBlank()) catalog else FuzzySearchEngine.rankTracks(query, catalog)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    placeholder = { Text("Search YouTube & MeeTune…") },
                                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MeeTubeAccent) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    items(results, key = { "mts_${it.id}" }) { track ->
                                        TrackRow(
                                            track = track,
                                            isCurrent = playbackState.currentTrack?.id == track.id,
                                            isPlaying = playbackState.isPlaying,
                                            onClick = { player.playTrack(track, results) }
                                        )
                                    }
                                }
                            }
                        }

                        MeeTubeTab.LIBRARY -> {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                item {
                                    Text("Saved Videos & Audio", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                    Spacer(Modifier.height(6.dp))
                                }
                                items(catalog, key = { "mtl_${it.id}" }) { track ->
                                    TrackRow(
                                        track = track,
                                        isCurrent = playbackState.currentTrack?.id == track.id,
                                        isPlaying = playbackState.isPlaying,
                                        onClick = { player.playTrack(track, catalog) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Floating Liquid Glass Rod Navigation
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 14.dp)
                    .liquidGlass(CircleShape, strong = true)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icons = listOf(Icons.Rounded.Home, Icons.Rounded.Videocam, Icons.Rounded.Search, Icons.Rounded.LibraryMusic)
                MeeTubeTab.entries.forEachIndexed { idx, entry ->
                    val active = tab == entry
                    IconButton(
                        onClick = { tab = entry },
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (active) MeeTubeAccent.copy(alpha = 0.22f) else Color.Transparent)
                    ) {
                        Icon(icons[idx], contentDescription = entry.label, tint = if (active) MeeTubeAccent else Color.White)
                    }
                }
            }
        }
    }
}
