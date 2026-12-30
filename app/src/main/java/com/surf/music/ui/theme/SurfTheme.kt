package com.surf.music.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.ThemeMode
import com.surf.music.core.model.Track

val LocalAppSettings = staticCompositionLocalOf { AppSettings() }

@Composable
fun SurfTheme(
    settings: AppSettings,
    currentTrack: Track?,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val useAmoled = settings.themeMode == ThemeMode.AMOLED

    val view = LocalView.current
    val inPreview = LocalInspectionMode.current
    if (!inPreview) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDark
            controller.isAppearanceLightNavigationBars = !useDark
        }
    }

    val palette = remember(currentTrack?.id, currentTrack?.title, currentTrack?.artist) {
        ArtworkPalette.fromTrack(currentTrack)
    }

    val context = LocalContext.current
    val baseExtended = when {
        useAmoled -> AmoledSurfColors
        useDark -> DarkSurfColors
        else -> LightSurfColors
    }
    val dynamicAccent = remember(palette, baseExtended.accent, useDark) {
        blendedAccent(palette, baseExtended.accent, useDark)
    }
    val extendedColors = remember(baseExtended, dynamicAccent, settings.dynamicColors) {
        if (settings.dynamicColors) {
            baseExtended.copy(
                accent = dynamicAccent,
                accentSoft = dynamicAccent.copy(alpha = if (baseExtended.isDark) 0.22f else 0.14f)
            )
        } else {
            baseExtended
        }
    }

    val colorScheme = remember(useDark, useAmoled, settings.dynamicColors, extendedColors, palette) {
        when {
            settings.dynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val scheme = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                if (useAmoled) scheme.copy(background = Color.Black, surface = Color.Black) else scheme
            }
            useDark -> darkColorScheme(
                primary = extendedColors.accent,
                secondary = palette.secondary,
                tertiary = palette.tertiary,
                background = extendedColors.background,
                surface = extendedColors.surfaceElevated,
                onPrimary = Color(0xFF041016),
                onBackground = extendedColors.textPrimary,
                onSurface = extendedColors.textPrimary,
                onSurfaceVariant = extendedColors.textSecondary
            )
            else -> lightColorScheme(
                primary = extendedColors.accent,
                secondary = palette.secondary,
                tertiary = palette.tertiary,
                background = extendedColors.background,
                surface = extendedColors.surfaceElevated,
                onPrimary = Color.White,
                onBackground = extendedColors.textPrimary,
                onSurface = extendedColors.textPrimary,
                onSurfaceVariant = extendedColors.textSecondary
            )
        }
    }

    CompositionLocalProvider(
        LocalAppSettings provides settings,
        LocalSurfColors provides extendedColors,
        LocalArtworkPalette provides palette
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SurfTypography,
            content = content
        )
    }
}
