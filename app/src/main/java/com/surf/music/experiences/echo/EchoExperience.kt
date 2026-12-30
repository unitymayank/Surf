package com.surf.music.experiences.echo

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.ExperienceCapability
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.Track
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.core.rust.DspMathEngine
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.player.NowPlayingSheet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Exact Echo Music Nothing-OS OLED tokens from /tmp/refs/Echo-Music/DESIGN.md
private val EchoCanvas = Color(0xFF000000)
private val EchoSurface1 = Color(0xFF111111)
private val EchoSurface2 = Color(0xFF1C1C1E)
private val EchoBorder = Color(0xFF2A2A2D)
private val EchoInkPrimary = Color(0xFFFFFFFF)
private val EchoInkSecondary = Color(0xFF8E8E93)
private val EchoInkMuted = Color(0xFF48484A)
private val NothingRed = Color(0xFFD71921)
private val EchoSeedRose = Color(0xFFED5564)

private enum class EchoTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    CROSSMIX("Crossmix", Icons.Rounded.AutoAwesome),
    LIBRARY("Library", Icons.Rounded.LibraryMusic),
    AUDIO_LAB("Lab", Icons.Rounded.Tune),
    SEARCH("Search", Icons.Rounded.Search)
}

private val CrossmixStyles = listOf(
    "Beat Match",
    "Smooth Fade",
    "Bass Swap",
    "Echo Out",
    "Quick Cut"
)

/**
 * Echo Music default Surf experience — visual parity pass against `/tmp/refs/Echo-Music/DESIGN.md`
 * and `FloatingNavBar.kt`:
 * - Pure `#000000` OLED canvas, `#111111` surface-1 bento cards (`24.dp` corners, `1.dp` `#2A2A2D` hairline),
 *   `#1C1C1E` surface-2 pills, `#D71921` Nothing Red accent (optional `#ED5564` warm glass seed toggle).
 * - iOS 26-style floating pill bottom tab bar with standalone circular Search button (`AppFloatingNavBar`).
 * - Docked pill mini-player with circular red progress ring (`NothingCircularProgressArtwork`).
 * - `NothingArtworkFrame` crop marks, `NothingDottedDivider`, `NothingDottedSeekbar`, zero-padded mono indices.
 * - Full `MusicFlowEntryCard` launching Now Playing / lyrics-first view.
 */
object EchoExperience : ExperienceModule {

    override val descriptor: ExperienceDescriptor = ExperienceDescriptor(
        experience = PlayerExperience.ECHO_MUSIC,
        capabilities = listOf(
            ExperienceCapability.CROSSMIX_DJ,
            ExperienceCapability.AUDIO_LAB,
            ExperienceCapability.WORD_LYRICS,
            ExperienceCapability.USB_DAC
        ),
        isDefault = true
    )

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings

        val playbackState by player.playbackState.collectAsState()
        val lyrics by player.lyrics.collectAsState()
        val sponsorSegments by player.sponsorSegments.collectAsState()
        val voteInfo by player.voteInfo.collectAsState()
        val visualizerBands by player.visualizerBands.collectAsState()
        val equalizerState by player.equalizerState.collectAsState()
        val usbDacState by player.usbDacState.collectAsState()
        val outputDevices by player.outputDevices.collectAsState()

        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)
        val likedTracks by data.libraryRepository.likedTracks.collectAsState(initial = emptyList())
        val playlists by data.libraryRepository.playlists.collectAsState(initial = emptyList())

        var selectedTabName by rememberSaveable { mutableStateOf(EchoTab.HOME.name) }
        val selectedTab = EchoTab.valueOf(selectedTabName)
        var crossmixStyle by rememberSaveable { mutableStateOf(CrossmixStyles.first()) }
        var isNowPlayingOpen by rememberSaveable { mutableStateOf(false) }
        var useRoseSeed by rememberSaveable { mutableStateOf(false) }
        var searchQuery by rememberSaveable { mutableStateOf("") }

        val accent = if (useRoseSeed) EchoSeedRose else NothingRed
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val progress = if (playbackState.durationMs > 0L) {
            (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).let {
                if (it.isFinite()) it.coerceIn(0f, 1f) else 0f
            }
        } else 0f

        BackHandler(enabled = isNowPlayingOpen) { isNowPlayingOpen = false }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EchoCanvas)
        ) {
            // Subtle hardware dot-matrix grid + restrained atmospheric glow
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 30.dp.toPx()
                val cols = (size.width / step).toInt()
                val rows = (size.height / step).toInt()
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        drawCircle(
                            color = Color(0x0CFFFFFF),
                            radius = 0.85.dp.toPx(),
                            center = Offset(c * step, r * step)
                        )
                    }
                }
                if (useRoseSeed) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.18f), Color.Transparent),
                            center = Offset(size.width * 0.85f, size.height * 0.1f),
                            radius = size.width * 0.7f
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.1f),
                        radius = size.width * 0.7f
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusTop)
            ) {
                // Minimal hardware-inspired Echo top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(Modifier.width(9.dp))
                        Text(
                            text = "ECHO",
                            color = EchoInkPrimary,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 3.5.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (useRoseSeed) "GLASS" else "NOTHING",
                            color = accent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .border(1.dp, accent.copy(alpha = 0.55f), CircleShape)
                                .clickable { useRoseSeed = !useRoseSeed }
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Experience switcher pill (matches Echo Surface-2 pill button)
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(EchoSurface2)
                                .border(1.dp, EchoBorder, CircleShape)
                                .clickable(onClick = context.onOpenExperienceSettings)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Switch Player Experience",
                                tint = EchoInkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "7 APPS",
                                color = EchoInkPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                }

                // Active tab content
                val bottomPad = navBottom + if (playbackState.currentTrack != null) 168.dp else 98.dp
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "echo_tab_content",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    val catalog = allTracks.ifEmpty { data.demoTracks }
                    when (tab) {
                        EchoTab.HOME -> EchoHomeTab(
                            tracks = catalog,
                            currentTrack = playbackState.currentTrack,
                            isPlaying = playbackState.isPlaying,
                            progress = progress,
                            accent = accent,
                            bottomPad = bottomPad,
                            onPlayTrack = { track -> player.playTrack(track, catalog) },
                            onTogglePlay = player::togglePlayPause,
                            onToggleLike = player::toggleLikeCurrent,
                            onOpenPlayer = { isNowPlayingOpen = true },
                            onOpenExperiencePicker = context.onOpenExperienceSettings
                        )

                        EchoTab.CROSSMIX -> EchoCrossmixTab(
                            crossfadeSeconds = settings.crossfadeSeconds,
                            gapless = settings.gaplessEnabled,
                            replayGain = settings.replayGainEnabled,
                            activeStyle = crossmixStyle,
                            accent = accent,
                            bottomPad = bottomPad,
                            onStyleSelect = { crossmixStyle = it },
                            onCrossfadeChange = { sec -> context.onUpdateSettings { it.copy(crossfadeSeconds = sec) } },
                            onGaplessChange = { enabled -> context.onUpdateSettings { it.copy(gaplessEnabled = enabled) } },
                            onReplayGainChange = { enabled -> context.onUpdateSettings { it.copy(replayGainEnabled = enabled) } }
                        )

                        EchoTab.LIBRARY -> EchoLibraryTab(
                            likedCount = likedTracks.size,
                            playlistCount = playlists.size,
                            tracks = likedTracks.ifEmpty { catalog },
                            currentTrackId = playbackState.currentTrack?.id,
                            accent = accent,
                            bottomPad = bottomPad,
                            onPlayTrack = { track, queue -> player.playTrack(track, queue) }
                        )

                        EchoTab.AUDIO_LAB -> EchoAudioLabTab(
                            currentTrack = playbackState.currentTrack,
                            eqEnabled = equalizerState.enabled,
                            activePreset = equalizerState.preset,
                            usbConnected = usbDacState.isConnected,
                            bitPerfectEnabled = usbDacState.bitPerfectEnabled,
                            accent = accent,
                            bottomPad = bottomPad,
                            onEqEnabledChange = player::setEqEnabled,
                            onPresetSelect = player::selectEqPreset,
                            onBitPerfectChange = player::setBitPerfectEnabled
                        )

                        EchoTab.SEARCH -> EchoSearchTab(
                            query = searchQuery,
                            catalog = catalog,
                            currentTrackId = playbackState.currentTrack?.id,
                            accent = accent,
                            bottomPad = bottomPad,
                            onQueryChange = { searchQuery = it },
                            onPlayTrack = { track -> player.playTrack(track, catalog) }
                        )
                    }
                }
            }

            // Bottom floating dock: Mini-player accessory + iOS-26 style pill tab bar + circular Search button
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = navBottom + 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnimatedVisibility(
                    visible = playbackState.currentTrack != null && !isNowPlayingOpen,
                    enter = slideInVertically { it / 2 } + fadeIn(),
                    exit = slideOutVertically { it / 2 } + fadeOut()
                ) {
                    playbackState.currentTrack?.let { track ->
                        EchoCircularMiniPlayer(
                            track = track,
                            isPlaying = playbackState.isPlaying,
                            progress = progress,
                            accent = accent,
                            onOpen = { isNowPlayingOpen = true },
                            onTogglePlay = player::togglePlayPause,
                            onNext = player::skipNext
                        )
                    }
                }

                // Exact Echo Music `AppFloatingNavBar` geometry: pill tabs + standalone circular Search tab
                if (!isNowPlayingOpen) {
                    EchoFloatingTabBar(
                        selectedTab = selectedTab,
                        accent = accent,
                        onSelectTab = { selectedTabName = it.name }
                    )
                }
            }

            // Full Now Playing Sheet
            AnimatedVisibility(
                visible = isNowPlayingOpen,
                enter = slideInVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 195f)
                ) { it } + fadeIn(),
                exit = slideOutVertically(
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 195f)
                ) { it } + fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyrics = lyrics,
                    sponsorSegments = sponsorSegments,
                    voteInfo = voteInfo,
                    visualizerBands = visualizerBands,
                    settings = settings,
                    outputDevices = outputDevices,
                    usbDacState = usbDacState,
                    onDismiss = { isNowPlayingOpen = false },
                    onTogglePlayPause = player::togglePlayPause,
                    onSkipNext = player::skipNext,
                    onSkipPrevious = player::skipPrevious,
                    onSeekTo = player::seekTo,
                    onToggleShuffle = player::toggleShuffle,
                    onCycleRepeat = player::cycleRepeatMode,
                    onToggleLike = player::toggleLikeCurrent,
                    onSelectSkin = { skin -> context.onUpdateSettings { it.copy(skinType = skin) } },
                    onSelectLyricsStyle = { style -> context.onUpdateSettings { it.copy(lyricsStyle = style) } },
                    onToggleTranslation = { context.onUpdateSettings { it.copy(showTranslations = !it.showTranslations) } },
                    onRefreshLyrics = { player.refreshLyrics(true) },
                    onToggleVideoMode = player::toggleVideoMode,
                    onSelectVideoQuality = player::setVideoQuality,
                    onSpeedChange = player::setPlaybackSpeed,
                    onPitchChange = player::setPlaybackPitch,
                    onSetSleepMinutes = player::setSleepTimerMinutes,
                    onSetSleepEndOfTrack = player::setSleepTimerEndOfTrack,
                    onCancelSleep = player::cancelSleepTimer,
                    onToggleBitPerfect = player::setBitPerfectEnabled,
                    onPlayQueueTrack = { t -> player.playTrack(t, playbackState.queue) },
                    onRemoveFromQueue = player::removeFromQueue,
                    activePlayer = player.activePlayer,
                    onDownload = {
                        playbackState.currentTrack?.let { t -> data.downloadManager.startDownload(t) }
                    },
                    onStartRadio = { player.startRadio() }
                )
            }
        }
    }
}

@Composable
private fun EchoFloatingTabBar(
    selectedTab: EchoTab,
    accent: Color,
    onSelectTab: (EchoTab) -> Unit
) {
    val mainTabs = remember { listOf(EchoTab.HOME, EchoTab.CROSSMIX, EchoTab.LIBRARY, EchoTab.AUDIO_LAB) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Left pill tab container
        Row(
            modifier = Modifier
                .weight(1f)
                .height(60.dp)
                .clip(CircleShape)
                .background(EchoSurface1.copy(alpha = 0.94f))
                .border(1.dp, EchoBorder, CircleShape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            mainTabs.forEach { tab ->
                val isSelected = tab == selectedTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (isSelected) EchoSurface2 else Color.Transparent)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (isSelected) EchoInkPrimary else EchoInkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.height(2.dp))
                    Box(
                        modifier = Modifier
                            .size(width = if (isSelected) 4.dp else 0.dp, height = 4.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) accent else Color.Transparent)
                    )
                }
            }
        }

        // Standalone circular Search tab (signature Echo Music `AppFloatingNavBar`)
        val isSearchSelected = selectedTab == EchoTab.SEARCH
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(if (isSearchSelected) accent else EchoSurface1.copy(alpha = 0.94f))
                .border(1.dp, if (isSearchSelected) accent else EchoBorder, CircleShape)
                .clickable { onSelectTab(EchoTab.SEARCH) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = EchoInkPrimary,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}

@Composable
private fun EchoHomeTab(
    tracks: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    progress: Float,
    accent: Color,
    bottomPad: Dp,
    onPlayTrack: (Track) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenExperiencePicker: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero card with NothingArtworkFrame crop marks + NothingDottedSeekbar
        item {
            val hero = currentTrack ?: tracks.firstOrNull()
            if (hero != null) {
                val score = remember(hero.id, hero.codec, hero.bitrateKbps, hero.sampleRateHz, hero.bitDepth) {
                    AudioFidelityEngine.score(hero)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(EchoSurface1)
                        .border(1.dp, EchoBorder, RoundedCornerShape(24.dp))
                        .clickable(onClick = onOpenPlayer)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        NothingArtworkFrame(track = hero, size = 84.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isPlaying) accent else EchoInkMuted)
                                )
                                Text(
                                    text = if (isPlaying) "NOW SPINNING" else "STANDBY",
                                    color = if (isPlaying) accent else EchoInkSecondary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = hero.title,
                                color = EchoInkPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = hero.artist,
                                color = EchoInkSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            FidelityBadge(tier = score.tier)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = onTogglePlay,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                    tint = EchoInkPrimary
                                )
                            }
                            IconButton(onClick = onToggleLike, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    imageVector = if (hero.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Like",
                                    tint = if (hero.isLiked) accent else EchoInkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Signature Echo `NothingDottedSeekbar`
                    NothingDottedSeekbar(progress = progress, accent = accent)
                }
            }
        }

        // MusicFlowEntryCard (per DESIGN.md: 24.dp flat card with inverted circular icon)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(EchoSurface1)
                    .border(1.dp, EchoBorder, RoundedCornerShape(24.dp))
                    .clickable(onClick = onOpenPlayer)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(EchoInkPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = EchoCanvas,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "MUSIC FLOW",
                        color = EchoInkPrimary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = "Full-bleed synced lyrics & swipe discovery",
                        color = EchoInkSecondary,
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = "OPEN",
                    color = accent,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
        }

        item {
            NothingDottedDivider()
        }

        // Quick Picks header with mono count
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QUICK PICKS",
                    color = EchoInkSecondary,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.8.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${tracks.size.toString().padStart(2, '0')} TRACKS",
                    color = EchoInkMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )
            }
        }

        // Numbered zero-padded bento track list (`01`, `02`, `03`...)
        itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
            val isCurrent = track.id == currentTrack?.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isCurrent) accent.copy(alpha = 0.12f) else EchoSurface1)
                    .border(
                        width = 1.dp,
                        color = if (isCurrent) accent.copy(alpha = 0.6f) else EchoBorder,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable { onPlayTrack(track) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = (idx + 1).toString().padStart(2, '0'),
                    color = if (isCurrent) accent else EchoInkMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.width(22.dp)
                )
                ArtworkCard(track = track, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = if (isCurrent) EchoInkPrimary else EchoInkPrimary.copy(alpha = 0.94f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} · ${track.codec} ${track.bitrateKbps}K",
                        color = EchoInkSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isCurrent) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(accent)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = EchoInkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun NothingArtworkFrame(
    track: Track,
    size: Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, EchoBorder, RoundedCornerShape(14.dp))
    ) {
        ArtworkCard(
            track = track,
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(14.dp)
        )
        // Subtle hardware crop marks
        Canvas(modifier = Modifier.fillMaxSize()) {
            val mark = 8.dp.toPx()
            val inset = 4.dp.toPx()
            val color = Color(0x88FFFFFF)
            val stroke = 1.dp.toPx()
            // Top-left
            drawLine(color, Offset(inset, inset), Offset(inset + mark, inset), stroke)
            drawLine(color, Offset(inset, inset), Offset(inset, inset + mark), stroke)
            // Bottom-right
            drawLine(color, Offset(this.size.width - inset, this.size.height - inset), Offset(this.size.width - inset - mark, this.size.height - inset), stroke)
            drawLine(color, Offset(this.size.width - inset, this.size.height - inset), Offset(this.size.width - inset, this.size.height - inset - mark), stroke)
        }
    }
}

@Composable
private fun NothingDottedDivider() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
    ) {
        val dotSpacing = 10.dp.toPx()
        val count = (size.width / dotSpacing).toInt()
        val y = size.height / 2f
        for (i in 0..count) {
            drawCircle(
                color = EchoBorder,
                radius = 1.dp.toPx(),
                center = Offset(i * dotSpacing, y)
            )
        }
    }
}

@Composable
private fun NothingDottedSeekbar(
    progress: Float,
    accent: Color
) {
    val safe = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val y = size.height / 2f
        val splitX = size.width * safe
        // Remaining dotted track
        drawLine(
            color = EchoInkMuted,
            start = Offset(splitX, y),
            end = Offset(size.width, y),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx()))
        )
        // Elapsed solid line
        if (splitX > 0f) {
            drawLine(
                color = EchoInkPrimary,
                start = Offset(0f, y),
                end = Offset(splitX, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Signature Nothing Red thumb dot
        drawCircle(
            color = accent,
            radius = 4.5.dp.toPx(),
            center = Offset(splitX, y)
        )
    }
}

@Composable
private fun EchoCircularMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    accent: Color,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    val safe = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(EchoSurface1.copy(alpha = 0.96f))
            .border(1.dp, EchoBorder, CircleShape)
            .clickable(onClick = onOpen)
            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Signature `NothingCircularProgressArtwork` with circular ring + red progress dot
        Box(
            modifier = Modifier.size(46.dp),
            contentAlignment = Alignment.Center
        ) {
            ArtworkCard(
                track = track,
                modifier = Modifier.size(38.dp),
                shape = CircleShape
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 2.dp.toPx()
                drawArc(
                    color = EchoBorder,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeW)
                )
                val sweep = safe * 360f
                drawArc(
                    color = EchoInkPrimary,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                val rad = Math.toRadians((-90f + sweep).toDouble())
                val r = (size.minDimension - strokeW) / 2f
                val cx = size.width / 2f + (r * cos(rad)).toFloat()
                val cy = size.height / 2f + (r * sin(rad)).toFloat()
                drawCircle(
                    color = accent,
                    radius = 3.dp.toPx(),
                    center = Offset(cx, cy)
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                color = EchoInkPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = EchoInkSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onTogglePlay, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = EchoInkPrimary
            )
        }
        IconButton(onClick = onNext, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = EchoInkSecondary
            )
        }
    }
}

@Composable
private fun EchoCrossmixTab(
    crossfadeSeconds: Float,
    gapless: Boolean,
    replayGain: Boolean,
    activeStyle: String,
    accent: Color,
    bottomPad: Dp,
    onStyleSelect: (String) -> Unit,
    onCrossfadeChange: (Float) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onReplayGainChange: (Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(EchoSurface1)
                    .border(1.dp, EchoBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "CROSSMIX DJ ENGINE",
                    color = accent,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "EQUAL-POWER BLEND · ${String.format("%.1f", crossfadeSeconds)}S",
                    color = EchoInkPrimary,
                    fontSize = 15.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(86.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF070709))
                        .border(1.dp, EchoBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    val outPath = Path()
                    val inPath = Path()
                    val steps = 40
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val x = t * size.width
                        val (outV, inV) = DspMathEngine.equalPowerCrossfade(t)
                        val yOut = (1f - outV) * size.height
                        val yIn = (1f - inV) * size.height
                        if (i == 0) {
                            outPath.moveTo(x, yOut)
                            inPath.moveTo(x, yIn)
                        } else {
                            outPath.lineTo(x, yOut)
                            inPath.lineTo(x, yIn)
                        }
                    }
                    drawPath(outPath, color = EchoInkSecondary, style = Stroke(width = 2.dp.toPx()))
                    drawPath(inPath, color = accent, style = Stroke(width = 2.5.dp.toPx()))
                }

                Slider(
                    value = if (crossfadeSeconds.isFinite()) crossfadeSeconds.coerceIn(0f, 12f) else 0f,
                    onValueChange = onCrossfadeChange,
                    valueRange = 0f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = accent,
                        activeTrackColor = EchoInkPrimary,
                        inactiveTrackColor = EchoBorder
                    )
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CrossmixStyles) { style ->
                        val selected = style == activeStyle
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) accent else EchoSurface2)
                                .border(1.dp, if (selected) accent else EchoBorder, CircleShape)
                                .clickable { onStyleSelect(style) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = style.uppercase(),
                                color = if (selected) EchoInkPrimary else EchoInkSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                    }
                }
            }
        }

        item { EchoToggleCard("Gapless Playback", "Zero-silence album transitions", gapless, accent, onGaplessChange) }
        item { EchoToggleCard("ReplayGain Normalization", "Peak-guarded loudness leveling", replayGain, accent, onReplayGainChange) }
    }
}

@Composable
private fun EchoLibraryTab(
    likedCount: Int,
    playlistCount: Int,
    tracks: List<Track>,
    currentTrackId: String?,
    accent: Color,
    bottomPad: Dp,
    onPlayTrack: (Track, List<Track>) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                EchoStatTile("LIKED", likedCount.toString().padStart(2, '0'), accent, Modifier.weight(1f))
                EchoStatTile("PLAYLISTS", playlistCount.toString().padStart(2, '0'), EchoInkPrimary, Modifier.weight(1f))
            }
        }
        item { NothingDottedDivider() }
        itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
            val isCurrent = track.id == currentTrackId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isCurrent) accent.copy(alpha = 0.12f) else EchoSurface1)
                    .border(1.dp, if (isCurrent) accent.copy(alpha = 0.6f) else EchoBorder, RoundedCornerShape(18.dp))
                    .clickable { onPlayTrack(track, tracks) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = (idx + 1).toString().padStart(2, '0'),
                    color = if (isCurrent) accent else EchoInkMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
                ArtworkCard(track = track, modifier = Modifier.size(44.dp), shape = RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, color = EchoInkPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = EchoInkSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (isCurrent) accent else EchoInkMuted)
            }
        }
    }
}

@Composable
private fun EchoAudioLabTab(
    currentTrack: Track?,
    eqEnabled: Boolean,
    activePreset: EqPreset,
    usbConnected: Boolean,
    bitPerfectEnabled: Boolean,
    accent: Color,
    bottomPad: Dp,
    onEqEnabledChange: (Boolean) -> Unit,
    onPresetSelect: (EqPreset) -> Unit,
    onBitPerfectChange: (Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        currentTrack?.let { track ->
            item {
                val score = remember(track.id, track.codec, track.bitrateKbps, track.sampleRateHz, track.bitDepth, usbConnected, bitPerfectEnabled) {
                    AudioFidelityEngine.score(track, usbConnected, bitPerfectEnabled && usbConnected)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(EchoSurface1)
                        .border(1.dp, EchoBorder, RoundedCornerShape(24.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("SIGNAL TELEMETRY", color = accent, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                    Text("${score.totalScore}/100 · ${score.tier.label.uppercase()}", color = EchoInkPrimary, fontSize = 22.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
                    Text(score.detailLine, color = EchoInkSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }
        item { EchoToggleCard("10-Band Equalizer", "Custom tone shaping & preamp", eqEnabled, accent, onEqEnabledChange) }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EqPreset.entries) { preset ->
                    val selected = preset == activePreset
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) accent else EchoSurface2)
                            .border(1.dp, if (selected) accent else EchoBorder, CircleShape)
                            .clickable { onPresetSelect(preset) }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = preset.label.uppercase(),
                            color = if (selected) EchoInkPrimary else EchoInkSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        item {
            EchoToggleCard(
                title = "USB DAC Bit-Perfect",
                subtitle = if (usbConnected) "USB DAC detected — direct PCM active" else "Armed for external USB DAC",
                checked = bitPerfectEnabled,
                accent = accent,
                onCheckedChange = onBitPerfectChange
            )
        }
    }
}

@Composable
private fun EchoSearchTab(
    query: String,
    catalog: List<Track>,
    currentTrackId: String?,
    accent: Color,
    bottomPad: Dp,
    onQueryChange: (String) -> Unit,
    onPlayTrack: (Track) -> Unit
) {
    val results = remember(query, catalog) {
        if (query.isBlank()) catalog else FuzzySearchEngine.rankTracks(query, catalog)
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("SEARCH ECHO...", fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = EchoInkMuted) },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = EchoBorder,
                    focusedContainerColor = EchoSurface1,
                    unfocusedContainerColor = EchoSurface1,
                    focusedTextColor = EchoInkPrimary,
                    unfocusedTextColor = EchoInkPrimary
                ),
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = EchoInkSecondary) },
                modifier = Modifier.fillMaxWidth()
            )
        }
        items(results, key = { it.id }) { track ->
            val isCurrent = track.id == currentTrackId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isCurrent) accent.copy(alpha = 0.12f) else EchoSurface1)
                    .border(1.dp, if (isCurrent) accent.copy(alpha = 0.6f) else EchoBorder, RoundedCornerShape(18.dp))
                    .clickable { onPlayTrack(track) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ArtworkCard(track = track, modifier = Modifier.size(44.dp), shape = RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, color = EchoInkPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = EchoInkSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (isCurrent) accent else EchoInkMuted)
            }
        }
    }
}

@Composable
private fun EchoToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(EchoSurface1)
            .border(1.dp, EchoBorder, RoundedCornerShape(20.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = EchoInkPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = EchoInkSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = accent,
                checkedThumbColor = EchoInkPrimary,
                uncheckedTrackColor = EchoSurface2,
                uncheckedThumbColor = EchoInkSecondary
            )
        )
    }
}

@Composable
private fun EchoStatTile(
    title: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(EchoSurface1)
            .border(1.dp, EchoBorder, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Text(value, color = valueColor, fontSize = 28.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Black)
        Text(title, color = EchoInkSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.4.sp)
    }
}
