package com.surf.music.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.PlaybackState
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.theme.LocalAppSettings
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tvFocusHighlight
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Persistent floating Liquid Glass mini-player with single axis-locked gesture handler:
 * - swipe left/right to skip next/previous (dp threshold + velocity flick + spring snap-back)
 * - drag up / tap to expand to full Now Playing sheet
 * - live progress hairline along the bottom rim
 */
@Composable
fun FloatingMiniPlayer(
    playbackState: PlaybackState,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val colors = LocalSurfColors.current
    val settings = LocalAppSettings.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    val shape = RoundedCornerShape(22.dp)

    val skipThresholdPx = remember(density) { with(density) { 84.dp.toPx() } }
    val expandThresholdPx = remember(density) { with(density) { 48.dp.toPx() } }
    val velocityThresholdPx = remember(density) { with(density) { 650.dp.toPx() } }
    val maxDragXPx = remember(density) { with(density) { 140.dp.toPx() } }
    val maxDragYPx = remember(density) { with(density) { 96.dp.toPx() } }

    val progress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
            .pointerInput(skipThresholdPx, expandThresholdPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val tracker = VelocityTracker()
                    var lockedAxis = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
                    var totalDx = 0f
                    var totalDy = 0f

                    drag(down.id) { change ->
                        val delta = change.positionChange()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        totalDx += delta.x
                        totalDy += delta.y

                        if (lockedAxis == 0 && (abs(totalDx) > 10f || abs(totalDy) > 10f)) {
                            lockedAxis = if (abs(totalDx) >= abs(totalDy)) 1 else 2
                        }

                        when (lockedAxis) {
                            1 -> {
                                change.consume()
                                scope.launch {
                                    offsetX.snapTo(totalDx.coerceIn(-maxDragXPx, maxDragXPx))
                                }
                            }
                            2 -> {
                                if (totalDy < 0f) {
                                    change.consume()
                                    scope.launch {
                                        offsetY.snapTo(totalDy.coerceIn(-maxDragYPx, 0f))
                                    }
                                }
                            }
                        }
                    }

                    val velocity = tracker.calculateVelocity()
                    scope.launch {
                        when (lockedAxis) {
                            1 -> {
                                if (offsetX.value < -skipThresholdPx || velocity.x < -velocityThresholdPx) {
                                    onSkipNext()
                                } else if (offsetX.value > skipThresholdPx || velocity.x > velocityThresholdPx) {
                                    onSkipPrevious()
                                }
                            }
                            2 -> {
                                if (offsetY.value < -expandThresholdPx || velocity.y < -velocityThresholdPx) {
                                    onExpand()
                                }
                            }
                        }
                        launch { offsetX.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 420f)) }
                        launch { offsetY.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 440f)) }
                    }
                }
            }
            .liquidGlass(shape = shape, strong = true)
            .tvFocusHighlight(shape)
            .clickable(onClick = onExpand)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArtworkCard(
                    track = track,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(44.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (settings.showFidelityBadge && playbackState.audioFidelity != null) {
                            FidelityBadge(
                                tier = playbackState.audioFidelity!!.tier,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                        }
                        Text(
                            text = track.artist,
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                ) {
                    if (playbackState.isBuffering) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Play",
                            tint = colors.accent
                        )
                    }
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = colors.textPrimary
                    )
                }
            }
            // Live progress hairline or buffering bar
            if (playbackState.isBuffering) {
                androidx.compose.material3.LinearProgressIndicator(
                    color = colors.accent,
                    trackColor = colors.glassBorder.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(colors.glassBorder.copy(alpha = 0.35f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(2.5.dp)
                            .background(colors.accent)
                    )
                }
            }
        }
    }
}
