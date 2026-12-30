package com.surf.music.experiences.bitchord

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.ListeningStats
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.RepeatMode
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.core.rust.LyricsEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.lyrics.SyncedLyricsPanel
import com.surf.music.ui.player.QueueBottomSheet
import com.surf.music.ui.theme.ArtworkPalette
import com.surf.music.ui.theme.MeshGradientBackground
import com.surf.music.ui.theme.tabular

// BitChord's exact Apple Music dark palette (Theme.kt:25-37)
private val BcAccentRed = Color(0xFFFA2D48)
private val BcBg = Color(0xFF000000)
private val BcSurface = Color(0xFF0D0D0F)
private val BcSurfaceVariant = Color(0xFF1C1C1E)
private val BcSecondaryText = Color(0xFF8E8E93)
private val BcOutline = Color(0xFF2C2C2E)
private val BcGlassBorder = Color(0x2EFFFFFF)

private enum class BcTab(val label: String) {
    HOME("Home"),
    NEW("New"),
    LIBRARY("Library"),
    SEARCH("Search")
}

/**
 * BitChord visual-parity experience inspired by Apple Music / iOS 26:
 * - True obsidian black (#000000), #0D0D0F / #1C1C1E surfaces, #2C2C2E hairlines
 * - White primary controls + #FA2D48 Apple Music red reserved for Replay & active highlights
 * - Stacked frosted glass mini-player pill (56dp, 28dp radius) + iOS 26 tab pill + separate Search circle
 * - Expandable Now Playing sheet with animated artwork mesh backdrop, spring-scaled art,
 *   thin scrubber, Play/Pause morph, held-note glow lyrics panel, and queue sheet
 */
object BitChordExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.BITCHORD)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings

        val playbackState by player.playbackState.collectAsState()
        val lyrics by player.lyrics.collectAsState()
        val stats by data.libraryRepository.listeningStats.collectAsState(initial = ListeningStats())
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)
        val likedTracks by data.libraryRepository.likedTracks.collectAsState(initial = emptyList())
        val playlists by data.libraryRepository.playlists.collectAsState(initial = emptyList())

        var activeTab by rememberSaveable { mutableStateOf(BcTab.HOME) }
        var searchQuery by rememberSaveable { mutableStateOf("") }
        var sheetOpen by rememberSaveable { mutableStateOf(false) }
        var showLyricsInSheet by rememberSaveable { mutableStateOf(false) }
        var showQueueSheet by rememberSaveable { mutableStateOf(false) }

        BackHandler(enabled = sheetOpen) {
            if (showLyricsInSheet) showLyricsInSheet = false else sheetOpen = false
        }

        val catalog = allTracks.ifEmpty { data.demoTracks }
        val activeTrack = playbackState.currentTrack
        val palette = remember(activeTrack?.id, activeTrack?.title, activeTrack?.artist) {
            ArtworkPalette.fromTrack(activeTrack)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BcBg)
        ) {
            // Main tabbed content
            when (activeTab) {
                BcTab.HOME -> BcHomeView(
                    tracks = catalog,
                    stats = stats,
                    activeTrackId = activeTrack?.id,
                    isPlaying = playbackState.isPlaying,
                    onPlayTrack = { t, q -> player.playTrack(t, q) },
                    onOpenExperienceSettings = context.onOpenExperienceSettings
                )
                BcTab.NEW -> BcNewView(
                    tracks = catalog,
                    activeTrackId = activeTrack?.id,
                    isPlaying = playbackState.isPlaying,
                    onPlayTrack = { t, q -> player.playTrack(t, q) },
                    onOpenExperienceSettings = context.onOpenExperienceSettings
                )
                BcTab.LIBRARY -> BcLibraryView(
                    allTracks = catalog,
                    likedTracks = likedTracks,
                    playlistsCount = playlists.size,
                    activeTrackId = activeTrack?.id,
                    isPlaying = playbackState.isPlaying,
                    onPlayTrack = { t, q -> player.playTrack(t, q) },
                    onOpenExperienceSettings = context.onOpenExperienceSettings
                )
                BcTab.SEARCH -> BcSearchView(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    catalog = catalog,
                    activeTrackId = activeTrack?.id,
                    isPlaying = playbackState.isPlaying,
                    onPlayTrack = { t, q -> player.playTrack(t, q) },
                    onOpenExperienceSettings = context.onOpenExperienceSettings
                )
            }

            // iOS 26 / BitChord GlassNavBar: stacked 56dp Mini-Player pill + Tab pill + circular Search pill
            AnimatedVisibility(
                visible = !sheetOpen,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (activeTrack != null) {
                        BcMiniPlayerPill(
                            track = activeTrack,
                            isPlaying = playbackState.isPlaying,
                            isBuffering = playbackState.isBuffering,
                            progress = if (playbackState.durationMs > 0L) {
                                (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
                            } else 0f,
                            onExpand = { sheetOpen = true },
                            onTogglePlayPause = player::togglePlayPause,
                            onSkipNext = player::skipNext
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Main Tabs Pill (Home / New / Library)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .clip(RoundedCornerShape(29.dp))
                                .background(BcSurface.copy(alpha = 0.88f))
                                .border(0.75.dp, BcGlassBorder, RoundedCornerShape(29.dp))
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                Triple(BcTab.HOME, "Home", Icons.Rounded.Home),
                                Triple(BcTab.NEW, "New", Icons.Rounded.GridView),
                                Triple(BcTab.LIBRARY, "Library", Icons.Rounded.LibraryMusic)
                            ).forEach { (tab, label, icon) ->
                                val selected = activeTab == tab
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(24.dp))
                                        .background(if (selected) Color.White.copy(alpha = 0.13f) else Color.Transparent)
                                        .clickable { activeTab = tab }
                                        .padding(vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = if (selected) BcAccentRed else BcSecondaryText,
                                        modifier = Modifier.size(21.dp)
                                    )
                                    Text(
                                        text = label,
                                        color = if (selected) BcAccentRed else BcSecondaryText,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        letterSpacing = 0.2.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Dedicated circular Search Glass Pill (iOS 26 / Apple Music style)
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(CircleShape)
                                .background(
                                    if (activeTab == BcTab.SEARCH) BcAccentRed.copy(alpha = 0.22f)
                                    else BcSurface.copy(alpha = 0.88f)
                                )
                                .border(
                                    0.75.dp,
                                    if (activeTab == BcTab.SEARCH) BcAccentRed.copy(alpha = 0.55f) else BcGlassBorder,
                                    CircleShape
                                )
                                .clickable { activeTab = BcTab.SEARCH },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = if (activeTab == BcTab.SEARCH) BcAccentRed else Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // Full-Screen Expandable Now Playing Sheet (critically-damped PlayerSheetMotion spring)
            AnimatedVisibility(
                visible = sheetOpen && activeTrack != null,
                enter = slideInVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 210f)) { it } + fadeIn(),
                exit = slideOutVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 260f)) { it } + fadeOut()
            ) {
                if (activeTrack != null) {
                    val activeLine = remember(lyrics, playbackState.positionMs) {
                        lyrics.lines.getOrNull(LyricsEngine.findActiveLineIndex(lyrics, playbackState.positionMs))?.text
                    }
                    val artScale by animateFloatAsState(
                        targetValue = if (playbackState.isPlaying) 1.0f else 0.86f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
                        label = "bcSheetArtScale"
                    )
                    val artCorner by animateDpAsState(
                        targetValue = if (playbackState.isPlaying) 14.dp else 18.dp,
                        animationSpec = spring(stiffness = 280f),
                        label = "bcSheetArtCorner"
                    )

                    Box(modifier = Modifier.fillMaxSize()) {
                        MeshGradientBackground(palette = palette, intensity = 0.85f)
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .navigationBarsPadding()
                                .padding(horizontal = 24.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Drag grabber pill
                            Box(
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(5.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.36f))
                                    .clickable {
                                        if (showLyricsInSheet) showLyricsInSheet = false else sheetOpen = false
                                    }
                            )
                            Spacer(Modifier.height(10.dp))

                            // Stage: Artwork OR Full Synced Lyrics
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = showLyricsInSheet,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "bcSheetStage"
                                ) { lyricsVisible ->
                                    if (lyricsVisible) {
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
                                    } else {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(18.dp)
                                        ) {
                                            ArtworkCard(
                                                track = activeTrack,
                                                shape = RoundedCornerShape(artCorner),
                                                modifier = Modifier
                                                    .fillMaxWidth(0.92f)
                                                    .aspectRatio(1f)
                                                    .scale(artScale)
                                            )
                                            // Held-note glow lyrics peek
                                            Text(
                                                text = activeLine ?: "Tap lyrics below for time-synced view",
                                                color = Color.White.copy(alpha = 0.92f),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    shadow = Shadow(color = palette.primary.copy(alpha = 0.7f), blurRadius = 18f)
                                                ),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.clickable { showLyricsInSheet = true }
                                            )
                                        }
                                    }
                                }
                            }

                            // Title / Artist + Fidelity badge + Like
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeTrack.title,
                                        color = Color.White,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.25).sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = activeTrack.artist,
                                        color = Color.White.copy(alpha = 0.68f),
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = player::toggleLikeCurrent, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        imageVector = if (activeTrack.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = "Like",
                                        tint = if (activeTrack.isLiked) BcAccentRed else Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            // Thin Apple Music scrubber
                            val progress = if (playbackState.durationMs > 0L) {
                                (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f)
                            } else 0f
                            Slider(
                                value = progress,
                                onValueChange = { frac -> player.seekTo((frac * playbackState.durationMs).toLong()) },
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.24f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    formatDurationMs(playbackState.positionMs),
                                    color = Color.White.copy(alpha = 0.62f),
                                    fontSize = 11.sp,
                                    style = MaterialTheme.typography.labelSmall.tabular()
                                )
                                playbackState.audioFidelity?.let { f ->
                                    FidelityBadge(tier = f.tier, label = f.tier.badgeText)
                                }
                                Text(
                                    "-${formatDurationMs((playbackState.durationMs - playbackState.positionMs).coerceAtLeast(0L))}",
                                    color = Color.White.copy(alpha = 0.62f),
                                    fontSize = 11.sp,
                                    style = MaterialTheme.typography.labelSmall.tabular()
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            // Clean white Apple Music Transport
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = player::toggleShuffle, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (playbackState.shuffleEnabled) BcAccentRed else Color.White.copy(alpha = 0.7f)
                                    )
                                }
                                IconButton(onClick = player::skipPrevious, modifier = Modifier.size(56.dp)) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(38.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = player::togglePlayPause),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (playbackState.isBuffering) {
                                        CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(30.dp))
                                    } else {
                                        AnimatedContent(
                                            targetState = playbackState.isPlaying,
                                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                                            label = "bcPlayMorph"
                                        ) { playing ->
                                            Icon(
                                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (playing) "Pause" else "Play",
                                                tint = Color.White,
                                                modifier = Modifier.size(48.dp)
                                            )
                                        }
                                    }
                                }
                                IconButton(onClick = player::skipNext, modifier = Modifier.size(56.dp)) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(38.dp))
                                }
                                IconButton(onClick = player::cycleRepeatMode, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        if (playbackState.repeatMode == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                        contentDescription = "Repeat",
                                        tint = if (playbackState.repeatMode != RepeatMode.OFF) BcAccentRed else Color.White.copy(alpha = 0.7f)
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            // Bottom trio: Lyrics / Switcher / Queue
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { showLyricsInSheet = !showLyricsInSheet }, modifier = Modifier.size(48.dp)) {
                                    Icon(
                                        Icons.Rounded.Lyrics,
                                        contentDescription = "Lyrics",
                                        tint = if (showLyricsInSheet) Color.White else Color.White.copy(alpha = 0.58f)
                                    )
                                }
                                IconButton(onClick = {
                                    sheetOpen = false
                                    context.onOpenExperienceSettings()
                                }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = Color.White.copy(alpha = 0.58f))
                                }
                                IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue", tint = Color.White.copy(alpha = 0.58f))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showQueueSheet) {
            QueueBottomSheet(
                playbackState = playbackState,
                onPlayTrack = { t -> player.playTrack(t); showQueueSheet = false },
                onRemove = player::removeFromQueue,
                onDismiss = { showQueueSheet = false }
            )
        }
    }
}

@Composable
private fun BcHeader(title: String, onOpenExperienceSettings: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(BcSurfaceVariant)
                .border(0.7.dp, BcGlassBorder, CircleShape)
                .clickable(onClick = onOpenExperienceSettings),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun BcHomeView(
    tracks: List<Track>,
    stats: ListeningStats,
    activeTrackId: String?,
    isPlaying: Boolean,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenExperienceSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        item { BcHeader("Home", onOpenExperienceSettings) }

        // Top Picks Editorial Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Top Picks for You",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.25).sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(tracks, key = { "bcpick_${it.id}" }) { t ->
                        val palette = remember(t.id) { ArtworkPalette.fromTrack(t) }
                        Column(
                            modifier = Modifier
                                .width(220.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Brush.verticalGradient(listOf(palette.primary.copy(alpha = 0.35f), BcSurfaceVariant)))
                                .clickable { onPlayTrack(t, tracks) }
                        ) {
                            ArtworkCard(track = t, shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp), modifier = Modifier.fillMaxWidth().height(200.dp))
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(t.genre?.uppercase() ?: "MADE FOR YOU", color = Color.White.copy(alpha = 0.65f), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp)
                                Text(t.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(t.artist, color = BcSecondaryText, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Apple Music Replay Highlight Card (signature #FA2D48 red)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(BcAccentRed.copy(alpha = 0.92f), Color(0xFF9F1239))))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("REPLAY", color = Color.White.copy(alpha = 0.88f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    }
                    Text("${stats.totalTracksPlayed} plays · ${formatDurationMs(stats.totalListeningTimeMs)}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Avg Audio Fidelity ${stats.averageFidelityScore}/100", color = Color.White.copy(alpha = 0.84f), fontSize = 12.sp)
                }
                Text("26", color = Color.White.copy(alpha = 0.35f), fontSize = 42.sp, fontWeight = FontWeight.Black)
            }
        }

        // Recently Played Shelf
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Recently Played",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.25).sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(tracks.reversed(), key = { "bcrec_${it.id}" }) { t ->
                        Column(
                            modifier = Modifier
                                .width(142.dp)
                                .clickable { onPlayTrack(t, tracks) }
                        ) {
                            ArtworkCard(track = t, shape = RoundedCornerShape(10.dp), modifier = Modifier.size(142.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(t.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, color = BcSecondaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Crisp hairline-divided tracks list
        item {
            Text(
                "Listen Now",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.25).sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        items(tracks, key = { "bcrow_${it.id}" }) { t ->
            BcTrackRow(t, isCurrent = activeTrackId == t.id, isPlaying = isPlaying) { onPlayTrack(t, tracks) }
        }
    }
}

@Composable
private fun BcNewView(
    tracks: List<Track>,
    activeTrackId: String?,
    isPlaying: Boolean,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenExperienceSettings: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { BcHeader("New", onOpenExperienceSettings) }
        item {
            Text(
                "Top Charts",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
        items(tracks.sortedByDescending { it.playCount }, key = { "bcchart_${it.id}" }) { t ->
            BcTrackRow(t, isCurrent = activeTrackId == t.id, isPlaying = isPlaying) { onPlayTrack(t, tracks) }
        }
    }
}

@Composable
private fun BcLibraryView(
    allTracks: List<Track>,
    likedTracks: List<Track>,
    playlistsCount: Int,
    activeTrackId: String?,
    isPlaying: Boolean,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenExperienceSettings: () -> Unit
) {
    val hiResCount = remember(allTracks) { allTracks.count { it.source == TrackSource.LOCAL_HIRES } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 170.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item { BcHeader("Library", onOpenExperienceSettings) }
        item {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("Playlists · $playlistsCount", color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(vertical = 10.dp))
                HorizontalDivider(color = BcOutline, thickness = 0.5.dp)
                Text("Liked Songs · ${likedTracks.size}", color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(vertical = 10.dp))
                HorizontalDivider(color = BcOutline, thickness = 0.5.dp)
                Text("Hi-Res Downloads · $hiResCount", color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(vertical = 10.dp))
                HorizontalDivider(color = BcOutline, thickness = 0.5.dp)
            }
        }
        item {
            Text(
                "Recently Added",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
        items(allTracks, key = { "bclib_${it.id}" }) { t ->
            BcTrackRow(t, isCurrent = activeTrackId == t.id, isPlaying = isPlaying) { onPlayTrack(t, allTracks) }
        }
    }
}

@Composable
private fun BcSearchView(
    query: String,
    onQueryChange: (String) -> Unit,
    catalog: List<Track>,
    activeTrackId: String?,
    isPlaying: Boolean,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenExperienceSettings: () -> Unit
) {
    val results = remember(query, catalog) {
        if (query.isBlank()) catalog else FuzzySearchEngine.rankTracks(query, catalog)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        BcHeader("Search", onOpenExperienceSettings)
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Artists, Songs, Lyrics and More", color = BcSecondaryText) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = BcSecondaryText) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = BcSecondaryText)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = BcSurfaceVariant,
                unfocusedContainerColor = BcSurfaceVariant,
                focusedBorderColor = BcGlassBorder,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp)
        )
        LazyColumn(contentPadding = PaddingValues(bottom = 170.dp, top = 8.dp)) {
            items(results, key = { "bcsearch_${it.id}" }) { t ->
                BcTrackRow(t, isCurrent = activeTrackId == t.id, isPlaying = isPlaying) { onPlayTrack(t, results) }
            }
        }
    }
}

@Composable
private fun BcTrackRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkCard(track = track, shape = RoundedCornerShape(8.dp), modifier = Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isCurrent) BcAccentRed else Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.05.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist}${if (isCurrent && isPlaying) " · Playing" else ""}",
                    color = BcSecondaryText,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatDurationMs(track.durationMs),
                color = BcSecondaryText,
                fontSize = 12.sp,
                style = MaterialTheme.typography.labelSmall.tabular()
            )
        }
        HorizontalDivider(
            color = BcOutline,
            thickness = 0.5.dp,
            modifier = Modifier.padding(start = 80.dp, end = 20.dp)
        )
    }
}

/**
 * Exact BitChord / Apple Music 56dp floating mini-player pill (28dp corner radius, 40dp art).
 */
@Composable
private fun BcMiniPlayerPill(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progress: Float,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(BcSurface.copy(alpha = 0.90f))
            .border(0.75.dp, BcGlassBorder, RoundedCornerShape(28.dp))
            .clickable(onClick = onExpand)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArtworkCard(track = track, shape = RoundedCornerShape(8.dp), modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(track.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = BcSecondaryText, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(44.dp)) {
                if (isBuffering) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            IconButton(onClick = onSkipNext, modifier = Modifier.size(44.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        // Subtle 2dp progress hairline inside the pill bottom edge
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color.Transparent)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(2.dp)
                    .background(Color.White.copy(alpha = 0.65f))
            )
        }
    }
}
