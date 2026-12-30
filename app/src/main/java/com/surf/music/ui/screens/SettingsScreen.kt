package com.surf.music.ui.screens

import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.LyricsStyle
import com.surf.music.core.model.SkinType
import com.surf.music.core.model.SponsorBlockCategory
import com.surf.music.core.model.ThemeMode
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.model.VisualizerStyle
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

private const val MAX_BACKUP_JSON_CHARS = 256_000

private val settingsBackupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    prettyPrint = true
}

private enum class SettingsCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val keywords: String
) {
    APPEARANCE(
        id = "appearance",
        title = "1. Appearance & Theme",
        subtitle = "Theme mode, Material You, mesh backdrop & Liquid Glass",
        icon = Icons.Rounded.Palette,
        keywords = "appearance theme dark amoled oled light system material you dynamic colors liquid glass blur mesh gradient"
    ),
    PLAYER(
        id = "player",
        title = "2. Player & Skins",
        subtitle = "Default skin, visualizer style, gestures & badges",
        icon = Icons.Rounded.AutoAwesome,
        keywords = "player skin liquid glass bitchord vinyl poster video minimalist visualizer bars wave circular halo fidelity badge gestures keep screen on"
    ),
    LYRICS(
        id = "lyrics",
        title = "3. Lyrics",
        subtitle = "Style, translations, romanization & provider race",
        icon = Icons.Rounded.Lyrics,
        keywords = "lyrics karaoke syllable fluid blur editorial translation romanization offset provider lrclib betterlyrics ytm sync"
    ),
    AUDIO(
        id = "audio",
        title = "4. Audio & Playback",
        subtitle = "Quality tiers, gapless, crossfade, ReplayGain & silence skip",
        icon = Icons.Rounded.GraphicEq,
        keywords = "audio playback quality low standard high lossless hi-res bit-perfect gapless crossfade replaygain preamp normalize loudness skip silence speed pitch"
    ),
    USB_DAC(
        id = "usb_dac",
        title = "5. USB DAC & Output",
        subtitle = "Bit-perfect direct USB mode & route status",
        icon = Icons.Rounded.Usb,
        keywords = "usb dac bit-perfect bit perfect exclusive direct output route bluetooth wired speaker sample rate"
    ),
    PRIVACY(
        id = "privacy",
        title = "6. YouTube Music & Privacy",
        subtitle = "SponsorBlock categories, RYD & offline mode",
        icon = Icons.Rounded.Security,
        keywords = "youtube music ytm privacy sponsorblock sponsor intro outro self promo interaction non-music filler preview ryd return youtube dislike offline incognito history"
    ),
    DOWNLOADS(
        id = "downloads",
        title = "7. Downloads & Cache",
        subtitle = "Audio/video download defaults, Wi-Fi only & cache budget",
        icon = Icons.Rounded.Download,
        keywords = "downloads cache wifi wi-fi only 4k video audio quality limit mb clear storage offline"
    ),
    INTEGRATIONS(
        id = "integrations",
        title = "8. Integrations & Scrobbling",
        subtitle = "Spotify CSV sync, Last.fm, ListenBrainz & Discord RPC",
        icon = Icons.Rounded.Sync,
        keywords = "integrations scrobbling spotify csv sync auto lastfm last.fm listenbrainz discord rpc presence"
    ),
    PLATFORMS(
        id = "platforms",
        title = "9. Android Auto, TV & Widgets",
        subtitle = "Car browse tree, D-pad focus glow & widgets",
        icon = Icons.Rounded.Tv,
        keywords = "android auto tv d-pad dpad focus glow car browse widgets home screen leanback"
    ),
    BACKUP(
        id = "backup",
        title = "10. Backup & Restore",
        subtitle = "Export/import validated JSON settings & reset defaults",
        icon = Icons.Rounded.Backup,
        keywords = "backup restore export import json settings reset defaults clipboard"
    ),
    PERFORMANCE(
        id = "performance",
        title = "11. Performance & Startup",
        subtitle = "RenderEffect support, animation profile & cache budget",
        icon = Icons.Rounded.Speed,
        keywords = "performance startup blur rendereffect android 12 mesh animation smoothness fps memory cache"
    ),
    ABOUT(
        id = "about",
        title = "12. About & Diagnostics",
        subtitle = "Surf version, SDK info, credits & Feature Matrix summary",
        icon = Icons.Rounded.Info,
        keywords = "about diagnostics version sdk feature matrix credits rechord meetube bitchord wavr simpmusic echo auris"
    )
}

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var expandedIds by rememberSaveable {
        mutableStateOf(setOf(SettingsCategory.APPEARANCE.id, SettingsCategory.PLAYER.id))
    }

    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    var exportText by remember { mutableStateOf("") }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    val normalizedQuery = searchQuery.trim().lowercase()
    val filteredCategories = remember(normalizedQuery) {
        if (normalizedQuery.isEmpty()) {
            SettingsCategory.entries
        } else {
            SettingsCategory.entries.filter { cat ->
                cat.title.lowercase().contains(normalizedQuery) ||
                    cat.subtitle.lowercase().contains(normalizedQuery) ||
                    cat.keywords.contains(normalizedQuery)
            }
        }
    }

    fun toggleCategory(id: String) {
        expandedIds = if (id in expandedIds) expandedIds - id else expandedIds + id
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Settings", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                Text(
                    "12-category hub · Search, tune audio, skins, privacy & backups",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Prominent Player Experience Switcher (all 7 experiences, instant restartless switch)
        item {
            val activeExp = settings.selectedExperience
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .liquidGlass(shape = RoundedCornerShape(20.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "PLAYER EXPERIENCE",
                            color = colors.accent,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activeExp.displayName}${if (activeExp == com.surf.music.core.model.PlayerExperience.DEFAULT) " (Default)" else ""}",
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeExp.tagline,
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.surf.music.core.model.PlayerExperience.entries.forEach { exp ->
                        GlassChip(
                            label = exp.shortName,
                            selected = exp == activeExp,
                            onClick = {
                                onUpdateSettings { it.copy(selectedExperience = exp) }
                            }
                        )
                    }
                }
            }
        }

        // Live Search Bar
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search settings",
                            tint = colors.textSecondary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    tint = colors.textSecondary
                                )
                            }
                        }
                    },
                    placeholder = { Text("Search settings (e.g. DAC, SponsorBlock, lyrics, theme)…") }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (normalizedQuery.isEmpty()) {
                            "${filteredCategories.size} categories"
                        } else {
                            "${filteredCategories.size} matching categories"
                        },
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = { expandedIds = SettingsCategory.entries.map { it.id }.toSet() },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Expand all")
                        }
                        TextButton(
                            onClick = { expandedIds = emptySet() },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Collapse all")
                        }
                    }
                }
            }
        }

        if (filteredCategories.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(RoundedCornerShape(22.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("No matching settings", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Try searching for Theme, Liquid Glass, Lyrics, DAC, SponsorBlock, Cache, or Backup.",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    TextButton(onClick = { searchQuery = "" }) { Text("Clear search") }
                }
            }
        }

        // Category Cards
        filteredCategories.forEach { category ->
            val isExpanded = normalizedQuery.isNotEmpty() || category.id in expandedIds
            item(key = category.id) {
                SettingsCategoryCard(
                    category = category,
                    expanded = isExpanded,
                    onToggleExpand = { toggleCategory(category.id) }
                ) {
                    when (category) {
                        SettingsCategory.APPEARANCE -> {
                            SectionLabel("Theme Mode")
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
                                title = "Material You Dynamic Colors",
                                subtitle = "Blend accent colors from artwork & system palette",
                                checked = settings.dynamicColors,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(dynamicColors = v) } }
                            )
                            SettingsToggleRow(
                                title = "Dynamic Artwork Mesh",
                                subtitle = "Animated album-art mesh gradient backdrop",
                                checked = settings.albumArtMeshEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(albumArtMeshEnabled = v) } }
                            )
                            SettingsToggleRow(
                                title = "Liquid Glass Chrome",
                                subtitle = "RenderEffect blur on Android 12+ with frosted fallback",
                                checked = settings.liquidGlassEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(liquidGlassEnabled = v) } }
                            )
                        }

                        SettingsCategory.PLAYER -> {
                            SectionLabel("Default Now Playing Skin")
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
                            SectionLabel("Frequency Visualizer")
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
                                title = "Show Audio Fidelity Badge",
                                subtitle = "Display Hi-Res / Lossless / DAC Direct pills on player & lists",
                                checked = settings.showFidelityBadge,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(showFidelityBadge = v) } }
                            )
                            SettingsInfoRow(
                                title = "Gestures & Keep Screen On",
                                detail = "Swipe mini player left/right to skip, swipe up to expand. Keep-screen-on stays active inside Video & full Lyrics modes."
                            )
                        }

                        SettingsCategory.LYRICS -> {
                            SectionLabel("Lyrics Presentation Style")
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
                            SettingsInfoRow(
                                title = "Provider Priority Race",
                                detail = "Parallel lookup: Local .lrc → BetterLyrics TTML → LRCLib → YouTube Music transcript fallback. Word-synced results win over line-synced."
                            )
                            SettingsInfoRow(
                                title = "Timing Offset",
                                detail = "Fine-tune per-track sync (-2000ms to +2000ms) or reset offset directly inside the Lyrics view."
                            )
                        }

                        SettingsCategory.AUDIO -> {
                            SectionLabel("Streaming Quality")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AudioQualityTier.entries.forEach { tier ->
                                    GlassChip(
                                        label = tier.label,
                                        selected = settings.streamingQuality == tier,
                                        onClick = { onUpdateSettings { it.copy(streamingQuality = tier) } }
                                    )
                                }
                            }
                            SettingsToggleRow(
                                title = "Gapless Playback",
                                subtitle = "Seamless track transitions with zero added silence",
                                checked = settings.gaplessEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(gaplessEnabled = v) } }
                            )
                            SettingsSliderRow(
                                title = "Crossfade Duration",
                                valueLabel = if (settings.crossfadeSeconds <= 0.1f) "Off" else "${settings.crossfadeSeconds.roundToInt()} s",
                                value = settings.crossfadeSeconds,
                                valueRange = 0f..12f,
                                steps = 11,
                                onValueChange = { v ->
                                    onUpdateSettings { it.copy(crossfadeSeconds = v.coerceIn(0f, 12f)) }
                                }
                            )
                            SettingsToggleRow(
                                title = "ReplayGain Normalization",
                                subtitle = "Balance perceived loudness between tracks & albums",
                                checked = settings.replayGainEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(replayGainEnabled = v) } }
                            )
                            SettingsSliderRow(
                                title = "ReplayGain Preamp",
                                valueLabel = formatSignedDb(settings.replayGainPreampDb),
                                value = settings.replayGainPreampDb,
                                valueRange = -12f..12f,
                                steps = 23,
                                onValueChange = { v ->
                                    onUpdateSettings { it.copy(replayGainPreampDb = v.coerceIn(-12f, 12f)) }
                                }
                            )
                            SettingsToggleRow(
                                title = "Normalize Audio Volume",
                                subtitle = "Keep loud and quiet recordings comfortable",
                                checked = settings.normalizeAudio,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(normalizeAudio = v) } }
                            )
                            SettingsToggleRow(
                                title = "Skip Silence",
                                subtitle = "Automatically trim long silent pauses",
                                checked = settings.skipSilenceEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(skipSilenceEnabled = v) } }
                            )
                            SettingsInfoRow(
                                title = "Speed, Pitch & 10-Band EQ",
                                detail = "Adjust playback speed, pitch, AutoEQ/presets, bass boost, and spatial DSP in the Audio Lab tab."
                            )
                        }

                        SettingsCategory.USB_DAC -> {
                            SettingsToggleRow(
                                title = "Prefer Bit-Perfect USB DAC Mode",
                                subtitle = "Request direct native sample-rate routing when a USB DAC is attached",
                                checked = settings.usbBitPerfectPreferred,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(usbBitPerfectPreferred = v) } }
                            )
                            SettingsStatusRow(
                                title = "Output Route Awareness",
                                badge = if (settings.usbBitPerfectPreferred) "Ready" else "Standard",
                                detail = "Automatically bypasses bit-perfect routing when using Bluetooth A2DP/LE Audio or phone speakers."
                            )
                            SettingsInfoRow(
                                title = "Connected DAC Telemetry",
                                detail = "View live device name, negotiated sample rate, bit depth, and 5-stage pipeline graph in Audio Lab."
                            )
                        }

                        SettingsCategory.PRIVACY -> {
                            SettingsToggleRow(
                                title = "SponsorBlock Auto-Skip",
                                subtitle = "Automatically skip crowdsourced non-music segments on YouTube videos",
                                checked = settings.sponsorBlockEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(sponsorBlockEnabled = v) } }
                            )
                            SectionLabel("Active SponsorBlock Categories")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SponsorBlockCategory.entries.forEach { cat ->
                                    val selected = cat in settings.sponsorBlockCategories
                                    GlassChip(
                                        label = cat.displayLabel,
                                        selected = selected,
                                        onClick = {
                                            onUpdateSettings { current ->
                                                val next = if (cat in current.sponsorBlockCategories) {
                                                    current.sponsorBlockCategories - cat
                                                } else {
                                                    current.sponsorBlockCategories + cat
                                                }
                                                current.copy(sponsorBlockCategories = next)
                                            }
                                        }
                                    )
                                }
                            }
                            SettingsToggleRow(
                                title = "Offline Mode",
                                subtitle = "Restrict playback to downloaded & local Hi-Res files only",
                                checked = settings.offlineMode,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(offlineMode = v) } }
                            )
                            SettingsInfoRow(
                                title = "Return YouTube Dislike & Privacy",
                                detail = "RYD ratio bar displays inside Video Mode when online. No personal telemetry or ads are sent to third parties."
                            )
                        }

                        SettingsCategory.DOWNLOADS -> {
                            SectionLabel("Audio Download Quality")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AudioQualityTier.entries.forEach { tier ->
                                    GlassChip(
                                        label = tier.label,
                                        selected = settings.downloadQuality == tier,
                                        onClick = { onUpdateSettings { it.copy(downloadQuality = tier) } }
                                    )
                                }
                            }
                            SectionLabel("Video Download Quality")
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VideoQuality.entries.forEach { vq ->
                                    GlassChip(
                                        label = vq.label,
                                        selected = settings.videoDownloadQuality == vq,
                                        onClick = { onUpdateSettings { it.copy(videoDownloadQuality = vq) } }
                                    )
                                }
                            }
                            SettingsToggleRow(
                                title = "Wi-Fi Only Downloads",
                                subtitle = "Avoid mobile data for lossless audio & 4K video downloads",
                                checked = settings.wifiOnlyDownloads,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(wifiOnlyDownloads = v) } }
                            )
                            SettingsSliderRow(
                                title = "Stream Cache Limit",
                                valueLabel = "${settings.cacheSizeMb} MB",
                                value = settings.cacheSizeMb.toFloat(),
                                valueRange = 64f..4096f,
                                steps = 15,
                                onValueChange = { v ->
                                    val snapped = ((v / 64f).roundToInt() * 64).coerceIn(64, 4096)
                                    onUpdateSettings { it.copy(cacheSizeMb = snapped) }
                                }
                            )
                            OutlinedButton(
                                onClick = {
                                    context.cacheDir.listFiles()?.forEach { file ->
                                        runCatching { file.deleteRecursively() }
                                    }
                                    Toast.makeText(context, "Temporary cache cleared", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Clear Temporary Cache")
                            }
                        }

                        SettingsCategory.INTEGRATIONS -> {
                            SettingsToggleRow(
                                title = "Spotify Auto-Sync Hint",
                                subtitle = "Surface Spotify playlist CSV import reminders inside Library",
                                checked = settings.spotifyAutoSync,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(spotifyAutoSync = v) } }
                            )
                            SettingsStatusRow(
                                title = "Spotify Library CSV Import",
                                badge = "Built-in",
                                detail = "Import exported Spotify playlists via the Spotify Sync tab in Library."
                            )
                            SettingsStatusRow(
                                title = "Last.fm / ListenBrainz Scrobbling",
                                badge = "Roadmap",
                                detail = "API token config & queue-backed offline scrobble ledger planned for next release."
                            )
                            SettingsStatusRow(
                                title = "Discord Rich Presence",
                                badge = "Roadmap",
                                detail = "Live album-art playing card with Listen link (inspired by wavr & Echo Music)."
                            )
                        }

                        SettingsCategory.PLATFORMS -> {
                            SettingsToggleRow(
                                title = "Android Auto Browse Tree",
                                subtitle = "Expose Liked Songs, Playlists & Local Hi-Res in car head units",
                                checked = settings.androidAutoEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(androidAutoEnabled = v) } }
                            )
                            SettingsToggleRow(
                                title = "Android TV D-Pad Focus Glow",
                                subtitle = "High-contrast accent ring for TV remote navigation",
                                checked = settings.tvFocusGlowEnabled,
                                onCheckedChange = { v -> onUpdateSettings { it.copy(tvFocusGlowEnabled = v) } }
                            )
                            SettingsStatusRow(
                                title = "Home-Screen Widgets",
                                badge = "Ready",
                                detail = "Media3 notification & lock-screen controls active. Resizable obsidian/glass widgets tracked in FEATURE_MATRIX.",
                                icon = Icons.Rounded.Widgets
                            )
                        }

                        SettingsCategory.BACKUP -> {
                            Text(
                                "Export your full AppSettings JSON (theme, skin, EQ, SponsorBlock, quality & cache) or restore a validated backup.",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = {
                                        exportText = settingsBackupJson.encodeToString(settings)
                                        showExportDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Export JSON")
                                }
                                OutlinedButton(
                                    onClick = {
                                        importText = ""
                                        importError = null
                                        showImportDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Import JSON")
                                }
                            }
                            TextButton(
                                onClick = { showResetDialog = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("Reset All Settings to Defaults")
                            }
                        }

                        SettingsCategory.PERFORMANCE -> {
                            val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                            SettingsStatusRow(
                                title = "Liquid Glass RenderEffect",
                                badge = if (blurSupported) "Hardware Blur" else "Frosted Fallback",
                                detail = "Detected Android API ${Build.VERSION.SDK_INT}. Real-time RenderEffect blur activates automatically on Android 12+."
                            )
                            SettingsInfoRow(
                                title = "Mesh Gradient & Animation Profile",
                                detail = "Animated backdrops run in the draw phase to avoid unnecessary recomposition and keep 120Hz scrolling smooth."
                            )
                            SettingsInfoRow(
                                title = "Current Cache Budget",
                                detail = "Allocated ${settings.cacheSizeMb} MB · Offline mode: ${if (settings.offlineMode) "On" else "Off"}."
                            )
                        }

                        SettingsCategory.ABOUT -> {
                            Text(
                                text = "Surf v1.0 · Unified Hi-Res Music & Video Player\nAndroid API ${Build.VERSION.SDK_INT} (${Build.MANUFACTURER} ${Build.MODEL})",
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Design & feature inspiration from ReChord, MeeTube, BitChord, wavr, SimpMusic, Echo Music & Auris.",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                            SettingsInfoRow(
                                title = "FEATURE_MATRIX Coverage",
                                detail = "Skins (6) · Lyrics styles (5) · Visualizer (4) · 10-band EQ + Pro DSP · SponsorBlock (8 categories) · JSON Backup · Pure-Rust engine parity."
                            )
                        }
                    }
                }
            }
        }
    }

    // Export JSON Dialog
    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Export Settings Backup (JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Copy this JSON to save your current Surf configuration.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = exportText,
                        onValueChange = {},
                        readOnly = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 280.dp)
                            .verticalScroll(rememberScrollState()),
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(exportText))
                        Toast.makeText(context, "Backup JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                        showExportDialog = false
                    }
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy & Close")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Close") }
            }
        )
    }

    // Import JSON Dialog
    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Settings Backup (JSON)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste a Surf JSON backup. Values are validated and clamped automatically (EQ ±12dB, crossfade 0–12s, cache 64–4096MB).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = {
                            importText = it
                            importError = null
                        },
                        placeholder = { Text("{ \"themeMode\": \"AMOLED\", ... }") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 260.dp),
                        isError = importError != null,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    )
                    importError?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val result = parseAndSanitizeBackup(importText)
                        result.onSuccess { sanitized ->
                            onUpdateSettings { sanitized }
                            Toast.makeText(context, "Settings backup imported", Toast.LENGTH_SHORT).show()
                            showImportDialog = false
                        }.onFailure { ex ->
                            importError = ex.message ?: "Invalid backup JSON"
                        }
                    }
                ) {
                    Text("Validate & Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Reset Defaults Dialog
    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all settings?") },
            text = { Text("This restores theme, skins, lyrics, EQ, SponsorBlock, and cache limits back to Surf defaults.") },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateSettings { AppSettings() }
                        Toast.makeText(context, "Settings reset to defaults", Toast.LENGTH_SHORT).show()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

private fun parseAndSanitizeBackup(rawJson: String): Result<AppSettings> = runCatching {
    val trimmed = rawJson.trim()
    require(trimmed.isNotEmpty()) { "Paste backup JSON first" }
    require(trimmed.length <= MAX_BACKUP_JSON_CHARS) { "Backup JSON exceeds maximum allowed size ($MAX_BACKUP_JSON_CHARS chars)" }
    val decoded = settingsBackupJson.decodeFromString<AppSettings>(trimmed)
    val sanitizedEq = decoded.equalizer.copy(
        preampDb = safeFloat(decoded.equalizer.preampDb, -12f, 12f, 0f),
        bassBoostStrength = safeFloat(decoded.equalizer.bassBoostStrength, 0f, 1f, 0f),
        virtualizerStrength = safeFloat(decoded.equalizer.virtualizerStrength, 0f, 1f, 0f),
        balance = safeFloat(decoded.equalizer.balance, -1f, 1f, 0f),
        bands = decoded.equalizer.bands.map { band ->
            band.copy(gainDb = safeFloat(band.gainDb, -12f, 12f, 0f))
        }
    )
    decoded.copy(
        crossfadeSeconds = safeFloat(decoded.crossfadeSeconds, 0f, 12f, 0f),
        replayGainPreampDb = safeFloat(decoded.replayGainPreampDb, -12f, 12f, 0f),
        cacheSizeMb = decoded.cacheSizeMb.coerceIn(64, 4096),
        equalizer = sanitizedEq
    )
}

private fun safeFloat(value: Float, min: Float, max: Float, fallback: Float): Float =
    if (value.isFinite()) value.coerceIn(min, max) else fallback

private fun formatSignedDb(value: Float): String {
    val rounded = (value * 10f).roundToInt() / 10f
    return if (rounded > 0f) "+${rounded} dB" else "${rounded} dB"
}

@Composable
private fun SettingsCategoryCard(
    category: SettingsCategory,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    content: @Composable () -> Unit
) {
    val colors = LocalSurfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .liquidGlass(RoundedCornerShape(22.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.title,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = category.subtitle,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = colors.textSecondary
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HorizontalDivider(color = colors.glassBorder)
                content()
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    val colors = LocalSurfColors.current
    Text(
        text = text,
        color = colors.textSecondary,
        style = MaterialTheme.typography.labelLarge
    )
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
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SettingsSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit
) {
    val colors = LocalSurfColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
            Text(valueLabel, color = colors.accent, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = safeFloat(value, valueRange.start, valueRange.endInclusive, valueRange.start),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        )
    }
}

@Composable
private fun SettingsInfoRow(
    title: String,
    detail: String
) {
    val colors = LocalSurfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
        Text(detail, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SettingsStatusRow(
    title: String,
    badge: String,
    detail: String,
    icon: ImageVector = Icons.Rounded.CheckCircle
) {
    val colors = LocalSurfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
                Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
            }
            Text(badge, color = colors.accent, style = MaterialTheme.typography.labelMedium)
        }
        Text(detail, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
    }
}
