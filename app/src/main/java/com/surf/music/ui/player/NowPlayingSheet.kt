package com.surf.music.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.AudioOutputDevice
import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.LyricsStyle
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.RepeatMode as SurfRepeatMode
import com.surf.music.core.model.ReturnYouTubeDislikeInfo
import com.surf.music.core.model.SkinType
import com.surf.music.core.model.SponsorBlockSegment
import com.surf.music.core.model.Track
import com.surf.music.core.model.UsbDacState
import com.surf.music.core.model.VideoQuality
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.FrequencyVisualizer
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.WavySeekBar
import com.surf.music.ui.components.formatCompactCount
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.lyrics.SyncedLyricsPanel
import com.surf.music.ui.theme.LocalArtworkPalette
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.MeshGradientBackground
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class VinylFinish(val label: String, val outer: Color, val mid: Color, val inner: Color) {
    OBSIDIAN("Obsidian", Color(0xFF0A0B0E), Color(0xFF1D2028), Color(0xFF111318)),
    MIDNIGHT_BLUE("Cobalt", Color(0xFF0B162C), Color(0xFF1D3A6E), Color(0xFF0F2142)),
    CRIMSON("Crimson", Color(0xFF2B0A10), Color(0xFF6B1A2A), Color(0xFF3E0F18)),
    AMBER_GOLD("Amber", Color(0xFF2A1C07), Color(0xFF704A0E), Color(0xFF422C09)),
    ICE_CLEAR("Ice", Color(0xFF16222E), Color(0xFF33526C), Color(0xFF203546)),
    EMERALD("Emerald", Color(0xFF07231A), Color(0xFF115E45), Color(0xFF0B3A2B))
}

@Composable
fun NowPlayingSheet(
    playbackState: PlaybackState,
    lyrics: LyricsDocument,
    sponsorSegments: List<SponsorBlockSegment>,
    voteInfo: ReturnYouTubeDislikeInfo?,
    visualizerBands: FloatArray,
    settings: AppSettings,
    outputDevices: List<AudioOutputDevice>,
    usbDacState: UsbDacState,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onSelectSkin: (SkinType) -> Unit,
    onSelectLyricsStyle: (LyricsStyle) -> Unit,
    onToggleTranslation: () -> Unit,
    onRefreshLyrics: () -> Unit,
    onToggleVideoMode: (Boolean) -> Unit,
    onSelectVideoQuality: (VideoQuality) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSetSleepMinutes: (Int) -> Unit,
    onSetSleepEndOfTrack: () -> Unit,
    onCancelSleep: () -> Unit,
    onToggleBitPerfect: (Boolean) -> Unit,
    onPlayQueueTrack: (Track) -> Unit,
    onRemoveFromQueue: (String) -> Unit,
    modifier: Modifier = Modifier,
    activePlayer: Player? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null
) {
    val track = playbackState.currentTrack ?: return
    val colors = LocalSurfColors.current
    val palette = LocalArtworkPalette.current
    val scope = rememberCoroutineScope()
    val dismissOffsetY = remember { Animatable(0f) }

    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var showOutput by rememberSaveable { mutableStateOf(false) }
    var showFidelity by rememberSaveable { mutableStateOf(false) }
    var showSpeed by rememberSaveable { mutableStateOf(false) }
    var showSleep by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = showLyrics) {
        showLyrics = false
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 140.dp.toPx() } }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        dismissOffsetY.snapTo(0f)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .offset { IntOffset(0, dismissOffsetY.value.roundToInt()) }
            .pointerInput(showLyrics, dismissThresholdPx) {
                if (!showLyrics) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (dismissOffsetY.value > dismissThresholdPx) {
                                    onDismiss()
                                }
                                dismissOffsetY.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 360f))
                            }
                        },
                        onDragCancel = {
                            scope.launch { dismissOffsetY.animateTo(0f, spring()) }
                        },
                        onVerticalDrag = { _, drag ->
                            if (drag > 0 || dismissOffsetY.value > 0f) {
                                scope.launch { dismissOffsetY.snapTo((dismissOffsetY.value + drag).coerceAtLeast(0f)) }
                            }
                        }
                    )
                }
            }
    ) {
        MeshGradientBackground(palette = palette, intensity = 0.85f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            // Header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Minimize player",
                        tint = colors.textPrimary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (showLyrics) "LYRICS" else settings.skinType.label.uppercase(),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                    playbackState.audioFidelity?.let { fidelity ->
                        FidelityBadge(
                            tier = fidelity.tier,
                            label = "${fidelity.tier.badgeText} · ${fidelity.totalScore}",
                            onClick = { showFidelity = true }
                        )
                    }
                }
                IconButton(onClick = { showQueue = true }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                        contentDescription = "Open queue",
                        tint = colors.textPrimary
                    )
                }
            }

            // Skin switcher strip with smooth collapse when lyrics are open
            androidx.compose.animation.AnimatedVisibility(visible = !showLyrics) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkinType.entries.forEach { skin ->
                        GlassChip(
                            label = skin.label,
                            selected = settings.skinType == skin,
                            onClick = {
                                onSelectSkin(skin)
                                onToggleVideoMode(skin == SkinType.VIDEO_MODE)
                            }
                        )
                    }
                }
            }

            // SponsorBlock skip toast
            playbackState.sponsorBlockSkipNotice?.let { notice ->
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 4.dp)
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(notice, color = colors.accent, style = MaterialTheme.typography.labelSmall)
                }
            }

            // Main Stage: Lyrics OR Active Skin
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = showLyrics to settings.skinType,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "nowPlayingStage"
                ) { (lyricsOpen, skin) ->
                    if (lyricsOpen) {
                        SyncedLyricsPanel(
                            lyrics = lyrics,
                            track = track,
                            positionMs = playbackState.positionMs,
                            style = settings.lyricsStyle,
                            showTranslation = settings.showTranslations,
                            showRomanization = settings.showRomanization,
                            onSelectStyle = onSelectLyricsStyle,
                            onToggleTranslation = onToggleTranslation,
                            onSeekTo = onSeekTo,
                            onRefresh = onRefreshLyrics
                        )
                    } else {
                        when (skin) {
                            SkinType.LIQUID_GLASS -> LiquidGlassSkinStage(track, playbackState.isPlaying, visualizerBands, settings)
                            SkinType.BITCHORD -> BitChordSkinStage(track, playbackState.isPlaying)
                            SkinType.VINYL -> VinylSkinStage(track, playbackState.isPlaying, playbackState.positionMs, playbackState.durationMs)
                            SkinType.POSTER -> PosterSkinStage(track, visualizerBands, settings)
                            SkinType.VIDEO_MODE -> VideoModeSkinStage(
                                track = track,
                                playbackState = playbackState,
                                sponsorSegments = sponsorSegments,
                                voteInfo = voteInfo,
                                activePlayer = activePlayer,
                                onToggleVideoMode = onToggleVideoMode,
                                onSelectQuality = onSelectVideoQuality
                            )
                            SkinType.MINIMALIST -> MinimalistSkinStage(track)
                        }
                    }
                }
            }

            // Track meta + like + scrubber + transport controls
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOfNotNull(track.artist, track.album).joinToString(" · "),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onToggleLike) {
                        Icon(
                            imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = if (track.isLiked) "Unlike" else "Like",
                            tint = if (track.isLiked) colors.danger else colors.textPrimary
                        )
                    }
                }

                // Animated Wavy Scrubber with buffered progress & SponsorBlock markers
                val progress = if (playbackState.durationMs > 0L) {
                    (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val bufferedProgress = if (playbackState.durationMs > 0L) {
                    (playbackState.bufferedPositionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column {
                    WavySeekBar(
                        progress = progress,
                        bufferedProgress = bufferedProgress,
                        isPlaying = playbackState.isPlaying,
                        durationMs = playbackState.durationMs,
                        sponsorSegments = sponsorSegments,
                        activeColor = colors.accent,
                        inactiveColor = colors.glassBorder.copy(alpha = 0.35f),
                        bufferedColor = colors.glassHighlight.copy(alpha = 0.4f),
                        sponsorColor = colors.warning.copy(alpha = 0.85f),
                        onSeekToFraction = { frac -> onSeekTo((frac * playbackState.durationMs).toLong()) }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(playbackState.positionMs),
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall.tabular()
                        )
                        Text(
                            text = "-${formatDurationMs((playbackState.durationMs - playbackState.positionMs).coerceAtLeast(0L))}",
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.labelSmall.tabular()
                        )
                    }
                }

                // Transport buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playbackState.shuffleEnabled) colors.accent else colors.textSecondary
                        )
                    }
                    IconButton(onClick = onSkipPrevious, modifier = Modifier.size(52.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable(onClick = onTogglePlayPause),
                        contentAlignment = Alignment.Center
                    ) {
                        if (playbackState.isBuffering) {
                            CircularProgressIndicator(
                                color = if (colors.isDark) Color(0xFF041016) else Color.White,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            AnimatedContent(
                                targetState = playbackState.isPlaying,
                                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                                label = "playPauseIcon"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = if (colors.isDark) Color(0xFF041016) else Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onSkipNext, modifier = Modifier.size(52.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    IconButton(onClick = onCycleRepeat, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (playbackState.repeatMode == SurfRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            contentDescription = "Repeat mode",
                            tint = if (playbackState.repeatMode != SurfRepeatMode.OFF) colors.accent else colors.textSecondary
                        )
                    }
                }

                // Bottom action strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(18.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { showLyrics = !showLyrics }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.Lyrics,
                            contentDescription = "Lyrics",
                            tint = if (showLyrics) colors.accent else colors.textSecondary
                        )
                    }
                    if (onAddToPlaylist != null) {
                        IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add to playlist", tint = colors.textSecondary)
                        }
                    }
                    if (onDownload != null) {
                        IconButton(onClick = onDownload, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Download, contentDescription = "Download", tint = if (track.isDownloaded) colors.success else colors.textSecondary)
                        }
                    }
                    if (onStartRadio != null) {
                        IconButton(onClick = onStartRadio, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Radio, contentDescription = "Start radio", tint = colors.textSecondary)
                        }
                    }
                    IconButton(onClick = { showOutput = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.Headphones,
                            contentDescription = "Audio output",
                            tint = if (usbDacState.bitPerfectActive) colors.warning else colors.textSecondary
                        )
                    }
                    IconButton(onClick = { showSpeed = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = "Speed & Pitch",
                            tint = if (playbackState.playbackSpeed != 1f || playbackState.playbackPitch != 1f) colors.accent else colors.textSecondary
                        )
                    }
                    IconButton(onClick = { showSleep = true }, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            contentDescription = "Sleep timer",
                            tint = if (playbackState.sleepTimerRemainingMs != null || playbackState.sleepTimerEndOfTrack) colors.accent else colors.textSecondary
                        )
                    }
                }
            }
        }
    }

    if (showQueue) {
        QueueBottomSheet(
            playbackState = playbackState,
            onPlayTrack = { onPlayQueueTrack(it); showQueue = false },
            onRemove = onRemoveFromQueue,
            onDismiss = { showQueue = false }
        )
    }
    if (showOutput) {
        OutputDeviceSheet(
            devices = outputDevices,
            usbDacState = usbDacState,
            onToggleBitPerfect = onToggleBitPerfect,
            onDismiss = { showOutput = false }
        )
    }
    if (showFidelity && playbackState.audioFidelity != null) {
        AudioFidelityDialog(score = playbackState.audioFidelity!!, onDismiss = { showFidelity = false })
    }
    if (showSpeed) {
        SpeedPitchSheet(
            speed = playbackState.playbackSpeed,
            pitch = playbackState.playbackPitch,
            onSpeedChange = onSpeedChange,
            onPitchChange = onPitchChange,
            onDismiss = { showSpeed = false }
        )
    }
    if (showSleep) {
        SleepTimerSheet(
            remainingMs = playbackState.sleepTimerRemainingMs,
            endOfTrack = playbackState.sleepTimerEndOfTrack,
            onSelectMinutes = onSetSleepMinutes,
            onSelectEndOfTrack = onSetSleepEndOfTrack,
            onCancel = onCancelSleep,
            onDismiss = { showSleep = false }
        )
    }
}

@Composable
private fun LiquidGlassSkinStage(
    track: Track,
    isPlaying: Boolean,
    visualizerBands: FloatArray,
    settings: AppSettings
) {
    val palette = LocalArtworkPalette.current
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.92f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 260f),
        label = "artScale"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .aspectRatio(1f)
                .scale(scale)
                .liquidGlass(RoundedCornerShape(30.dp), strong = true)
                .padding(10.dp)
        ) {
            ArtworkCard(
                track = track,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(42.dp)
        ) {
            FrequencyVisualizer(
                bands = visualizerBands,
                style = settings.visualizerStyle,
                primaryColor = palette.primary,
                secondaryColor = palette.tertiary
            )
        }
    }
}

@Composable
private fun BitChordSkinStage(track: Track, isPlaying: Boolean) {
    val scale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.90f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 280f),
        label = "bitchordScale"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth(0.86f)
            .aspectRatio(1f)
            .scale(scale)
    ) {
        ArtworkCard(
            track = track,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxSize()
        )
    }
}

/**
 * ReChord / Mochy-inspired spinning vinyl turntable with grooves, smooth frame-delta spin
 * that holds cleanly on pause, and polar law-of-cosines tonearm tracking outer groove -> label rim.
 */
@Composable
private fun VinylSkinStage(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long
) {
    val palette = LocalArtworkPalette.current
    var vinylAngleDeg by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var finish by rememberSaveable { mutableStateOf(VinylFinish.OBSIDIAN) }

    androidx.compose.runtime.LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { frameNs ->
                if (lastFrameNs != 0L) {
                    val dtSec = (frameNs - lastFrameNs) / 1_000_000_000f
                    vinylAngleDeg = (vinylAngleDeg + dtSec * 28f) % 360f
                }
                lastFrameNs = frameNs
            }
        }
    }

    val progress = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
    // Target needle radius fraction relative to disc radius: 0.90 (outer groove) -> 0.43 (outside label rim)
    val needleRadiusFrac = if (isPlaying) 0.90f - progress * 0.47f else 1.08f
    val animNeedleRadiusFrac by animateFloatAsState(
        targetValue = needleRadiusFrac,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = 120f),
        label = "tonearmRadius"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            // Spinning record
            Box(
                modifier = Modifier
                    .fillMaxSize(0.86f)
                    .rotate(vinylAngleDeg),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(finish.inner, finish.outer, finish.mid, finish.outer)
                        ),
                        radius = r
                    )
                    for (i in 1..14) {
                        val gr = r * (0.40f + i * 0.040f)
                        drawCircle(
                            color = Color.White.copy(alpha = if (i % 3 == 0) 0.12f else 0.05f),
                            radius = gr,
                            style = Stroke(width = 1.2f)
                        )
                    }
                }
                ArtworkCard(
                    track = track,
                    shape = CircleShape,
                    showGlyph = false,
                    modifier = Modifier
                        .fillMaxSize(0.36f)
                        .border(2.dp, palette.primary.copy(alpha = 0.7f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0C10))
                        .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                )
            }

            // Polar law-of-cosines tonearm overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val discRadius = (size.minDimension * 0.86f) / 2f
                val pivot = Offset(size.width * 0.88f, size.height * 0.14f)
                val dx = pivot.x - center.x
                val dy = pivot.y - center.y
                val distPivotToCenter = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                val armLen = distPivotToCenter * 0.90f
                val targetR = (discRadius * animNeedleRadiusFrac).coerceAtLeast(discRadius * 0.41f)

                val cosAngle = ((distPivotToCenter * distPivotToCenter + armLen * armLen - targetR * targetR) /
                    (2f * distPivotToCenter * armLen)).coerceIn(-1f, 1f)
                val anglePivotToCenter = kotlin.math.atan2(center.y - pivot.y, center.x - pivot.x)
                val armAngle = anglePivotToCenter - kotlin.math.acos(cosAngle.toDouble()).toFloat()

                val head = Offset(
                    pivot.x + kotlin.math.cos(armAngle.toDouble()).toFloat() * armLen,
                    pivot.y + kotlin.math.sin(armAngle.toDouble()).toFloat() * armLen
                )
                drawLine(
                    color = Color(0xFFD1D5DB),
                    start = pivot,
                    end = head,
                    strokeWidth = 7f,
                    cap = StrokeCap.Round
                )
                drawCircle(color = Color(0xFF9CA3AF), radius = 16f, center = pivot)
                drawCircle(color = Color(0xFF1F2937), radius = 7f, center = pivot)
                drawCircle(color = palette.primary, radius = 9f, center = head)
            }
        }

        // Selectable vinyl finish chips (ReChord style)
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            VinylFinish.entries.forEach { entry ->
                GlassChip(
                    label = entry.label,
                    selected = finish == entry,
                    onClick = { finish = entry }
                )
            }
        }
    }
}

@Composable
private fun PosterSkinStage(
    track: Track,
    visualizerBands: FloatArray,
    settings: AppSettings
) {
    val colors = LocalSurfColors.current
    val palette = LocalArtworkPalette.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .liquidGlass(RoundedCornerShape(30.dp), strong = true)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = (track.genre ?: "HI-RES SESSION").uppercase(),
                color = colors.accent,
                style = MaterialTheme.typography.labelMedium
            )
            Text(
                text = track.title.uppercase(),
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Black,
                    lineHeight = 36.sp
                ),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                color = colors.textSecondary,
                style = MaterialTheme.typography.titleLarge
            )
            ArtworkCard(
                track = track,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.size(132.dp)
            )
            Box(modifier = Modifier.fillMaxWidth().height(34.dp)) {
                FrequencyVisualizer(
                    bands = visualizerBands,
                    style = settings.visualizerStyle,
                    primaryColor = palette.primary,
                    secondaryColor = palette.secondary
                )
            }
        }
    }
}

@Composable
private fun VideoModeSkinStage(
    track: Track,
    playbackState: PlaybackState,
    sponsorSegments: List<SponsorBlockSegment>,
    voteInfo: ReturnYouTubeDislikeInfo?,
    activePlayer: Player? = null,
    onToggleVideoMode: (Boolean) -> Unit,
    onSelectQuality: (VideoQuality) -> Unit
) {
    val colors = LocalSurfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Dual Audio / Video switcher
        Row(
            modifier = Modifier
                .liquidGlass(CircleShape)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlassChip(label = "Audio", selected = !playbackState.isVideoMode, onClick = { onToggleVideoMode(false) })
            GlassChip(label = "Video 4K", selected = playbackState.isVideoMode, onClick = { onToggleVideoMode(true) })
        }

        // Video viewport: live Media3 PlayerView when available, graceful artwork preview otherwise
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (activePlayer != null && playbackState.isVideoMode) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            player = activePlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== activePlayer) view.player = activePlayer
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                ArtworkCard(track = track, shape = RoundedCornerShape(20.dp), showGlyph = false, modifier = Modifier.fillMaxSize())
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Videocam, contentDescription = null, tint = Color.White, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${playbackState.activeVideoQuality.label} · ${if (track.hasVideo) "Stream Ready" else "Audio Visual"}",
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        // 4K quality picker
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(VideoQuality.AUTO, VideoQuality.P720, VideoQuality.P1080, VideoQuality.P1440, VideoQuality.P2160).forEach { q ->
                GlassChip(
                    label = q.label,
                    selected = playbackState.activeVideoQuality == q,
                    onClick = { onSelectQuality(q) }
                )
            }
        }

        // ReturnYouTubeDislike & SponsorBlock summary
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (voteInfo != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.ThumbUp, contentDescription = "Likes", tint = colors.success, modifier = Modifier.size(16.dp))
                        Text(formatCompactCount(voteInfo.likes), color = colors.textSecondary, style = MaterialTheme.typography.labelSmall.tabular())
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Rounded.ThumbDown, contentDescription = "Dislikes", tint = colors.danger, modifier = Modifier.size(16.dp))
                        Text(formatCompactCount(voteInfo.dislikes), color = colors.textSecondary, style = MaterialTheme.typography.labelSmall.tabular())
                    }
                }
            } else {
                Spacer(Modifier.width(1.dp))
            }
            Text(
                text = if (sponsorSegments.isEmpty()) "SponsorBlock active" else "${sponsorSegments.size} segments skipped",
                color = colors.accent,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun MinimalistSkinStage(track: Track) {
    val colors = LocalSurfColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.padding(32.dp)
    ) {
        ArtworkCard(
            track = track,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.size(200.dp)
        )
        Text(
            text = track.codec,
            color = colors.textTertiary,
            style = MaterialTheme.typography.labelSmall
        )
    }
}
