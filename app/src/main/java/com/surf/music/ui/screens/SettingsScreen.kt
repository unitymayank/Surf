package com.surf.music.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.LyricsStyle
import com.surf.music.core.model.SkinType
import com.surf.music.core.model.ThemeMode
import com.surf.music.core.model.VisualizerStyle
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Settings", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                Text("Theme, skins, lyrics, audio & platform options", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Theme Mode
        item {
            SettingsCard(title = "Appearance & Liquid Glass") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ThemeMode.entries.forEach { mode ->
                        GlassChip(
                            label = mode.label,
                            selected = settings.themeMode == mode,
                            onClick = { onUpdateSettings { it.copy(themeMode = mode) } }
                        )
                    }
                }
                SettingsToggleRow(
                    title = "Liquid Glass Chrome",
                    subtitle = "RenderEffect blur on Android 12+ with frosted fallback",
                    checked = settings.liquidGlassEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(liquidGlassEnabled = v) } }
                )
                SettingsToggleRow(
                    title = "Dynamic Artwork Mesh",
                    subtitle = "Animated album-art mesh gradient backdrop",
                    checked = settings.albumArtMeshEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(albumArtMeshEnabled = v) } }
                )
                SettingsToggleRow(
                    title = "Material You Dynamic Colors",
                    subtitle = "Blend accent colors from artwork & system palette",
                    checked = settings.dynamicColors,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicColors = v) } }
                )
            }
        }

        // Default Now Playing Skin
        item {
            SettingsCard(title = "Now Playing Skin") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SkinType.entries.forEach { skin ->
                        GlassChip(
                            label = skin.label,
                            selected = settings.skinType == skin,
                            onClick = { onUpdateSettings { it.copy(skinType = skin) } }
                        )
                    }
                }
            }
        }

        // Lyrics & Visualizer
        item {
            SettingsCard(title = "Lyrics & Frequency Visualizer") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LyricsStyle.entries.forEach { style ->
                        GlassChip(
                            label = style.label,
                            selected = settings.lyricsStyle == style,
                            onClick = { onUpdateSettings { it.copy(lyricsStyle = style) } }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VisualizerStyle.entries.forEach { vs ->
                        GlassChip(
                            label = vs.label,
                            selected = settings.visualizerStyle == vs,
                            onClick = { onUpdateSettings { it.copy(visualizerStyle = vs) } }
                        )
                    }
                }
                SettingsToggleRow(
                    title = "Show Translations",
                    subtitle = "Display paired translated lyrics when available",
                    checked = settings.showTranslations,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showTranslations = v) } }
                )
                SettingsToggleRow(
                    title = "Show Romanization",
                    subtitle = "Display phonetic romanized lines below lyrics",
                    checked = settings.showRomanization,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showRomanization = v) } }
                )
            }
        }

        // Playback & SponsorBlock
        item {
            SettingsCard(title = "Playback & SponsorBlock") {
                SettingsToggleRow(
                    title = "SponsorBlock Auto-Skip",
                    subtitle = "Skip sponsors, intros, outros & non-music segments",
                    checked = settings.sponsorBlockEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(sponsorBlockEnabled = v) } }
                )
                SettingsToggleRow(
                    title = "Show Audio Fidelity Badge",
                    subtitle = "Display Hi-Res / Lossless / DAC Direct pills",
                    checked = settings.showFidelityBadge,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(showFidelityBadge = v) } }
                )
                SettingsToggleRow(
                    title = "Wi-Fi Only Downloads",
                    subtitle = "Avoid mobile data for lossless & 4K downloads",
                    checked = settings.wifiOnlyDownloads,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyDownloads = v) } }
                )
            }
        }

        // Platform (Android Auto & TV)
        item {
            SettingsCard(title = "Android Auto & TV") {
                SettingsToggleRow(
                    title = "Android Auto Browse Tree",
                    subtitle = "Expose Liked, Playlists & Local Hi-Res in car UI",
                    checked = settings.androidAutoEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(androidAutoEnabled = v) } }
                )
                SettingsToggleRow(
                    title = "TV D-Pad Focus Glow",
                    subtitle = "High-contrast accent ring for Android TV remotes",
                    checked = settings.tvFocusGlowEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(tvFocusGlowEnabled = v) } }
                )
            }
        }

        // About
        item {
            SettingsCard(title = "About Surf") {
                Text(
                    text = "Surf v1.0 · Unified Hi-Res Music & Video Player\nInspired by ReChord, MeeTube, BitChord, wavr, SimpMusic, Echo Music & Auris.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = LocalSurfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .liquidGlass(RoundedCornerShape(22.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
        content()
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalSurfColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
