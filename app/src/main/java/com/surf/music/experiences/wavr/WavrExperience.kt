package com.surf.music.experiences.wavr

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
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
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Obsidian black-silver-ice palette matching wavr's design tokens.
private val WavrObsidian = Color(0xFF050607)
private val WavrSlateTop = Color(0xFF16202B)
private val WavrTintDark = Color(0xFF0B1118)
private val WavrDialCard = Color(0xFF14171C).copy(alpha = 0.78f)
private val WavrDialRing = Color(0xFF1B1F26).copy(alpha = 0.84f)
private val WavrDialCenter = Color(0xFF2A3644).copy(alpha = 0.88f)
private val WavrHairline = Color(0x33C9D6E2)
private val WavrGlassEdge = Color(0xFFDCE9F4).copy(alpha = 0.22f)
private val WavrDoomWhite = Color(0xFFFEFEFC)
private val WavrSilverWhite = Color(0xFFF2F5F9)
private val WavrIce = Color(0xFF8FA5B8)
private val WavrIceBright = Color(0xFFC9D6E2)
private val WavrMuted = Color(0xFF9AA7B4)
private val WavrDotRed = Color(0xFFE60012)
private val WavrSpotifyGreen = Color(0xFF34D399)

private enum class WavrStageMode(val label: String) {
    DIAL("Dial"),
    DOT_MATRIX("Dot Matrix"),
    POSTER("Poster"),
    SIMPLE("Simple")
}

private object CurvedPosterBottomShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val bow = size.height * 0.14f
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height - bow)
            quadraticTo(size.width / 2f, size.height + bow, 0f, size.height - bow)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Clean-room wavr-inspired obsidian black-silver glass experience.
 *
 * Implements wavr's four visual themes (Dial rotary hub, Dot Matrix with red
 * playhead, curved Poster with 56-tick arc scrubber, and Simple obsidian glass),
 * a 3-band crossover waveform (<200 Hz / 200-2500 Hz / >2500 Hz), Spotify
 * Library Sync hub, and Replay/Wrapped metrics card.
 */
object WavrExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.WAVR)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data

        val playbackState by player.playbackState.collectAsState()
        val bands by player.visualizerBands.collectAsState()
        val spotify by data.spotifySyncManager.state.collectAsState()
        val stats by data.libraryRepository.listeningStats.collectAsState(initial = ListeningStats())
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)

        var stageModeName by rememberSaveable { mutableStateOf(WavrStageMode.DIAL.name) }
        val stageMode = WavrStageMode.entries.firstOrNull { it.name == stageModeName } ?: WavrStageMode.DIAL
        var showReplay by rememberSaveable { mutableStateOf(false) }

        val catalog = allTracks.ifEmpty { data.demoTracks }
        val track = playbackState.currentTrack
        val durationMs = playbackState.durationMs.coerceAtLeast(0L)
        val positionMs = playbackState.positionMs.coerceIn(0L, durationMs.coerceAtLeast(1L))
        val progress = if (durationMs > 0L) safeUnit(positionMs.toFloat() / durationMs.toFloat()) else 0f

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(WavrSlateTop, WavrObsidian, WavrTintDark)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // Header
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
                                text = "wavr",
                                color = WavrSilverWhite,
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = (-0.8).sp
                                )
                            )
                            Text(
                                text = "FEEL EVERY FREQUENCY",
                                color = WavrIce,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.sp,
                                    letterSpacing = 1.1.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "Obsidian · ${stageMode.label} · Spotify Sync",
                            color = WavrMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(
                        onClick = context.onOpenExperienceSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(WavrDialCard)
                            .border(0.75.dp, WavrGlassEdge, CircleShape)
                    ) {
                        Icon(
                            Icons.Rounded.SwapHoriz,
                            contentDescription = "Switch experience",
                            tint = WavrSilverWhite
                        )
                    }
                }

                // Player theme selector strip (Dial / Dot Matrix / Poster / Simple)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WavrStageMode.entries.forEach { mode ->
                        GlassChip(
                            label = mode.label,
                            selected = stageMode == mode,
                            onClick = { stageModeName = mode.name }
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Active player stage
                    if (track != null) {
                        item(key = "wavr_stage") {
                            AnimatedContent(
                                targetState = stageMode,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "wavrStageMode"
                            ) { mode ->
                                when (mode) {
                                    WavrStageMode.DIAL -> WavrDialStage(
                                        track = track,
                                        isPlaying = playbackState.isPlaying,
                                        isLiked = track.isLiked,
                                        shuffleEnabled = playbackState.shuffleEnabled,
                                        repeatMode = playbackState.repeatMode,
                                        positionMs = positionMs,
                                        durationMs = durationMs,
                                        progress = progress,
                                        onSeekFraction = { f -> player.seekTo((durationMs * safeUnit(f)).toLong()) },
                                        onToggleLike = player::toggleLikeCurrent,
                                        onPrevious = player::skipPrevious,
                                        onPlayPause = player::togglePlayPause,
                                        onNext = player::skipNext,
                                        onToggleShuffle = player::toggleShuffle,
                                        onCycleRepeat = player::cycleRepeatMode,
                                        onToggleReplay = { showReplay = !showReplay },
                                        onOpenMenu = context.onOpenExperienceSettings
                                    )
                                    WavrStageMode.DOT_MATRIX -> WavrDotMatrixStage(
                                        track = track,
                                        isPlaying = playbackState.isPlaying,
                                        positionMs = positionMs,
                                        durationMs = durationMs,
                                        progress = progress,
                                        onSeekFraction = { f -> player.seekTo((durationMs * safeUnit(f)).toLong()) },
                                        onPrevious = player::skipPrevious,
                                        onPlayPause = player::togglePlayPause,
                                        onNext = player::skipNext
                                    )
                                    WavrStageMode.POSTER -> WavrPosterStage(
                                        track = track,
                                        isPlaying = playbackState.isPlaying,
                                        isLiked = track.isLiked,
                                        positionMs = positionMs,
                                        durationMs = durationMs,
                                        progress = progress,
                                        onSeekFraction = { f -> player.seekTo((durationMs * safeUnit(f)).toLong()) },
                                        onToggleLike = player::toggleLikeCurrent,
                                        onPrevious = player::skipPrevious,
                                        onPlayPause = player::togglePlayPause,
                                        onNext = player::skipNext,
                                        onOpenMenu = context.onOpenExperienceSettings
                                    )
                                    WavrStageMode.SIMPLE -> WavrSimpleStage(
                                        track = track,
                                        isPlaying = playbackState.isPlaying,
                                        positionMs = positionMs,
                                        durationMs = durationMs,
                                        progress = progress,
                                        onSeekFraction = { f -> player.seekTo((durationMs * safeUnit(f)).toLong()) },
                                        onPrevious = player::skipPrevious,
                                        onPlayPause = player::togglePlayPause,
                                        onNext = player::skipNext
                                    )
                                }
                            }
                        }

                        // 3-Band Crossover Waveform (<200Hz / 200-2500Hz / >2500Hz)
                        item(key = "wavr_crossover") {
                            WavrCrossoverWaveformCard(bands = bands, isPlaying = playbackState.isPlaying)
                        }
                    }

                    // Spotify Library Sync Hub
                    item(key = "wavr_spotify_hub") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlass(RoundedCornerShape(20.dp))
                                .border(0.75.dp, WavrGlassEdge, RoundedCornerShape(20.dp))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(WavrSpotifyGreen.copy(alpha = 0.14f))
                                        .border(0.75.dp, WavrSpotifyGreen.copy(alpha = 0.45f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Sync,
                                        contentDescription = null,
                                        tint = WavrSpotifyGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        "Spotify Library Sync",
                                        color = WavrSilverWhite,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        if (spotify.isConnected) {
                                            "${spotify.totalMatchedTracks} matched · snapshot cached"
                                        } else {
                                            "CSV import & instant snapshot cache ready"
                                        },
                                        color = WavrMuted,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            GlassChip(
                                label = if (showReplay) "Hide Replay" else "Replay",
                                selected = showReplay,
                                onClick = { showReplay = !showReplay }
                            )
                        }
                    }

                    // Replay / Wrapped summary card
                    if (showReplay) {
                        item(key = "wavr_replay") {
                            WavrReplayCard(stats = stats)
                        }
                    }

                    item(key = "wavr_queue_header") {
                        Text(
                            text = "Your Library & Queue",
                            color = WavrSilverWhite,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(top = 4.dp, start = 2.dp)
                        )
                    }

                    items(catalog, key = { "wavr_${it.id}" }) { t ->
                        TrackRow(
                            track = t,
                            isCurrent = playbackState.currentTrack?.id == t.id,
                            isPlaying = playbackState.isPlaying,
                            onClick = { player.playTrack(t, catalog) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WavrDialStage(
    track: Track,
    isPlaying: Boolean,
    isLiked: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    onToggleLike: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleReplay: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(28.dp), strong = true)
            .border(0.75.dp, WavrHairline, RoundedCornerShape(28.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Large square cover with hairline border
        ArtworkCard(
            track = track,
            shape = RoundedCornerShape(24.dp),
            showGlyph = false,
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .aspectRatio(1f)
                .border(1.dp, WavrHairline, RoundedCornerShape(24.dp))
        )

        // Artist / title card with silver-ice Follow pill
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(WavrDialCard)
                .border(0.75.dp, WavrHairline, RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.artist,
                    color = WavrMuted,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    track.title,
                    color = WavrDoomWhite,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(WavrIceBright)
                    .clickable(onClick = onOpenMenu)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    "Options",
                    color = WavrObsidian,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Thin seek bar + timestamps
        WavrThinScrubber(
            progress = progress,
            positionMs = positionMs,
            durationMs = durationMs,
            accentColor = WavrIceBright,
            onSeekFraction = onSeekFraction
        )

        // Iconic 216dp radial-gradient circular control dial flanked by side buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                DialRoundGlyph(Icons.Rounded.MoreHoriz, "More", false, onOpenMenu)
                DialRoundGlyph(
                    icon = Icons.Rounded.Repeat,
                    label = "Repeat ${repeatMode.name}",
                    active = repeatMode != RepeatMode.OFF,
                    onClick = onCycleRepeat
                )
            }

            Box(
                modifier = Modifier
                    .size(196.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(listOf(WavrDialCenter, WavrDialRing))
                    )
                    .border(1.dp, WavrHairline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onToggleLike, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Like",
                            tint = if (isLiked) WavrIceBright else WavrSilverWhite,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous",
                                tint = WavrDoomWhite,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(WavrDoomWhite)
                                .clickable(onClick = onPlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = WavrObsidian,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Rounded.SkipNext,
                                contentDescription = "Next",
                                tint = WavrDoomWhite,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                    IconButton(onClick = onToggleReplay, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.AutoGraph,
                            contentDescription = "Replay stats",
                            tint = WavrMuted,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                DialRoundGlyph(
                    icon = Icons.Rounded.Shuffle,
                    label = "Shuffle",
                    active = shuffleEnabled,
                    onClick = onToggleShuffle
                )
                DialRoundGlyph(Icons.Rounded.GraphicEq, "Replay", false, onToggleReplay)
            }
        }
    }
}

@Composable
private fun WavrDotMatrixStage(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF0A0A0C))
            .border(0.75.dp, WavrHairline, RoundedCornerShape(28.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Artwork framed with a fine dot-matrix halftone overlay
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, Color(0xFF2C2C2E), RoundedCornerShape(20.dp))
        ) {
            ArtworkCard(
                track = track,
                shape = RoundedCornerShape(20.dp),
                showGlyph = false,
                modifier = Modifier.fillMaxSize()
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cols = 28
                val step = size.width / cols
                for (r in 0 until cols) {
                    for (c in 0 until cols) {
                        val cx = c * step + step / 2f
                        val cy = r * step + step / 2f
                        drawCircle(
                            color = Color.Black.copy(alpha = 0.28f),
                            radius = step * 0.19f,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Text(
                text = track.title,
                color = WavrDoomWhite,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = Color(0xFF8E8E93),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Dotted progress waveform with DotRed (#E60012) playhead
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (size.width > 0) onSeekFraction(offset.x / size.width.toFloat())
                    }
                }
        ) {
            val dots = 34
            val step = size.width / dots
            val headIdx = (progress * dots).toInt().coerceIn(0, dots - 1)
            for (i in 0 until dots) {
                val x = i * step + step / 2f
                val isHead = i == headIdx
                val filled = i <= headIdx
                val waveScale = 0.55f + 0.45f * sin(i * 0.65).toFloat().let { kotlin.math.abs(it) }
                val barH = if (isHead) size.height * 0.92f else size.height * 0.68f * waveScale
                drawLine(
                    color = when {
                        isHead -> WavrDotRed
                        filled -> WavrDoomWhite
                        else -> Color(0xFF3A3A3C)
                    },
                    start = Offset(x, size.height / 2f - barH / 2f),
                    end = Offset(x, size.height / 2f + barH / 2f),
                    strokeWidth = if (isHead) 4.dp.toPx() else 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDurationMs(positionMs), color = Color(0xFF8E8E93), style = MaterialTheme.typography.labelSmall.tabular())
            Text("DOT MATRIX", color = WavrDotRed, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp))
            Text(formatDurationMs(durationMs), color = Color(0xFF8E8E93), style = MaterialTheme.typography.labelSmall.tabular())
        }

        // Large rounded transport blocks
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DotTransportBlock(Icons.Rounded.SkipPrevious, "Previous", Color(0xFF1C1C1E), WavrDoomWhite, onPrevious, Modifier.weight(1f))
            DotTransportBlock(
                if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                "Play/Pause",
                WavrDotRed,
                WavrDoomWhite,
                onPlayPause,
                Modifier.weight(1.4f)
            )
            DotTransportBlock(Icons.Rounded.SkipNext, "Next", Color(0xFF1C1C1E), WavrDoomWhite, onNext, Modifier.weight(1f))
        }
    }
}

@Composable
private fun WavrPosterStage(
    track: Track,
    isPlaying: Boolean,
    isLiked: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    onToggleLike: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(380.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color.Black)
            .border(0.75.dp, WavrHairline, RoundedCornerShape(28.dp))
    ) {
        // Curved bottom-edge full-bleed poster artwork
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp)
                .clip(CurvedPosterBottomShape)
        ) {
            ArtworkCard(
                track = track,
                shape = RoundedCornerShape(0.dp),
                showGlyph = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f))
                        )
                    )
            )
        }

        // 56-tick arc progress indicator riding the curved bottom rim
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(256.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (size.width > 0 && offset.y >= size.height * 0.65f) {
                            onSeekFraction(offset.x / size.width.toFloat())
                        }
                    }
                }
        ) {
            val ticks = 56
            val bow = size.height * 0.14f
            val rimY = size.height - bow
            for (i in 0 until ticks) {
                val t = i.toFloat() / (ticks - 1)
                val angle = PI * (1.0 - t)
                val x = (size.width / 2f) + (size.width / 2f - 8.dp.toPx()) * cos(angle).toFloat()
                val y = rimY + sin(angle).toFloat() * bow * 0.92f
                val lit = t <= progress
                val len = if (lit) 12.dp.toPx() else 7.dp.toPx()
                drawLine(
                    color = if (lit) WavrDoomWhite else WavrDoomWhite.copy(alpha = 0.30f),
                    start = Offset(x, y - len / 2f),
                    end = Offset(x, y + len / 2f),
                    strokeWidth = 2.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // Right-hand vertical circular control rail
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            DialRoundGlyph(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = "Like",
                active = isLiked,
                onClick = onToggleLike
            )
            DialRoundGlyph(Icons.Rounded.MoreHoriz, "More", false, onOpenMenu)
            DialRoundGlyph(
                icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                label = "Play/Pause",
                active = true,
                onClick = onPlayPause
            )
        }

        // Bottom editorial title + transport
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                track.title,
                color = WavrDoomWhite,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    track.artist,
                    color = WavrMuted,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "${formatDurationMs(positionMs)} / ${formatDurationMs(durationMs)}",
                    color = WavrIceBright,
                    style = MaterialTheme.typography.labelSmall.tabular()
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = WavrSilverWhite)
                }
                IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = WavrSilverWhite)
                }
            }
        }
    }
}

@Composable
private fun WavrSimpleStage(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(26.dp))
            .border(0.75.dp, WavrGlassEdge, RoundedCornerShape(26.dp))
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ArtworkCard(
            track = track,
            shape = RoundedCornerShape(20.dp),
            showGlyph = false,
            modifier = Modifier.size(164.dp)
        )
        Text(
            track.title,
            color = WavrDoomWhite,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            track.artist,
            color = WavrMuted,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        WavrThinScrubber(
            progress = progress,
            positionMs = positionMs,
            durationMs = durationMs,
            accentColor = WavrSilverWhite,
            onSeekFraction = onSeekFraction
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = WavrSilverWhite)
            }
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(WavrSilverWhite)
                    .clickable(onClick = onPlayPause),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = WavrObsidian,
                    modifier = Modifier.size(30.dp)
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = WavrSilverWhite)
            }
        }
    }
}

@Composable
private fun WavrThinScrubber(
    progress: Float,
    positionMs: Long,
    durationMs: Long,
    accentColor: Color,
    onSeekFraction: (Float) -> Unit
) {
    val safeProg = safeUnit(progress)
    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (size.width > 0) onSeekFraction(offset.x / size.width.toFloat())
                    }
                }
        ) {
            val y = size.height / 2f
            drawLine(
                color = Color(0xFF283444),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = accentColor,
                start = Offset(0f, y),
                end = Offset(size.width * safeProg, y),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = accentColor,
                radius = 5.5.dp.toPx(),
                center = Offset(size.width * safeProg, y)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDurationMs(positionMs), color = WavrMuted, style = MaterialTheme.typography.labelSmall.tabular())
            Text(formatDurationMs(durationMs), color = WavrMuted, style = MaterialTheme.typography.labelSmall.tabular())
        }
    }
}

@Composable
private fun WavrCrossoverWaveformCard(bands: FloatArray, isPlaying: Boolean) {
    val low = bandAverage(bands, 0, 8, if (isPlaying) 0.25f else 0.12f)
    val mid = bandAverage(bands, 8, 20, if (isPlaying) 0.25f else 0.12f)
    val high = bandAverage(bands, 20, 32, if (isPlaying) 0.20f else 0.10f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(RoundedCornerShape(20.dp))
            .border(0.75.dp, WavrGlassEdge, RoundedCornerShape(20.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "3-Band Crossover Waveform",
                color = WavrSilverWhite,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                if (isPlaying) "LIVE" else "PAUSED",
                color = if (isPlaying) WavrIceBright else WavrMuted,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CrossoverMeter("<200 Hz Bass", low, WavrIce, Modifier.weight(1f))
            CrossoverMeter("200–2.5 kHz Mid", mid, WavrIceBright, Modifier.weight(1f))
            CrossoverMeter(">2.5 kHz High", high, WavrSilverWhite, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CrossoverMeter(label: String, value: Float, color: Color, modifier: Modifier = Modifier) {
    val safeVal = safeUnit(value)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
        ) {
            drawRect(Color(0xFF18222E), size = size)
            drawRect(color, topLeft = Offset.Zero, size = Size(size.width * safeVal, size.height))
        }
        Text(
            label,
            color = WavrMuted,
            style = MaterialTheme.typography.labelSmall.tabular(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun WavrReplayCard(stats: ListeningStats) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(listOf(Color(0xFF141D28), Color(0xFF0A0F16)))
            )
            .border(0.75.dp, WavrHairline, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Rounded.AutoGraph, contentDescription = null, tint = WavrIceBright)
            Text(
                "wavr Replay · ${formatDurationMs(stats.totalListeningTimeMs)}",
                color = WavrDoomWhite,
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.SemiBold
            )
        }
        Text(
            "${stats.totalTracksPlayed} plays · Avg Fidelity ${stats.averageFidelityScore}/100 · ${stats.hiResPercentage.toInt()}% Hi-Res",
            color = WavrMuted,
            style = MaterialTheme.typography.bodySmall.tabular()
        )
        val topArtist = stats.topArtists.firstOrNull()?.artist
        val topTrack = stats.topTracks.firstOrNull()?.title
        if (topArtist != null || topTrack != null) {
            Text(
                buildString {
                    if (topArtist != null) append("Top artist: $topArtist")
                    if (topArtist != null && topTrack != null) append(" · ")
                    if (topTrack != null) append("Top track: $topTrack")
                },
                color = WavrIceBright,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DialRoundGlyph(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) WavrIceBright else WavrDialCard)
            .border(0.75.dp, if (active) WavrIceBright else WavrHairline, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) WavrObsidian else WavrDoomWhite,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun DotTransportBlock(
    icon: ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(containerColor)
            .border(0.75.dp, Color(0xFF2C2C2E), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(26.dp))
    }
}

private fun safeUnit(value: Float): Float =
    if (value.isFinite()) value.coerceIn(0f, 1f) else 0f

private fun bandAverage(bands: FloatArray, start: Int, endExclusive: Int, fallback: Float): Float {
    if (bands.isEmpty() || start >= bands.size) return fallback
    val hi = endExclusive.coerceAtMost(bands.size)
    if (hi <= start) return fallback
    var sum = 0f
    var count = 0
    for (i in start until hi) {
        val v = bands[i]
        if (v.isFinite()) {
            sum += v
            count++
        }
    }
    return if (count > 0) safeUnit(sum / count).coerceAtLeast(0.08f) else fallback
}
