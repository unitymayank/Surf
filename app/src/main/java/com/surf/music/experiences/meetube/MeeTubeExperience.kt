package com.surf.music.experiences.meetube

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Videocam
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.DownloadType
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.Track
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.lyrics.SyncedLyricsPanel
import com.surf.music.ui.theme.ArtworkPalette
import com.surf.music.ui.theme.liquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private enum class MeeTubeTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    VIDEOS("Videos", Icons.Rounded.Videocam),
    SEARCH("Search", Icons.Rounded.Search),
    YOU("You", Icons.Rounded.Person)
}

// Exact dark palette tokens from meetube/mobile/src/stmobile/res/values-night/colors_mobile.xml
private val MtBackground = Color(0xFF000000)         // mobile_color_background (AMOLED true black)
private val MtSurface = Color(0xFF1C1C21)            // mobile_color_surface
private val MtOnSurface = Color(0xFFF5F5F7)          // mobile_color_on_surface
private val MtOnSurfaceSecondary = Color(0x99FFFFFF) // mobile_color_on_surface_secondary
private val MtPrimaryRed = Color(0xFFD7372D)         // mobile_color_primary_dark
private val MtCastCyan = Color(0xFF64D2FF)           // mobile_color_link / cast_active
private val MtBarTint = Color(0xB8000000)            // meetube_bar_tint (~72% black)
private val MtGlassTint = Color(0x66000000)          // meetube_glass_tint (40% black)
private val MtGlassFill = Color(0x17FFFFFF)          // meetube_glass_fill (9% white)
private val MtGlassStroke = Color(0x24FFFFFF)        // meetube_glass_stroke (14% white hairline)
private val MtGlassRim = Color(0x3DFFFFFF)           // meetube_glass_rim (24% white lit rim)
private val MtGlassSheen = Color(0x1AFFFFFF)         // meetube_glass_sheen (10% white top sheen)
private val MtGlassSelected = Color(0x24FFFFFF)      // meetube_glass_selected (14% white)
private val MtNavInactive = Color(0xADFFFFFF)        // meetube_nav_inactive (68% white)
private val MtDivider = Color(0x1FFFFFFF)            // mobile_color_divider
private val MtPill = Color(0x1FFFFFFF)               // mobile_color_pill

// SiriGlow.java rainbow edge sweep colors
private val SiriGlowColors = listOf(
    Color(0xFFFF6A88),
    Color(0xFFFFB86B),
    Color(0xFFB45CFF),
    Color(0xFF5E9BFF),
    Color(0xFF4FD8FF),
    Color(0xFFFF6A88)
)

private val MtVideoTopics = listOf("All", "Music", "4K UHD", "Live", "Recently uploaded", "Hi-Res")
private val MtMusicTopics = listOf("All", "Quick Picks", "Focus", "Relax", "Workout", "Hi-Res")

/**
 * MeeTube visual parity experience grounded directly in yashoncode/meetube:
 * - True AMOLED black (#000000) + Liquid Glass rod nav (#66000000 fill, top sheen, #3DFFFFFF rim, animated glass pill)
 * - Dual-mode brand logo switcher: tap logo to toggle MeeTube (Video, #D7372D) ↔ MeeTune (Music, #64D2FF)
 * - Segmented glass chip track (Glass.CHIPS_SEGMENT)
 * - Compact watch card with live Media3 PlayerView VIDEO_MODE, 4K UHD badge, Most Replayed sparkline,
 *   SponsorBlock skip chip, "Open in MeeTune" bridge pill, and expandable Dual Captions / Synced Lyrics
 * - Authentic 16:9 video feed cards + MeeTune square cover grid
 * - SiriGlow rainbow border on Search field
 * - Floating glass mini-player docked directly above the Liquid Glass rod nav
 */
object MeeTubeExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.MEETUBE)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings
        val scope = rememberCoroutineScope()

        val playbackState by player.playbackState.collectAsState()
        val lyrics by player.lyrics.collectAsState()
        val sponsorSegments by player.sponsorSegments.collectAsState()
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)
        val likedTracks by data.libraryRepository.likedTracks.collectAsState(initial = emptyList())

        var tab by rememberSaveable { mutableStateOf(MeeTubeTab.HOME) }
        var isMusicMode by rememberSaveable { mutableStateOf(false) }
        var selectedTopic by rememberSaveable { mutableStateOf("All") }
        var showCaptions by rememberSaveable { mutableStateOf(false) }
        var showQualityRow by rememberSaveable { mutableStateOf(false) }
        var query by rememberSaveable { mutableStateOf("") }

        val catalog = allTracks.ifEmpty { data.demoTracks }
        val activeTrack = playbackState.currentTrack
        val accent by animateColorAsState(
            targetValue = if (isMusicMode) MtCastCyan else MtPrimaryRed,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "mtAccent"
        )
        val ambientPalette = remember(activeTrack?.id) { ArtworkPalette.fromTrack(activeTrack) }

        val topics = if (isMusicMode) MtMusicTopics else MtVideoTopics
        val filteredCatalog = remember(catalog, selectedTopic, isMusicMode) {
            when (selectedTopic) {
                "4K UHD" -> catalog.filter { it.hasVideo }.ifEmpty { catalog }
                "Hi-Res" -> catalog.filter { it.bitDepth >= 24 || it.codec.equals("FLAC", true) }.ifEmpty { catalog }
                "Live", "Recently uploaded", "Quick Picks" -> catalog
                else -> if (isMusicMode) catalog else catalog
            }
        }

        val toggleMode: () -> Unit = {
            isMusicMode = !isMusicMode
            selectedTopic = "All"
            player.toggleVideoMode(!isMusicMode)
        }

        val toggleLike: (Track) -> Unit = { track ->
            scope.launch(Dispatchers.IO) {
                data.libraryRepository.toggleLike(track)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MtBackground)
        ) {
            // Subtle AmbientGlow wash from current track (matches AmbientGlow.java / CoverGlow.java)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                (if (activeTrack != null) ambientPalette.primary else accent)
                                    .copy(alpha = if (isMusicMode) 0.24f else 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                // Frosted top bar (meetube_bar_tint) with tappable MeeTube ↔ MeeTune logo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MtBarTint)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tapping the logo toggles MeeTube ↔ MeeTune (exact README/FEATURES UX!)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = toggleMode)
                            .padding(end = 10.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isMusicMode) Icons.Rounded.MusicNote else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (isMusicMode) "MeeTune" else "MeeTube",
                                color = MtOnSurface,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.5).sp
                                )
                            )
                            Text(
                                text = if (isMusicMode) "Tap for Video" else "Tap for Music · Ad-Free",
                                color = MtOnSurfaceSecondary,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Pill showing active mode (MeeTubeSongPill style)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MtGlassFill)
                                .border(0.8.dp, MtGlassStroke, CircleShape)
                                .clickable(onClick = toggleMode)
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isMusicMode) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = if (isMusicMode) "Video" else "MeeTune",
                                    color = MtOnSurface,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }

                        IconButton(
                            onClick = context.onOpenExperienceSettings,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.SwapHoriz,
                                contentDescription = "Switch experience",
                                tint = MtOnSurface
                            )
                        }
                    }
                }

                // Segmented glass chip track (Glass.CHIPS_SEGMENT)
                if (tab == MeeTubeTab.HOME || tab == MeeTubeTab.VIDEOS) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        topics.forEach { topic ->
                            val selected = selectedTopic == topic
                            val bg by animateColorAsState(
                                targetValue = if (selected) MtOnSurface else MtGlassFill,
                                animationSpec = spring(stiffness = 450f),
                                label = "chipBg"
                            )
                            val fg = if (selected) MtBackground else MtOnSurface
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(
                                        0.7.dp,
                                        if (selected) Color.Transparent else MtGlassStroke,
                                        CircleShape
                                    )
                                    .clickable { selectedTopic = topic }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = topic,
                                    color = fg,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Main Content Area with frosted crossfade on mode/tab change
                Box(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = Pair(tab, isMusicMode),
                        transitionSpec = {
                            (fadeIn(spring(stiffness = 380f)) + scaleIn(initialScale = 0.98f))
                                .togetherWith(fadeOut(spring(stiffness = 420f)) + scaleOut(targetScale = 0.98f))
                        },
                        label = "mtContent"
                    ) { (currentTab, musicMode) ->
                        val bottomSpace = if (activeTrack != null) 168.dp else 104.dp
                        when (currentTab) {
                            MeeTubeTab.HOME, MeeTubeTab.VIDEOS -> {
                                val feedTracks = if (currentTab == MeeTubeTab.VIDEOS) {
                                    filteredCatalog.filter { it.hasVideo }.ifEmpty { filteredCatalog }
                                } else {
                                    filteredCatalog
                                }
                                LazyColumn(
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 6.dp,
                                        bottom = bottomSpace
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    // Compact Watch Card with live 16:9 Media3 PlayerView VIDEO_MODE
                                    if (activeTrack != null) {
                                        item(key = "mt_watch_card") {
                                            CompactWatchCard(
                                                track = activeTrack,
                                                isPlaying = playbackState.isPlaying,
                                                positionMs = playbackState.positionMs,
                                                durationMs = playbackState.durationMs.coerceAtLeast(activeTrack.durationMs),
                                                activeQuality = playbackState.activeVideoQuality,
                                                sponsorSkipCount = sponsorSegments.size,
                                                sponsorNotice = playbackState.sponsorBlockSkipNotice,
                                                isMusicMode = musicMode,
                                                showCaptions = showCaptions,
                                                showQualityRow = showQualityRow,
                                                accent = accent,
                                                activePlayer = player.activePlayer,
                                                lyricsContent = {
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
                                                },
                                                onPlayPause = player::togglePlayPause,
                                                onNext = player::skipNext,
                                                onSeek = player::seekTo,
                                                onToggleLike = { toggleLike(activeTrack) },
                                                onToggleCaptions = { showCaptions = !showCaptions },
                                                onToggleQualityRow = { showQualityRow = !showQualityRow },
                                                onSelectQuality = { q -> player.setVideoQuality(q) },
                                                onDownload = {
                                                    data.downloadManager.startDownload(
                                                        activeTrack,
                                                        if (musicMode) DownloadType.AUDIO else DownloadType.VIDEO_4K,
                                                        if (musicMode) null else playbackState.activeVideoQuality
                                                    )
                                                },
                                                onBridgeMode = toggleMode
                                            )
                                        }
                                    }

                                    // MeeTune square quick carousel when in Music Mode
                                    if (musicMode) {
                                        item(key = "meetune_carousel") {
                                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                                Text(
                                                    text = "Listen Again",
                                                    color = MtOnSurface,
                                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                                )
                                                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                                    items(feedTracks, key = { "mt_sq_${it.id}" }) { track ->
                                                        Column(
                                                            modifier = Modifier
                                                                .width(136.dp)
                                                                .clip(RoundedCornerShape(16.dp))
                                                                .background(MtGlassFill)
                                                                .border(0.6.dp, MtGlassStroke, RoundedCornerShape(16.dp))
                                                                .clickable { player.playTrack(track, feedTracks) }
                                                                .padding(8.dp)
                                                        ) {
                                                            ArtworkCard(
                                                                track = track,
                                                                shape = RoundedCornerShape(10.dp),
                                                                modifier = Modifier.size(120.dp)
                                                            )
                                                            Spacer(Modifier.height(6.dp))
                                                            Text(
                                                                text = track.title,
                                                                color = MtOnSurface,
                                                                style = MaterialTheme.typography.titleSmall,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = track.artist,
                                                                color = MtOnSurfaceSecondary,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item(key = "mt_feed_header") {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = when {
                                                    currentTab == MeeTubeTab.VIDEOS -> "4K Music Videos"
                                                    musicMode -> "Quick Picks"
                                                    else -> "Home Feed"
                                                },
                                                color = MtOnSurface,
                                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Rounded.Block, contentDescription = null, tint = MtCastCyan, modifier = Modifier.size(14.dp))
                                                Text(
                                                    text = "No Ads · SponsorBlock",
                                                    color = MtCastCyan,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                        }
                                    }

                                    if (musicMode && currentTab == MeeTubeTab.HOME) {
                                        items(feedTracks, key = { "mt_song_${it.id}" }) { track ->
                                            TrackRow(
                                                track = track,
                                                isCurrent = activeTrack?.id == track.id,
                                                isPlaying = playbackState.isPlaying,
                                                onClick = { player.playTrack(track, feedTracks) },
                                                onToggleLike = { toggleLike(track) }
                                            )
                                        }
                                    } else {
                                        // Authentic 16:9 MeeTube Video Feed Cards
                                        items(feedTracks, key = { "mt_vid_${it.id}" }) { track ->
                                            MeeTubeVideoFeedCard(
                                                track = track,
                                                isCurrent = activeTrack?.id == track.id,
                                                isPlaying = playbackState.isPlaying,
                                                accent = accent,
                                                onClick = { player.playTrack(track, feedTracks) },
                                                onDownload = {
                                                    data.downloadManager.startDownload(track, DownloadType.VIDEO_4K, VideoQuality.P2160)
                                                }
                                            )
                                        }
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
                                        .imePadding()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    // SiriGlow.java rainbow-bordered glass search field
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(22.dp))
                                            .border(
                                                width = if (query.isNotEmpty()) 1.8.dp else 1.dp,
                                                brush = if (query.isNotEmpty()) {
                                                    Brush.sweepGradient(SiriGlowColors)
                                                } else {
                                                    Brush.linearGradient(listOf(MtGlassRim, MtGlassStroke))
                                                },
                                                shape = RoundedCornerShape(22.dp)
                                            )
                                            .background(MtSurface)
                                    ) {
                                        OutlinedTextField(
                                            value = query,
                                            onValueChange = { query = it },
                                            placeholder = {
                                                Text(
                                                    if (musicMode) "Search MeeTune songs & lyrics…" else "Search YouTube & 4K videos…",
                                                    color = MtOnSurfaceSecondary
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(Icons.Rounded.Search, contentDescription = null, tint = accent)
                                            },
                                            singleLine = true,
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedBorderColor = Color.Transparent,
                                                unfocusedBorderColor = Color.Transparent,
                                                focusedTextColor = MtOnSurface,
                                                unfocusedTextColor = MtOnSurface,
                                                cursorColor = accent
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    LazyColumn(
                                        contentPadding = PaddingValues(bottom = bottomSpace),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(results, key = { "mts_${it.id}" }) { track ->
                                            TrackRow(
                                                track = track,
                                                isCurrent = activeTrack?.id == track.id,
                                                isPlaying = playbackState.isPlaying,
                                                onClick = { player.playTrack(track, results) },
                                                onToggleLike = { toggleLike(track) }
                                            )
                                        }
                                    }
                                }
                            }

                            MeeTubeTab.YOU -> {
                                LazyColumn(
                                    contentPadding = PaddingValues(
                                        start = 16.dp,
                                        end = 16.dp,
                                        top = 8.dp,
                                        bottom = bottomSpace
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item {
                                        // You header card (Recap / Offline / 4K Downloads)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(22.dp))
                                                .background(MtSurface)
                                                .border(0.8.dp, MtGlassStroke, RoundedCornerShape(22.dp))
                                                .padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("You", color = MtOnSurface, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                                                Text(
                                                    "${likedTracks.size} liked · ${catalog.size} saved · Smart Offline ready",
                                                    color = MtOnSurfaceSecondary,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.2f))
                                                    .border(0.8.dp, accent.copy(alpha = 0.5f), CircleShape)
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text("RECAP", color = accent, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                                            }
                                        }
                                    }
                                    item {
                                        Text(
                                            text = if (musicMode) "Liked Songs & Cache" else "Saved Videos & 4K Downloads",
                                            color = MtOnSurface,
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                    items(catalog, key = { "mtl_${it.id}" }) { track ->
                                        TrackRow(
                                            track = track,
                                            isCurrent = activeTrack?.id == track.id,
                                            isPlaying = playbackState.isPlaying,
                                            onClick = { player.playTrack(track, catalog) },
                                            onToggleLike = { toggleLike(track) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Floating Mini-Player Pill (MeeTuneMiniPill) docked right above the Liquid Glass rod nav
            AnimatedVisibility(
                visible = activeTrack != null && tab != MeeTubeTab.HOME && tab != MeeTubeTab.VIDEOS,
                enter = fadeIn(spring(stiffness = 380f)),
                exit = fadeOut(spring(stiffness = 420f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, bottom = 84.dp)
            ) {
                activeTrack?.let { track ->
                    MeeTubeMiniPill(
                        track = track,
                        isPlaying = playbackState.isPlaying,
                        accent = accent,
                        onPlayPause = player::togglePlayPause,
                        onNext = player::skipNext,
                        onOpen = { tab = MeeTubeTab.HOME }
                    )
                }
            }

            // Authentic Liquid Glass Rod Bottom Navigation (NavStyle.GLASSY / LiquidRod.java)
            LiquidGlassRodNav(
                currentTab = tab,
                accent = accent,
                onSelect = { tab = it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            )
        }
    }
}

@Composable
private fun CompactWatchCard(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    activeQuality: VideoQuality,
    sponsorSkipCount: Int,
    sponsorNotice: String?,
    isMusicMode: Boolean,
    showCaptions: Boolean,
    showQualityRow: Boolean,
    accent: Color,
    activePlayer: androidx.media3.common.Player?,
    lyricsContent: @Composable () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleLike: () -> Unit,
    onToggleCaptions: () -> Unit,
    onToggleQualityRow: () -> Unit,
    onSelectQuality: (VideoQuality) -> Unit,
    onDownload: () -> Unit,
    onBridgeMode: () -> Unit
) {
    val safeProgress = remember(positionMs, durationMs) {
        if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(24.dp), strong = true)
            .border(
                0.8.dp,
                Brush.verticalGradient(listOf(MtGlassRim, MtGlassStroke)),
                RoundedCornerShape(24.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 16:9 Live Media3 PlayerView viewport
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (activePlayer != null && !isMusicMode) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            this.player = activePlayer
                        }
                    },
                    update = { view -> if (view.player !== activePlayer) view.player = activePlayer },
                    onRelease = { view -> view.player = null },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ArtworkCard(
                    track = track,
                    shape = RoundedCornerShape(16.dp),
                    showGlyph = false,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.28f)))
                Icon(
                    imageVector = if (isMusicMode) Icons.Rounded.GraphicEq else Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(38.dp)
                )
            }

            // Top-left 4K / Quality glass badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(MtGlassTint)
                    .border(0.7.dp, MtGlassRim, CircleShape)
                    .clickable(onClick = onToggleQualityRow)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    Text(
                        text = if (isMusicMode) "${track.codec} ${track.bitrateKbps}k" else activeQuality.label,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            // Top-right SponsorBlock skip badge
            if (sponsorSkipCount > 0 || !sponsorNotice.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color(0xB300D4AA))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = sponsorNotice ?: "SB · $sponsorSkipCount skipped",
                        color = Color.Black,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Most Replayed heat-map sparkline + seek scrubber (MostReplayed.java style)
        MostReplayedSparkline(
            progress = safeProgress,
            accent = accent,
            onSeekFraction = { frac -> onSeek((frac * durationMs).toLong()) }
        )

        // Title + transport row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = MtOnSurface,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${formatDurationMs(positionMs)} / ${formatDurationMs(durationMs)}",
                    color = MtOnSurfaceSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            IconButton(onClick = onPlayPause, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = MtOnSurface
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = MtOnSurface)
            }
        }

        // Compact Watch Actions row (Like, Captions, Quality, Download, Open in MeeTune)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WatchActionPill(
                icon = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.ThumbUp,
                label = if (track.isLiked) "Liked" else "Like",
                active = track.isLiked,
                accent = accent,
                onClick = onToggleLike
            )
            WatchActionPill(
                icon = Icons.Rounded.ClosedCaption,
                label = "Lyrics",
                active = showCaptions,
                accent = accent,
                onClick = onToggleCaptions
            )
            WatchActionPill(
                icon = Icons.Rounded.HighQuality,
                label = activeQuality.label,
                active = showQualityRow,
                accent = accent,
                onClick = onToggleQualityRow
            )
            WatchActionPill(
                icon = Icons.Rounded.Download,
                label = if (isMusicMode) "Save Audio" else "4K Save",
                active = false,
                accent = accent,
                onClick = onDownload
            )
            WatchActionPill(
                icon = if (isMusicMode) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
                label = if (isMusicMode) "Watch Video" else "Open in MeeTune",
                active = true,
                accent = if (isMusicMode) MtPrimaryRed else MtCastCyan,
                onClick = onBridgeMode
            )
        }

        // 4K Quality selector row (collapsible)
        AnimatedVisibility(visible = showQualityRow) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(VideoQuality.AUTO, VideoQuality.P720, VideoQuality.P1080, VideoQuality.P1440, VideoQuality.P2160).forEach { q ->
                    val selected = activeQuality == q
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) accent else MtGlassFill)
                            .border(0.7.dp, if (selected) Color.Transparent else MtGlassStroke, CircleShape)
                            .clickable { onSelectQuality(q) }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = q.label,
                            color = if (selected) Color.White else MtOnSurface,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }

        // Expandable Dual Captions / Synced Lyrics panel
        AnimatedVisibility(visible = showCaptions) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0x66000000))
            ) {
                lyricsContent()
            }
        }
    }
}

@Composable
private fun WatchActionPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (active) accent.copy(alpha = 0.2f) else MtPill)
            .border(0.7.dp, if (active) accent.copy(alpha = 0.55f) else MtGlassStroke, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = label, tint = if (active) accent else MtOnSurface, modifier = Modifier.size(15.dp))
        Text(label, color = MtOnSurface, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
    }
}

@Composable
private fun MostReplayedSparkline(
    progress: Float,
    accent: Color,
    onSeekFraction: (Float) -> Unit
) {
    val safeProgress = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(24.dp)
            .clickable { onSeekFraction(((safeProgress + 0.1f) % 1f)) }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseY = h - 3.dp.toPx()

            // Subtle Most Replayed curve
            val path = Path().apply {
                moveTo(0f, baseY)
                val steps = 28
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val heat = (0.35f + 0.35f * sin(t * PI * 3.0).toFloat() + 0.25f * sin(t * PI * 7.0).toFloat())
                        .coerceIn(0.08f, 0.92f)
                    lineTo(t * w, baseY - heat * (h - 8.dp.toPx()))
                }
                lineTo(w, baseY)
                close()
            }
            drawPath(path, color = Color.White.copy(alpha = 0.11f))

            // Track background
            drawRoundRect(
                color = Color.White.copy(alpha = 0.22f),
                topLeft = Offset(0f, baseY - 1.5.dp.toPx()),
                size = Size(w, 3.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            // Played progress
            drawRoundRect(
                color = accent,
                topLeft = Offset(0f, baseY - 1.5.dp.toPx()),
                size = Size(w * safeProgress, 3.dp.toPx()),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
            // Glowing thumb dot
            drawCircle(
                color = Color.White,
                radius = 4.5.dp.toPx(),
                center = Offset(w * safeProgress, baseY)
            )
        }
    }
}

@Composable
private fun MeeTubeVideoFeedCard(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    accent: Color,
    onClick: () -> Unit,
    onDownload: () -> Unit
) {
    val palette = remember(track.id) { ArtworkPalette.fromTrack(track) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(if (isCurrent) MtSurface else Color.Transparent)
            .border(
                width = if (isCurrent) 0.9.dp else 0.dp,
                color = if (isCurrent) accent.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(bottom = 10.dp)
    ) {
        // 16:9 Thumbnail
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(16.dp))
        ) {
            ArtworkCard(
                track = track,
                shape = RoundedCornerShape(16.dp),
                showGlyph = true,
                modifier = Modifier.fillMaxSize()
            )
            if (isCurrent) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            // Top-left 4K / FLAC badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .clip(CircleShape)
                    .background(MtGlassTint)
                    .border(0.6.dp, MtGlassRim, CircleShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = if (track.hasVideo) "4K UHD" else "${track.codec} ${track.bitDepth}-bit",
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            // Bottom-right duration pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xC7000000))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = formatDurationMs(track.durationMs),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        // Channel avatar + title/meta + download icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.primary, palette.secondary))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = track.artist.firstOrNull()?.uppercase() ?: "S",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = if (isCurrent) accent else MtOnSurface,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.genre ?: "Music"} · ${track.year ?: 2026}",
                    color = MtOnSurfaceSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDownload, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Download, contentDescription = "Save 4K video", tint = MtOnSurfaceSecondary, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun MeeTubeMiniPill(
    track: Track,
    isPlaying: Boolean,
    accent: Color,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(CircleShape)
            .background(MtGlassTint)
            .border(0.8.dp, MtGlassRim, CircleShape)
            .clickable(onClick = onOpen)
            .padding(start = 8.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtworkCard(
            track = track,
            shape = CircleShape,
            modifier = Modifier.size(42.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(track.title, color = MtOnSurface, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = MtOnSurfaceSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onPlayPause, modifier = Modifier.size(48.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Play/Pause",
                tint = accent
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = MtOnSurface)
        }
    }
}

@Composable
private fun LiquidGlassRodNav(
    currentTab: MeeTubeTab,
    accent: Color,
    onSelect: (MeeTubeTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = CircleShape
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(62.dp)
            .clip(pillShape)
            .background(MtGlassTint)
            .background(
                Brush.verticalGradient(
                    colors = listOf(MtGlassSheen, Color.Transparent, Color(0x0DFFFFFF))
                )
            )
            .border(
                width = 0.9.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(MtGlassRim, MtGlassStroke, MtDivider)
                ),
                shape = pillShape
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MeeTubeTab.entries.forEach { entry ->
            val selected = currentTab == entry
            val scale by animateFloatAsState(
                targetValue = if (selected) 1.04f else 1f,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 900f),
                label = "mtNavScale"
            )
            val tint by animateColorAsState(
                targetValue = if (selected) MtOnSurface else MtNavInactive,
                animationSpec = spring(stiffness = 450f),
                label = "mtNavTint"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .clip(pillShape)
                    .background(if (selected) MtGlassSelected else Color.Transparent)
                    .border(
                        width = if (selected) 0.9.dp else 0.dp,
                        color = if (selected) Color(0x59FFFFFF) else Color.Transparent,
                        shape = pillShape
                    )
                    .clickable { onSelect(entry) },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = entry.label,
                        tint = if (selected) accent else tint,
                        modifier = Modifier.size((21f * scale).dp)
                    )
                    Text(
                        text = entry.label,
                        color = tint,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
