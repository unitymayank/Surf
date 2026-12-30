package com.surf.music.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Apple Liquid Glass surface modifier.
 * Renders layered translucent frosted gradients with specular rim highlights;
 * pair with [GlassBackdropHalo] for RenderEffect-backed blur on Android 12+ (API 31+).
 * Respects OLED/AMOLED pure-black mode and the Liquid Glass setting.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    strong: Boolean = false,
    tintOverride: Color? = null,
    borderWidth: Dp = 0.85.dp
): Modifier = composed {
    val colors = LocalSurfColors.current
    val settings = LocalAppSettings.current
    val palette = LocalArtworkPalette.current

    val glassActive = settings.liquidGlassEnabled
    val baseFill = when {
        tintOverride != null -> tintOverride
        !glassActive -> colors.surfaceElevated
        strong -> colors.glassFillStrong
        else -> colors.glassFill
    }

    val specularBrush = remember(colors.glassHighlight, colors.glassBorder, palette.primary, glassActive) {
        if (glassActive) {
            Brush.linearGradient(
                colors = listOf(
                    colors.glassHighlight,
                    colors.glassBorder,
                    palette.primary.copy(alpha = 0.22f),
                    colors.glassBorder.copy(alpha = 0.35f)
                )
            )
        } else {
            Brush.linearGradient(listOf(colors.glassBorder, colors.glassBorder))
        }
    }

    val bottomStop = when {
        colors.isAmoled -> Color(0xD9050608)
        colors.isDark -> Color(0xCC0D1119)
        else -> Color(0xCCF8FAFC)
    }
    val surfaceBrush = remember(baseFill, colors.surfaceElevated, glassActive, bottomStop) {
        if (glassActive) {
            Brush.verticalGradient(
                colors = listOf(
                    baseFill.copy(alpha = (baseFill.alpha * 1.15f).coerceAtMost(0.95f)),
                    bottomStop
                )
            )
        } else {
            Brush.verticalGradient(listOf(colors.surfaceElevated, colors.surfaceElevated))
        }
    }

    this
        .clip(shape)
        .background(surfaceBrush, shape)
        .border(width = borderWidth, brush = specularBrush, shape = shape)
}

/**
 * Ambient blurred halo layer used behind Liquid Glass chrome on Android 12+.
 * Automatically degrades to a soft radial gradient on older Android versions.
 */
@Composable
fun GlassBackdropHalo(
    color: Color,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 44.dp
) {
    val haloModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        modifier.blur(blurRadius)
    } else {
        modifier
    }
    Box(
        modifier = haloModifier.background(
            Brush.radialGradient(
                colors = listOf(color.copy(alpha = 0.45f), Color.Transparent)
            )
        )
    )
}

/**
 * Animated album-art mesh gradient background (BitChord / MeeTube / Apple Music style).
 * Reads animation phase inside Canvas draw scope only to avoid per-frame recomposition.
 */
@Composable
fun MeshGradientBackground(
    palette: ArtworkPalette = LocalArtworkPalette.current,
    intensity: Float = 0.52f,
    modifier: Modifier = Modifier
) {
    val colors = LocalSurfColors.current
    val settings = LocalAppSettings.current

    val primary by animateColorAsState(
        targetValue = palette.primary,
        animationSpec = spring(stiffness = 120f),
        label = "meshPrimary"
    )
    val secondary by animateColorAsState(
        targetValue = palette.secondary,
        animationSpec = spring(stiffness = 120f),
        label = "meshSecondary"
    )
    val tertiary by animateColorAsState(
        targetValue = palette.tertiary,
        animationSpec = spring(stiffness = 120f),
        label = "meshTertiary"
    )

    val shouldAnimate = settings.albumArtMeshEnabled && !colors.isAmoled
    val driftPhaseState = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "meshDrift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2.0).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "meshPhase"
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        if (!settings.albumArtMeshEnabled) return@Canvas
        val driftPhase = driftPhaseState.value
        val w = size.width
        val h = size.height
        val alphaScale = when {
            colors.isAmoled -> 0.22f * intensity
            colors.isDark -> 0.48f * intensity
            else -> 0.24f * intensity
        }

        val c1 = Offset(
            x = w * (0.28f + 0.16f * cos(driftPhase)),
            y = h * (0.22f + 0.10f * sin(driftPhase))
        )
        val c2 = Offset(
            x = w * (0.78f + 0.14f * sin(driftPhase * 0.8f)),
            y = h * (0.48f + 0.14f * cos(driftPhase * 0.9f))
        )
        val c3 = Offset(
            x = w * (0.35f + 0.18f * sin(driftPhase * 1.1f + 1.4f)),
            y = h * (0.82f + 0.10f * cos(driftPhase * 0.7f))
        )

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = alphaScale), Color.Transparent),
                center = c1,
                radius = maxOf(w, h) * 0.75f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = alphaScale * 0.9f), Color.Transparent),
                center = c2,
                radius = maxOf(w, h) * 0.70f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(tertiary.copy(alpha = alphaScale * 0.75f), Color.Transparent),
                center = c3,
                radius = maxOf(w, h) * 0.65f
            )
        )
    }
}

/**
 * D-pad / Android TV friendly focus highlight ring.
 */
fun Modifier.tvFocusHighlight(
    shape: Shape,
    borderWidth: Dp = 2.dp,
    addFocusable: Boolean = false
): Modifier = composed {
    val settings = LocalAppSettings.current
    val colors = LocalSurfColors.current
    var focused by remember { mutableStateOf(false) }

    this
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .then(if (addFocusable) Modifier.focusable() else Modifier)
        .then(
            if (focused && settings.tvFocusGlowEnabled) {
                Modifier.border(borderWidth, colors.accent, shape)
            } else {
                Modifier
            }
        )
}
