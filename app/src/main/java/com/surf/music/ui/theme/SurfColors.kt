package com.surf.music.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.Track
import kotlin.math.abs

@Immutable
data class ArtworkPalette(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val surfaceTint: Color,
    val onArtwork: Color = Color(0xFFF8FAFC)
) {
    companion object {
        val Default = ArtworkPalette(
            primary = Color(0xFF06B6D4),
            secondary = Color(0xFF6366F1),
            tertiary = Color(0xFFEC4899),
            surfaceTint = Color(0xFF0E1726),
            onArtwork = Color(0xFFF8FAFC)
        )

        private val CuratedPalettes = listOf(
            ArtworkPalette(Color(0xFF22D3EE), Color(0xFF3B82F6), Color(0xFF6366F1), Color(0xFF071925)),
            ArtworkPalette(Color(0xFFF472B6), Color(0xFFA855F7), Color(0xFF4F46E5), Color(0xFF1D0D26)),
            ArtworkPalette(Color(0xFFFB923C), Color(0xFFE11D48), Color(0xFF7C3AED), Color(0xFF241016)),
            ArtworkPalette(Color(0xFF34D399), Color(0xFF06B6D4), Color(0xFF0284C7), Color(0xFF061E1D)),
            ArtworkPalette(Color(0xFFFBBF24), Color(0xFFF97316), Color(0xFFDC2626), Color(0xFF241608)),
            ArtworkPalette(Color(0xFF818CF8), Color(0xFFC084FC), Color(0xFF2DD4BF), Color(0xFF111329))
        )

        fun fromTrack(track: Track?): ArtworkPalette {
            if (track == null) return Default
            val seed = abs("${track.id}:${track.title}:${track.artist}".hashCode())
            return CuratedPalettes[seed % CuratedPalettes.size]
        }
    }
}

@Immutable
data class SurfExtendedColors(
    val background: Color,
    val surfaceElevated: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorder: Color,
    val glassHighlight: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val isDark: Boolean,
    val isAmoled: Boolean
)

val DarkSurfColors = SurfExtendedColors(
    background = Color(0xFF07090E),
    surfaceElevated = Color(0xFF121722),
    glassFill = Color(0x1FFFFFFF),
    glassFillStrong = Color(0x33FFFFFF),
    glassBorder = Color(0x38FFFFFF),
    glassHighlight = Color(0x52FFFFFF),
    textPrimary = Color(0xFFF8FAFC),
    textSecondary = Color(0xFFB6C2D2),
    textTertiary = Color(0xFF7E8DA3),
    accent = Color(0xFF22D3EE),
    accentSoft = Color(0x2822D3EE),
    success = Color(0xFF34D399),
    warning = Color(0xFFFBBF24),
    danger = Color(0xFFFB7185),
    isDark = true,
    isAmoled = false
)

val AmoledSurfColors = DarkSurfColors.copy(
    background = Color(0xFF000000),
    surfaceElevated = Color(0xFF0B0D12),
    glassFill = Color(0x1AFFFFFF),
    glassFillStrong = Color(0x2BFFFFFF),
    glassBorder = Color(0x2EFFFFFF),
    isAmoled = true
)

val LightSurfColors = SurfExtendedColors(
    background = Color(0xFFF4F6FA),
    surfaceElevated = Color(0xFFFFFFFF),
    glassFill = Color(0xB8FFFFFF),
    glassFillStrong = Color(0xE0FFFFFF),
    glassBorder = Color(0x4D0F172A),
    glassHighlight = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    textTertiary = Color(0xFF4B5563),
    accent = Color(0xFF0284C7),
    accentSoft = Color(0x1F0284C7),
    success = Color(0xFF059669),
    warning = Color(0xFFD97706),
    danger = Color(0xFFE11D48),
    isDark = false,
    isAmoled = false
)

@Immutable
enum class SurfAccentPreset(val label: String, val darkAccent: Color, val lightAccent: Color) {
    SURF_CYAN("Surf Cyan", Color(0xFF22D3EE), Color(0xFF0284C7)),
    NOTHING_RED("Nothing", Color(0xFFD71921), Color(0xFFB91C1C)),
    CYBERPUNK("Cyberpunk", Color(0xFFFDE047), Color(0xFFCA8A04)),
    APPLE_PINK("Apple Music", Color(0xFFFA2D48), Color(0xFFD81B3E)),
    EMERALD("Studio", Color(0xFF34D399), Color(0xFF047857)),
    AMBER_VINYL("Vinyl Gold", Color(0xFFFBBF24), Color(0xFFB45309))
}

fun fidelityTierColor(tier: AudioQualityTier, isDark: Boolean = true): Color = when (tier) {
    AudioQualityTier.BIT_PERFECT -> if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
    AudioQualityTier.HI_RES -> if (isDark) Color(0xFF22D3EE) else Color(0xFF0369A1)
    AudioQualityTier.LOSSLESS -> if (isDark) Color(0xFF34D399) else Color(0xFF047857)
    AudioQualityTier.HIGH -> if (isDark) Color(0xFF818CF8) else Color(0xFF4338CA)
    AudioQualityTier.STANDARD -> if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    AudioQualityTier.LOW -> if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
}

fun blendedAccent(palette: ArtworkPalette, fallback: Color, isDark: Boolean): Color {
    return if (isDark) lerp(palette.primary, Color.White, 0.08f)
    else lerp(palette.primary, Color(0xFF0F172A), 0.25f)
}

val LocalSurfColors = staticCompositionLocalOf { DarkSurfColors }
val LocalArtworkPalette = staticCompositionLocalOf { ArtworkPalette.Default }
