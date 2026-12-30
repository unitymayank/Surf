package com.surf.music.experiences.echo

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.activity.compose.BackHandler
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.ExperienceCapability
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.Track
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.core.rust.DspMathEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.player.NowPlayingSheet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val EchoCrimson = Color(0xFFD71921)
private val EchoObsidian = Color(0xFF050507)
private val EchoCard = Color(0xFF121318)
private val EchoBorder = Color(0x26FFFFFF)
private val EchoMuted = Color(0xFF9CA3AF)

private enum class EchoTab(val label: String) {
    HOME("Home"),
    CROSSMIX("Crossmix"),
    LIBRARY("Library"),
    AUDIO_LAB("Audio Lab")
}

private val CrossmixStyles = listOf(
    "Beat Match",
    "Smooth Fade",
    "Bass Swap",
    "Echo Out",
    "Quick Cut"
)

/**
 * Default Surf player experience modeled on Echo Music:
 * - Obsidian + Nothing-inspired dot-matrix accents & `#D71921` crimson highlights
 * - Integrated Crossmix DJ equal-power transition deck
 * - Audio Lab quick presets & USB DAC bit-perfect controls
 * - Shared single-player architecture via [ExperienceContext]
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

        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        BackHandler(enabled = isNowPlayingOpen) { isNowPlayingOpen = false }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(EchoObsidian)
        ) {
            // Subtle Nothing-style dot grid backdrop
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 28.dp.toPx()
                val cols = (size.width / step).toInt()
                val rows = (size.height / step).toInt()
                for (r in 0..rows) {
                    for (c in 0..cols) {
                        drawCircle(
                            color = Color(0x0AFFFFFF),
                            radius = 1.dp.toPx(),
                            center = Offset(c * step, r * step)
                        )
                    }
                }
                // Crimson atmospheric halo top-right
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(EchoCrimson.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.08f),
                        radius = size.width * 0.65f
                    ),
                    center = Offset(size.width * 0.9f, size.height * 0.08f),
                    radius = size.width * 0.65f
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = statusTop)
            ) {
                // Branded Echo Music header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(EchoCrimson)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "ECHO",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 3.sp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "DEFAULT",
                            color = EchoCrimson,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.5.sp,
                            modifier = Modifier
                                .border(1.dp, EchoCrimson.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = context.onOpenExperienceSettings) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Switch Player Experience",
                                tint = Color.White
                            )
                        }
                        IconButton(onClick = { selectedTabName = EchoTab.CROSSMIX.name }) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Crossmix DJ",
                                tint = if (selectedTab == EchoTab.CROSSMIX) EchoCrimson else EchoMuted
                            )
                        }
                        IconButton(onClick = { selectedTabName = EchoTab.AUDIO_LAB.name }) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Audio Lab",
                                tint = if (selectedTab == EchoTab.AUDIO_LAB) EchoCrimson else EchoMuted
                            )
                        }
                    }
                }

                // Segmented tab row
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    items(EchoTab.entries) { tab ->
                        val active = tab == selectedTab
                        FilterChip(
                            selected = active,
                            onClick = { selectedTabName = tab.name },
                            label = {
                                Text(
                                    text = tab.label.uppercase(),
                                    fontSize = 11.sp,
                                    letterSpacing = 1.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EchoCrimson,
                                selectedLabelColor = Color.White,
                                containerColor = EchoCard,
                                labelColor = EchoMuted
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = active,
                                borderColor = EchoBorder,
                                selectedBorderColor = EchoCrimson
                            )
                        )
                    }
                }

                // Main tab content
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "echo_tab_content",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    val bottomPad = navBottom + if (playbackState.currentTrack != null) 96.dp else 20.dp
                    when (tab) {
                        EchoTab.HOME -> EchoHomeTab(
                            tracks = allTracks.ifEmpty { data.demoTracks },
                            currentTrack = playbackState.currentTrack,
                            isPlaying = playbackState.isPlaying,
                            bottomPad = bottomPad,
                            onPlayTrack = { track -> player.playTrack(track, allTracks.ifEmpty { data.demoTracks }) },
                            onTogglePlay = player::togglePlayPause,
                            onOpenPlayer = { isNowPlayingOpen = true },
                            onOpenExperiencePicker = context.onOpenExperienceSettings
                        )

                        EchoTab.CROSSMIX -> EchoCrossmixTab(
                            crossfadeSeconds = settings.crossfadeSeconds,
                            gapless = settings.gaplessEnabled,
                            replayGain = settings.replayGainEnabled,
                            activeStyle = crossmixStyle,
                            bottomPad = bottomPad,
                            onStyleSelect = { crossmixStyle = it },
                            onCrossfadeChange = { sec -> context.onUpdateSettings { it.copy(crossfadeSeconds = sec) } },
                            onGaplessChange = { enabled -> context.onUpdateSettings { it.copy(gaplessEnabled = enabled) } },
                            onReplayGainChange = { enabled -> context.onUpdateSettings { it.copy(replayGainEnabled = enabled) } }
                        )

                        EchoTab.LIBRARY -> EchoLibraryTab(
                            likedCount = likedTracks.size,
                            playlistCount = playlists.size,
                            tracks = likedTracks.ifEmpty { allTracks.ifEmpty { data.demoTracks } },
                            currentTrackId = playbackState.currentTrack?.id,
                            bottomPad = bottomPad,
                            onPlayTrack = { track, queue -> player.playTrack(track, queue) }
                        )

                        EchoTab.AUDIO_LAB -> EchoAudioLabTab(
                            currentTrack = playbackState.currentTrack,
                            eqEnabled = equalizerState.enabled,
                            activePreset = equalizerState.preset,
                            usbConnected = usbDacState.isConnected,
                            bitPerfectEnabled = usbDacState.bitPerfectEnabled,
                            bottomPad = bottomPad,
                            onEqEnabledChange = player::setEqEnabled,
                            onPresetSelect = player::selectEqPreset,
                            onBitPerfectChange = player::setBitPerfectEnabled
                        )
                    }
                }
            }

            // Floating Echo Mini-Player
            AnimatedVisibility(
                visible = playbackState.currentTrack != null && !isNowPlayingOpen,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp)
                    .padding(bottom = navBottom + 10.dp)
            ) {
                playbackState.currentTrack?.let { track ->
                    EchoMiniPlayer(
                        track = track,
                        isPlaying = playbackState.isPlaying,
                        progress = if (playbackState.durationMs > 0L) {
                            (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f,
                        onOpen = { isNowPlayingOpen = true },
                        onTogglePlay = player::togglePlayPause,
                        onNext = player::skipNext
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
private fun EchoHomeTab(
    tracks: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    bottomPad: androidx.compose.ui.unit.Dp,
    onPlayTrack: (Track) -> Unit,
    onTogglePlay: () -> Unit,
    onOpenPlayer: () -> Unit,
    onOpenExperiencePicker: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero card
        item {
            val hero = currentTrack ?: tracks.firstOrNull()
            if (hero != null) {
                val score = remember(hero.id, hero.codec, hero.bitrateKbps, hero.sampleRateHz, hero.bitDepth) {
                    AudioFidelityEngine.score(hero)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1A0A0D), EchoCard)
                            )
                        )
                        .border(1.dp, EchoBorder, RoundedCornerShape(24.dp))
                        .clickable { onOpenPlayer() }
                        .padding(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ArtworkCard(
                            track = hero,
                            modifier = Modifier.size(86.dp),
                            shape = RoundedCornerShape(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isPlaying) "NOW SPINNING" else "READY TO SURF",
                                color = EchoCrimson,
                                fontSize = 10.sp,
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = hero.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = hero.artist,
                                color = EchoMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(8.dp))
                            FidelityBadge(tier = score.tier)
                        }
                        IconButton(
                            onClick = onTogglePlay,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(EchoCrimson)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Quick switch banner
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(EchoCard)
                    .border(1.dp, EchoBorder, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenExperiencePicker)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "7 Player Experiences Inside Surf",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Switch between Echo, SimpMusic, MeeTube, ReChord, Wavr, BitChord & Auris",
                        color = EchoMuted,
                        fontSize = 11.sp
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Switch experience",
                    tint = EchoCrimson
                )
            }
        }

        // Quick Picks list
        item {
            Text(
                text = "QUICK PICKS",
                color = EchoMuted,
                fontSize = 11.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Bold
            )
        }

        items(tracks, key = { it.id }) { track ->
            val isCurrent = track.id == currentTrack?.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCurrent) EchoCrimson.copy(alpha = 0.14f) else EchoCard)
                    .border(
                        width = 1.dp,
                        color = if (isCurrent) EchoCrimson.copy(alpha = 0.5f) else Color.Transparent,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onPlayTrack(track) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ArtworkCard(track = track, modifier = Modifier.size(48.dp), shape = RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = if (isCurrent) EchoCrimson else Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${track.artist} · ${track.codec} ${track.bitrateKbps}k",
                        color = EchoMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (isCurrent && isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (isCurrent) EchoCrimson else EchoMuted
                )
            }
        }
    }
}

@Composable
private fun EchoCrossmixTab(
    crossfadeSeconds: Float,
    gapless: Boolean,
    replayGain: Boolean,
    activeStyle: String,
    bottomPad: androidx.compose.ui.unit.Dp,
    onStyleSelect: (String) -> Unit,
    onCrossfadeChange: (Float) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onReplayGainChange: (Boolean) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomPad),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(EchoCard)
                    .border(1.dp, EchoBorder, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "CROSSMIX DJ ENGINE",
                    color = EchoCrimson,
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Equal-power blend: ${String.format("%.1f", crossfadeSeconds)}s",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                // Equal-power crossfade curve canvas
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(84.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0A0B0E))
                        .padding(10.dp)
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
                    drawPath(outPath, color = EchoMuted, style = Stroke(width = 2.5.dp.toPx()))
                    drawPath(inPath, color = EchoCrimson, style = Stroke(width = 2.5.dp.toPx()))
                }

                Slider(
                    value = if (crossfadeSeconds.isFinite()) crossfadeSeconds.coerceIn(0f, 12f) else 0f,
                    onValueChange = onCrossfadeChange,
                    valueRange = 0f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = EchoCrimson,
                        activeTrackColor = EchoCrimson,
                        inactiveTrackColor = Color(0xFF27272A)
                    )
                )

                Text(
                    text = "Transition Style",
                    color = EchoMuted,
                    fontSize = 12.sp
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CrossmixStyles) { style ->
                        val selected = style == activeStyle
                        FilterChip(
                            selected = selected,
                            onClick = { onStyleSelect(style) },
                            label = { Text(style, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EchoCrimson,
                                selectedLabelColor = Color.White,
                                containerColor = Color(0xFF1A1B22),
                                labelColor = EchoMuted
                            )
                        )
                    }
                }
            }
        }

        item {
            EchoToggleCard("Gapless Playback", "Zero-silence album transitions", gapless, onGaplessChange)
        }
        item {
            EchoToggleCard("ReplayGain Normalization", "Peak-guarded loudness leveling", replayGain, onReplayGainChange)
        }
    }
}

@Composable
private fun EchoLibraryTab(
    likedCount: Int,
    playlistCount: Int,
    tracks: List<Track>,
    currentTrackId: String?,
    bottomPad: androidx.compose.ui.unit.Dp,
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
                EchoStatTile(
                    title = "Liked Songs",
                    value = "$likedCount",
                    modifier = Modifier.weight(1f)
                )
                EchoStatTile(
                    title = "Playlists",
                    value = "$playlistCount",
                    modifier = Modifier.weight(1f)
                )
            }
        }
        items(tracks, key = { it.id }) { track ->
            val isCurrent = track.id == currentTrackId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isCurrent) EchoCrimson.copy(alpha = 0.14f) else EchoCard)
                    .clickable { onPlayTrack(track, tracks) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ArtworkCard(track = track, modifier = Modifier.size(46.dp), shape = RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, color = Color.White, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = EchoMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = if (isCurrent) EchoCrimson else EchoMuted)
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
    bottomPad: androidx.compose.ui.unit.Dp,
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
                        .clip(RoundedCornerShape(20.dp))
                        .background(EchoCard)
                        .border(1.dp, EchoBorder, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("SIGNAL TELEMETRY", color = EchoCrimson, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Bold)
                    Text("${score.totalScore} / 100 · ${score.tier.label}", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text(score.detailLine, color = EchoMuted, fontSize = 12.sp)
                }
            }
        }
        item {
            EchoToggleCard("10-Band Equalizer", "Custom tone shaping & preamp", eqEnabled, onEqEnabledChange)
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EqPreset.entries) { preset ->
                    FilterChip(
                        selected = preset == activePreset,
                        onClick = { onPresetSelect(preset) },
                        label = { Text(preset.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EchoCrimson,
                            selectedLabelColor = Color.White,
                            containerColor = EchoCard,
                            labelColor = EchoMuted
                        )
                    )
                }
            }
        }
        item {
            EchoToggleCard(
                title = "USB DAC Bit-Perfect",
                subtitle = if (usbConnected) "USB DAC detected — direct PCM active" else "Armed for external USB DAC",
                checked = bitPerfectEnabled,
                onCheckedChange = onBitPerfectChange
            )
        }
    }
}

@Composable
private fun EchoToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(EchoCard)
            .border(1.dp, EchoBorder, RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = EchoMuted, fontSize = 12.sp)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = EchoCrimson, checkedThumbColor = Color.White)
        )
    }
}

@Composable
private fun EchoStatTile(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(EchoCard)
            .border(1.dp, EchoBorder, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text(title, color = EchoMuted, fontSize = 12.sp)
    }
}

@Composable
private fun EchoMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    progress: Float,
    onOpen: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xF0111216),
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, EchoBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ArtworkCard(track = track, modifier = Modifier.size(44.dp), shape = RoundedCornerShape(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, color = EchoMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onTogglePlay) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = Color.White
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next",
                        tint = EchoMuted
                    )
                }
            }
            LinearProgressIndicator(
                progress = { if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = EchoCrimson,
                trackColor = Color(0x33FFFFFF)
            )
        }
    }
}
