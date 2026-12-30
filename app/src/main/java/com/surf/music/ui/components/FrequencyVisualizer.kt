package com.surf.music.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.surf.music.core.model.VisualizerStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * wavr-style reactive frequency visualizer supporting Bars, smooth Wave, Circular Halo, and Off.
 * Zero per-frame Path/Brush allocations and NaN-safe amplitude clamping.
 */
@Composable
fun FrequencyVisualizer(
    bands: FloatArray,
    style: VisualizerStyle,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    if (style == VisualizerStyle.OFF || bands.isEmpty()) return

    val wavePath = remember { Path() }
    val mirrorPath = remember { Path() }
    val barsBrush = remember(primaryColor, secondaryColor) {
        Brush.verticalGradient(colors = listOf(primaryColor, secondaryColor.copy(alpha = 0.65f)))
    }
    val waveBrush = remember(primaryColor, secondaryColor) {
        Brush.horizontalGradient(listOf(primaryColor, secondaryColor))
    }
    val mirrorBrush = remember(primaryColor, secondaryColor) {
        Brush.horizontalGradient(listOf(secondaryColor.copy(alpha = 0.45f), primaryColor.copy(alpha = 0.45f)))
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val count = bands.size

        fun safeAmp(index: Int, minVal: Float = 0.05f): Float {
            val raw = bands[index]
            return if (raw.isFinite()) raw.coerceIn(minVal, 1f) else minVal
        }

        when (style) {
            VisualizerStyle.BARS -> {
                val gap = w / (count * 2.2f)
                val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(2f)
                for (i in 0 until count) {
                    val amp = safeAmp(i, 0.05f)
                    val barH = (h * amp).coerceAtLeast(4f)
                    val x = i * (barW + gap)
                    val y = (h - barH) / 2f
                    drawRoundRect(
                        brush = barsBrush,
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            VisualizerStyle.WAVE -> {
                val midY = h / 2f
                val stepX = if (count > 1) w / (count - 1) else w
                wavePath.reset()
                mirrorPath.reset()
                wavePath.moveTo(0f, midY)
                mirrorPath.moveTo(0f, midY)

                var prevX = 0f
                var prevY = midY
                var prevMY = midY
                for (i in 0 until count) {
                    val x = i * stepX
                    val amp = safeAmp(i, 0.03f) * (h * 0.42f)
                    val y = midY - amp
                    val my = midY + amp * 0.65f
                    if (i == 0) {
                        wavePath.moveTo(x, y)
                        mirrorPath.moveTo(x, my)
                    } else {
                        val ctrlX = (prevX + x) * 0.5f
                        wavePath.quadraticTo(ctrlX, prevY, x, (prevY + y) * 0.5f)
                        mirrorPath.quadraticTo(ctrlX, prevMY, x, (prevMY + my) * 0.5f)
                    }
                    prevX = x
                    prevY = y
                    prevMY = my
                }
                wavePath.lineTo(w, midY)
                mirrorPath.lineTo(w, midY)

                drawPath(
                    path = wavePath,
                    brush = waveBrush,
                    style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                )
                drawPath(
                    path = mirrorPath,
                    brush = mirrorBrush,
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                )
            }

            VisualizerStyle.CIRCULAR -> {
                val cx = w / 2f
                val cy = h / 2f
                val baseRadius = min(w, h) * 0.34f
                val maxSpike = min(w, h) * 0.16f
                for (i in 0 until count) {
                    val angle = (i.toDouble() / count.toDouble()) * 2.0 * PI - PI / 2.0
                    val amp = safeAmp(i, 0.05f)
                    val r0 = baseRadius
                    val r1 = baseRadius + amp * maxSpike
                    val start = Offset(
                        cx + (cos(angle) * r0).toFloat(),
                        cy + (sin(angle) * r0).toFloat()
                    )
                    val end = Offset(
                        cx + (cos(angle) * r1).toFloat(),
                        cy + (sin(angle) * r1).toFloat()
                    )
                    drawLine(
                        color = if (i % 2 == 0) primaryColor else secondaryColor,
                        start = start,
                        end = end,
                        strokeWidth = 4f,
                        cap = StrokeCap.Round
                    )
                }
            }

            VisualizerStyle.OFF -> Unit
        }
    }
}
