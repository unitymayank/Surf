package com.surf.music.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.SponsorBlockSegment
import kotlin.math.PI
import kotlin.math.sin

/**
 * M3 Expressive / SimpMusic-inspired animated wavy scrubber.
 * Displays buffered progress, SponsorBlock skip markers, smooth sine wave active track
 * while playing (flattens gently when paused), and spring-animated thumb expansion on drag.
 */
@Composable
fun WavySeekBar(
    progress: Float,
    bufferedProgress: Float,
    isPlaying: Boolean,
    durationMs: Long,
    sponsorSegments: List<SponsorBlockSegment>,
    activeColor: Color,
    inactiveColor: Color,
    bufferedColor: Color,
    sponsorColor: Color,
    onSeekToFraction: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeProgress = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val safeBuffered = if (bufferedProgress.isFinite()) bufferedProgress.coerceIn(0f, 1f) else 0f
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(safeProgress) }
    val displayFraction = if (isDragging) dragFraction else safeProgress

    val thumbRadiusScale by animateFloatAsState(
        targetValue = if (isDragging) 1.45f else 1.0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "thumbScale"
    )
    val waveAmpScale by animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) 1.0f else 0.0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 220f),
        label = "waveAmp"
    )

    val phaseState = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "wavyPhase")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wavePhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val wavePath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val pad = 10.dp.toPx()
                    val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                    val frac = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                    onSeekToFraction(frac)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val pad = 10.dp.toPx()
                        val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                        isDragging = true
                        dragFraction = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        onSeekToFraction(dragFraction)
                        isDragging = false
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val pad = 10.dp.toPx()
                        val usable = (size.width - 2f * pad).coerceAtLeast(1f)
                        dragFraction = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val midY = size.height / 2f
            val horizontalPad = 10.dp.toPx()
            val trackLeft = horizontalPad
            val trackRight = size.width - horizontalPad
            val trackWidth = (trackRight - trackLeft).coerceAtLeast(1f)
            val thumbX = trackLeft + trackWidth * displayFraction
            val trackStroke = 4.dp.toPx()

            // Inactive background track
            drawLine(
                color = inactiveColor,
                start = Offset(trackLeft, midY),
                end = Offset(trackRight, midY),
                strokeWidth = trackStroke,
                cap = StrokeCap.Round
            )

            // Buffered track
            val bufX = trackLeft + trackWidth * safeBuffered
            if (bufX > trackLeft) {
                drawLine(
                    color = bufferedColor,
                    start = Offset(trackLeft, midY),
                    end = Offset(bufX, midY),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round
                )
            }

            // Active track: wavy sine while playing, flat when paused/dragging
            val amp = 3.5.dp.toPx() * waveAmpScale
            val phase = phaseState.value
            if (amp > 0.3f && thumbX > trackLeft + 4f) {
                wavePath.reset()
                wavePath.moveTo(trackLeft, midY)
                val step = 5f
                val wavelengthPx = 28.dp.toPx()
                var x = trackLeft
                while (x <= thumbX) {
                    val y = midY + sin(((x - trackLeft) / wavelengthPx) * 2f * PI.toFloat() - phase) * amp
                    wavePath.lineTo(x, y)
                    x += step
                }
                drawPath(
                    path = wavePath,
                    color = activeColor,
                    style = Stroke(width = trackStroke, cap = StrokeCap.Round)
                )
            } else if (thumbX > trackLeft) {
                drawLine(
                    color = activeColor,
                    start = Offset(trackLeft, midY),
                    end = Offset(thumbX, midY),
                    strokeWidth = trackStroke,
                    cap = StrokeCap.Round
                )
            }

            // SponsorBlock segment markers
            if (sponsorSegments.isNotEmpty() && durationMs > 0L) {
                sponsorSegments.forEach { seg ->
                    val sFrac = (seg.startMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    val eFrac = (seg.endMs.toFloat() / durationMs.toFloat()).coerceIn(sFrac, 1f)
                    val x0 = trackLeft + trackWidth * sFrac
                    val x1 = trackLeft + trackWidth * eFrac
                    if (x1 > x0) {
                        drawRect(
                            color = sponsorColor,
                            topLeft = Offset(x0, midY - trackStroke),
                            size = Size((x1 - x0).coerceAtLeast(3f), trackStroke * 2f)
                        )
                    }
                }
            }

            // Thumb with subtle halo on drag
            val baseThumb = 7.dp.toPx()
            val radius = baseThumb * thumbRadiusScale
            if (isDragging) {
                drawCircle(
                    color = activeColor.copy(alpha = 0.28f),
                    radius = radius * 1.9f,
                    center = Offset(thumbX, midY)
                )
            }
            drawCircle(
                color = activeColor,
                radius = radius,
                center = Offset(thumbX, midY)
            )
        }
    }
}
