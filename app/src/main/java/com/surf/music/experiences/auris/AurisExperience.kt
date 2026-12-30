package com.surf.music.experiences.auris

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.AudioFidelityScore
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.Track
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.theme.tabular

// Authentic Auris dark OLED palette (from Auris Theme.kt)
private val AurisBlack = Color(0xFF000000)
private val AurisSurface = Color(0xFF0D0D0F)
private val AurisSurfaceVariant = Color(0xFF1C1C1E)
private val AurisOutline = Color(0xFF2C2C2E)
private val AurisTextPrimary = Color(0xFFFFFFFF)
private val AurisTextSecondary = Color(0xFF8E8E93)
private val AurisAccentEmerald = Color(0xFF10B981)
private val AurisAccentRed = Color(0xFFFA2D48)

// Signature Classipod selection gradient (from ClassipodTheme.kt)
private val ClassipodSelectTop = Color(0xFF3EABE3)
private val ClassipodSelectBottom = Color(0xFF339CDD)

private data class ClassipodColorway(
    val name: String,
    val frameTop: Color,
    val frameBottom: Color,
    val wheelRingTop: Color,
    val wheelRingBottom: Color,
    val wheelCenterTop: Color,
    val wheelCenterBottom: Color,
    val glyph: Color,
    val dark: Boolean
)

private val CLASSIPOD_COLORWAYS = listOf(
    ClassipodColorway(
        "Silver",
        Color(0xFFF2F2F2), Color(0xFFADADAD),
        Color(0xFFE1E1E1), Color(0xFFB1B1B0),
        Color(0xFFE1E1E1), Color(0xFFB1B1B0),
        Color(0xFF8793A0), false
    ),
    ClassipodColorway(
        "Black",
        Color(0xFF939295), Color(0xFF262527),
        Color(0xFF676467), Color(0xFF282829),
        Color(0xFF676467), Color(0xFF282829),
        Color(0xFFB9B9BD), true
    ),
    ClassipodColorway(
        "Red",
        Color(0xFFE74954), Color(0xFF7C0015),
        Color(0xFFFF5F6D), Color(0xFF9A001F),
        Color(0xFFFF5F6D), Color(0xFF9A001F),
        Color(0xFFF7F7F2), true
    ),
    ClassipodColorway(
        "Blue",
        Color(0xFF9FD3FF), Color(0xFF0F4C9A),
        Color(0xFF4D8FE6), Color(0xFF1C4F9A),
        Color(0xFF4D8FE6), Color(0xFF1C4F9A),
        Color(0xFFF8FCFF), true
    ),
    ClassipodColorway(
        "Purple",
        Color(0xFFE6C9FF), Color(0xFF6A1B9A),
        Color(0xFFF3DFFF), Color(0xFFB04CCC),
        Color(0xFFF3DFFF), Color(0xFFB04CCC),
        Color(0xFFF7F7F2), true
    ),
    ClassipodColorway(
        "Green",
        Color(0xFFE0FF97), Color(0xFF0E5C2A),
        Color(0xFFC8FF6E), Color(0xFF0E5C2A),
        Color(0xFFC8FF6E), Color(0xFF0E5C2A),
        Color(0xFFF7F7F2), true
    ),
    ClassipodColorway(
        "Gold",
        Color(0xFFFFF3C3), Color(0xFFB27700),
        Color(0xFFFFE28C), Color(0xFFD08900),
        Color(0xFFFFE28C), Color(0xFFD08900),
        Color(0xFFF7F7F2), true
    ),
    ClassipodColorway(
        "Orange",
        Color(0xFFFFE7B6), Color(0xFFE37400),
        Color(0xFFFFE2A1), Color(0xFFF59A28),
        Color(0xFFFFE2A1), Color(0xFFF59A28),
        Color(0xFFE06600), false
    )
)

private enum class ClassipodScreen {
    MENU,
    TRACKS,
    NOW_PLAYING,
    COVER_FLOW
}

/**
 * Auris visual-parity experience:
 * - Modern Mode: OLED black canvas, Honest Lossless / NerdStats telemetry with explicit
 *   bit-exact verdict, 5-stage Audio Pipeline Inspector dialog, and perspective Cover Flow deck.
 * - Classipod Mode: Authentic iPod Classic shell with 8 metallic colorways, light/dark LCD,
 *   signature blue selection gradient, interactive sub-screens, and tactile Click-Wheel.
 */
object AurisExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.AURIS)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings

        val playbackState by player.playbackState.collectAsState()
        val eqState by player.equalizerState.collectAsState()
        val dacState by player.usbDacState.collectAsState()
        val activeDevice by player.activeOutputDevice.collectAsState()
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)

        var classipodMode by rememberSaveable { mutableStateOf(false) }
        var showPipeline by rememberSaveable { mutableStateOf(false) }
        var colorwayIndex by rememberSaveable { mutableIntStateOf(0) }
        var lcdDark by rememberSaveable { mutableStateOf(false) }
        var classipodScreen by rememberSaveable { mutableStateOf(ClassipodScreen.MENU) }
        var menuIdx by rememberSaveable { mutableIntStateOf(0) }
        var trackIdx by rememberSaveable { mutableIntStateOf(0) }

        val catalog = allTracks.ifEmpty { data.demoTracks }
        val colorway = CLASSIPOD_COLORWAYS[colorwayIndex.coerceIn(0, CLASSIPOD_COLORWAYS.lastIndex)]
        val eqActive = eqState.enabled && !dacState.bitPerfectActive
        val loudnessActive = settings.replayGainEnabled && !dacState.bitPerfectActive
        val spatialActive = eqState.virtualizerStrength > 0.01f && !dacState.bitPerfectActive

        val bitExactVerdict = remember(dacState.bitPerfectActive, loudnessActive, eqActive, spatialActive, activeDevice?.name) {
            when {
                loudnessActive -> "No — loudness normalization"
                eqActive -> "No — equalizer"
                spatialActive -> "No — spatial audio"
                dacState.bitPerfectActive -> "Yes (${activeDevice?.name ?: "USB DAC direct"})"
                else -> "No — shared OS mixer"
            }
        }

        val isBitExact = bitExactVerdict.startsWith("Yes")

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AurisBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Auris",
                            color = AurisTextPrimary,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = (-0.7).sp
                            )
                        )
                        Text(
                            text = if (classipodMode) "Classipod · ${colorway.name}" else "Honest Lossless · Audio Pipeline",
                            color = AurisTextSecondary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .heightIn(min = 36.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (classipodMode) AurisTextPrimary else AurisSurfaceVariant)
                                .border(1.dp, if (classipodMode) AurisTextPrimary else AurisOutline, RoundedCornerShape(50))
                                .clickable { classipodMode = !classipodMode }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (classipodMode) "Modern" else "Classipod",
                                color = if (classipodMode) AurisBlack else AurisTextPrimary,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                        IconButton(
                            onClick = context.onOpenExperienceSettings,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = "Switch experience",
                                tint = AurisTextPrimary
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = classipodMode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "aurisModeSwitch"
                ) { inClassipod ->
                    if (inClassipod) {
                        ClassipodShell(
                            colorway = colorway,
                            lcdDark = lcdDark,
                            screen = classipodScreen,
                            menuIdx = menuIdx,
                            trackIdx = trackIdx,
                            catalog = catalog,
                            currentTrack = playbackState.currentTrack,
                            isPlaying = playbackState.isPlaying,
                            positionMs = playbackState.positionMs,
                            durationMs = playbackState.durationMs,
                            onToggleLcdTheme = { lcdDark = !lcdDark },
                            onSelectColorway = { colorwayIndex = it },
                            onMenuPress = {
                                classipodScreen = when (classipodScreen) {
                                    ClassipodScreen.MENU -> ClassipodScreen.MENU
                                    else -> ClassipodScreen.MENU
                                }
                            },
                            onPrevPress = {
                                when (classipodScreen) {
                                    ClassipodScreen.MENU -> menuIdx = if (menuIdx > 0) menuIdx - 1 else 3
                                    ClassipodScreen.TRACKS, ClassipodScreen.COVER_FLOW -> {
                                        trackIdx = if (trackIdx > 0) trackIdx - 1 else (catalog.size - 1).coerceAtLeast(0)
                                    }
                                    ClassipodScreen.NOW_PLAYING -> player.skipPrevious()
                                }
                            },
                            onNextPress = {
                                when (classipodScreen) {
                                    ClassipodScreen.MENU -> menuIdx = (menuIdx + 1) % 4
                                    ClassipodScreen.TRACKS, ClassipodScreen.COVER_FLOW -> {
                                        trackIdx = if (catalog.isNotEmpty()) (trackIdx + 1) % catalog.size else 0
                                    }
                                    ClassipodScreen.NOW_PLAYING -> player.skipNext()
                                }
                            },
                            onPlayPausePress = player::togglePlayPause,
                            onOkPress = {
                                when (classipodScreen) {
                                    ClassipodScreen.MENU -> when (menuIdx) {
                                        0 -> classipodScreen = ClassipodScreen.NOW_PLAYING
                                        1 -> classipodScreen = ClassipodScreen.COVER_FLOW
                                        2 -> classipodScreen = ClassipodScreen.TRACKS
                                        3 -> showPipeline = true
                                    }
                                    ClassipodScreen.TRACKS, ClassipodScreen.COVER_FLOW -> {
                                        catalog.getOrNull(trackIdx)?.let {
                                            player.playTrack(it, catalog)
                                            classipodScreen = ClassipodScreen.NOW_PLAYING
                                        }
                                    }
                                    ClassipodScreen.NOW_PLAYING -> player.togglePlayPause()
                                }
                            },
                            onSelectMenuItem = { idx ->
                                menuIdx = idx
                                when (idx) {
                                    0 -> classipodScreen = ClassipodScreen.NOW_PLAYING
                                    1 -> classipodScreen = ClassipodScreen.COVER_FLOW
                                    2 -> classipodScreen = ClassipodScreen.TRACKS
                                    3 -> showPipeline = true
                                }
                            },
                            onPlayTrack = { idx, t ->
                                trackIdx = idx
                                player.playTrack(t, catalog)
                                classipodScreen = ClassipodScreen.NOW_PLAYING
                            }
                        )
                    } else {
                        AurisModernDashboard(
                            catalog = catalog,
                            currentTrack = playbackState.currentTrack,
                            isPlaying = playbackState.isPlaying,
                            fidelity = playbackState.audioFidelity,
                            activeRouteName = activeDevice?.name ?: "Phone Speaker",
                            bitExactVerdict = bitExactVerdict,
                            isBitExact = isBitExact,
                            onInspectPipeline = { showPipeline = true },
                            onPlayTrack = { t -> player.playTrack(t, catalog) },
                            onTogglePlayPause = player::togglePlayPause,
                            onSkipNext = player::skipNext
                        )
                    }
                }
            }
        }

        if (showPipeline) {
            AurisPipelineDialog(
                fidelity = playbackState.audioFidelity,
                activeRouteName = activeDevice?.name ?: "System Output",
                bitPerfectActive = dacState.bitPerfectActive,
                eqActive = eqActive,
                loudnessActive = loudnessActive,
                spatialActive = spatialActive,
                bitExactVerdict = bitExactVerdict,
                isBitExact = isBitExact,
                onDismiss = { showPipeline = false }
            )
        }
    }
}

@Composable
private fun AurisModernDashboard(
    catalog: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    fidelity: AudioFidelityScore?,
    activeRouteName: String,
    bitExactVerdict: String,
    isBitExact: Boolean,
    onInspectPipeline: () -> Unit,
    onPlayTrack: (Track) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Honest Lossless / NerdStats Card
        item(key = "telemetry") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(AurisSurface)
                    .border(1.dp, AurisOutline, RoundedCornerShape(22.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "HONEST LOSSLESS TELEMETRY",
                            color = AurisTextSecondary,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        )
                        Text(
                            text = if (fidelity != null) {
                                "${fidelity.codec.displayName} · ${"%.1f".format(fidelity.sampleRateHz / 1000f)} kHz · ${fidelity.bitDepth}-bit"
                            } else {
                                "Awaiting active audio stream"
                            },
                            color = AurisTextPrimary,
                            style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    if (fidelity != null) {
                        FidelityBadge(tier = fidelity.tier, label = "${fidelity.totalScore}/100")
                    }
                }

                // Bit-Exact Verdict Pill (from Auris AudioPipelineDialog.kt)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isBitExact) AurisAccentEmerald.copy(alpha = 0.14f)
                            else AurisSurfaceVariant
                        )
                        .border(
                            1.dp,
                            if (isBitExact) AurisAccentEmerald.copy(alpha = 0.4f) else AurisOutline,
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Bit-Exact",
                        color = AurisTextSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = bitExactVerdict,
                        color = if (isBitExact) AurisAccentEmerald else AurisTextPrimary,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Route: $activeRouteName",
                        color = AurisTextSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        onClick = onInspectPipeline,
                        shape = RoundedCornerShape(50),
                        color = AurisTextPrimary
                    ) {
                        Text(
                            text = "Audio Pipeline",
                            color = AurisBlack,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // Cover Flow Deck
        item(key = "cover_flow") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cover Flow",
                    color = AurisTextPrimary,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    itemsIndexed(catalog, key = { _, t -> "cf_${t.id}" }) { idx, track ->
                        val active = currentTrack?.id == track.id
                        Column(
                            modifier = Modifier
                                .width(if (active) 168.dp else 142.dp)
                                .graphicsLayer {
                                    rotationY = if (active) 0f else if (idx % 2 == 0) 10f else -10f
                                    cameraDistance = 12f * density
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(AurisSurface)
                                .border(
                                    width = if (active) 1.5.dp else 1.dp,
                                    color = if (active) AurisAccentEmerald else AurisOutline,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable { onPlayTrack(track) }
                                .padding(10.dp)
                        ) {
                            ArtworkCard(
                                track = track,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().height(126.dp)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = track.title,
                                color = AurisTextPrimary,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.artist,
                                color = AurisTextSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Now Playing Mini Card
        if (currentTrack != null) {
            item(key = "mini_player") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AurisSurfaceVariant)
                        .border(1.dp, AurisOutline, RoundedCornerShape(18.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ArtworkCard(
                        track = currentTrack,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.size(48.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentTrack.title,
                            color = AurisTextPrimary,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = currentTrack.artist,
                            color = AurisTextSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = AurisTextPrimary
                        )
                    }
                    IconButton(onClick = onSkipNext, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next",
                            tint = AurisTextPrimary
                        )
                    }
                }
            }
        }

        // Library Header
        item(key = "lib_header") {
            Text(
                text = "Library",
                color = AurisTextPrimary,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        }

        items(catalog, key = { "auris_${it.id}" }) { t ->
            TrackRow(
                track = t,
                isCurrent = currentTrack?.id == t.id,
                isPlaying = isPlaying,
                onClick = { onPlayTrack(t) }
            )
        }
    }
}

@Composable
private fun ClassipodShell(
    colorway: ClassipodColorway,
    lcdDark: Boolean,
    screen: ClassipodScreen,
    menuIdx: Int,
    trackIdx: Int,
    catalog: List<Track>,
    currentTrack: Track?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    onToggleLcdTheme: () -> Unit,
    onSelectColorway: (Int) -> Unit,
    onMenuPress: () -> Unit,
    onPrevPress: () -> Unit,
    onNextPress: () -> Unit,
    onPlayPausePress: () -> Unit,
    onOkPress: () -> Unit,
    onSelectMenuItem: (Int) -> Unit,
    onPlayTrack: (Int, Track) -> Unit
) {
    val lcdBg = if (lcdDark) Color(0xFF121418) else Color(0xFFFFFFFF)
    val lcdBar = if (lcdDark) Color(0xFF1E2126) else Color(0xFFE8E8E8)
    val lcdText = if (lcdDark) Color(0xFFF2F2F2) else Color(0xFF000000)
    val lcdDim = if (lcdDark) Color(0xFF9AA0A6) else Color(0xFF6E6E6E)
    val lcdDivider = if (lcdDark) Color(0xFF2A2E34) else Color(0xFFD9D9D9)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Colorway & LCD Face Swatch Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CLASSIPOD_COLORWAYS.forEachIndexed { idx, cw ->
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(cw.frameTop, cw.frameBottom)))
                        .border(
                            width = if (cw.name == colorway.name) 2.dp else 1.dp,
                            color = if (cw.name == colorway.name) AurisTextPrimary else AurisOutline,
                            shape = CircleShape
                        )
                        .clickable { onSelectColorway(idx) }
                )
            }
            Spacer(Modifier.width(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AurisSurfaceVariant)
                    .border(1.dp, AurisOutline, RoundedCornerShape(50))
                    .clickable(onClick = onToggleLcdTheme)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (lcdDark) "Dark LCD" else "Light LCD",
                    color = AurisTextPrimary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        // Authentic iPod Classic Faceplate
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .shadow(16.dp, RoundedCornerShape(30.dp))
                .clip(RoundedCornerShape(30.dp))
                .background(Brush.verticalGradient(listOf(colorway.frameTop, colorway.frameBottom)))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(30.dp))
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // LCD Display
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(256.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(lcdBg)
                    .border(3.dp, Color(0xFF1F2937), RoundedCornerShape(10.dp))
            ) {
                // Status Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(lcdBar)
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (screen) {
                            ClassipodScreen.MENU -> "iPod"
                            ClassipodScreen.TRACKS -> "Songs"
                            ClassipodScreen.NOW_PLAYING -> "Now Playing"
                            ClassipodScreen.COVER_FLOW -> "Cover Flow"
                        },
                        color = lcdText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (isPlaying) "▶" else "⏸", color = lcdText, fontSize = 10.sp)
                        Canvas(modifier = Modifier.size(width = 18.dp, height = 10.dp)) {
                            drawRoundRect(color = lcdText, size = Size(size.width - 2f, size.height), cornerRadius = CornerRadius(2f, 2f))
                            drawRoundRect(color = AurisAccentEmerald, topLeft = Offset(2f, 2f), size = Size(size.width - 8f, size.height - 4f), cornerRadius = CornerRadius(1f, 1f))
                        }
                    }
                }
                HorizontalDivider(color = lcdDivider, thickness = 1.dp)

                // LCD Content
                when (screen) {
                    ClassipodScreen.MENU -> {
                        val items = listOf("Now Playing", "Cover Flow", "Songs (${catalog.size})", "Audio Pipeline")
                        Column(modifier = Modifier.fillMaxSize()) {
                            items.forEachIndexed { idx, label ->
                                val selected = idx == menuIdx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .then(
                                            if (selected) Modifier.background(Brush.verticalGradient(listOf(ClassipodSelectTop, ClassipodSelectBottom)))
                                            else Modifier
                                        )
                                        .clickable { onSelectMenuItem(idx) }
                                        .padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else lcdText,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                                    )
                                    Text("›", color = if (selected) Color.White else lcdDim, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                    ClassipodScreen.TRACKS -> {
                        val safeIdx = if (catalog.isEmpty()) 0 else trackIdx.coerceIn(0, catalog.lastIndex)
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            itemsIndexed(catalog, key = { _, t -> "lcd_${t.id}" }) { idx, track ->
                                val selected = idx == safeIdx
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(38.dp)
                                        .then(
                                            if (selected) Modifier.background(Brush.verticalGradient(listOf(ClassipodSelectTop, ClassipodSelectBottom)))
                                            else Modifier
                                        )
                                        .clickable { onPlayTrack(idx, track) }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${track.title} — ${track.artist}",
                                        color = if (selected) Color.White else lcdText,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                    ClassipodScreen.COVER_FLOW -> {
                        val safeIdx = if (catalog.isEmpty()) 0 else trackIdx.coerceIn(0, catalog.lastIndex)
                        val focal = catalog.getOrNull(safeIdx)
                        Column(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (focal != null) {
                                ArtworkCard(
                                    track = focal,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.size(126.dp).shadow(8.dp, RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(focal.title, color = lcdText, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1)
                                Text(focal.artist, color = lcdDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                    }
                    ClassipodScreen.NOW_PLAYING -> {
                        val track = currentTrack ?: catalog.firstOrNull()
                        val frac = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (track != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ArtworkCard(track = track, shape = RoundedCornerShape(6.dp), modifier = Modifier.size(96.dp))
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(track.title, color = lcdText, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(track.artist, color = lcdDim, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(track.album?.ifBlank { "Surf Library" } ?: "Surf Library", color = lcdDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                                    }
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(lcdBar)
                                        .border(1.dp, lcdDivider, RoundedCornerShape(3.dp))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(if (frac.isFinite()) frac else 0f)
                                            .fillMaxHeight()
                                            .background(Brush.verticalGradient(listOf(ClassipodSelectTop, ClassipodSelectBottom)))
                                    )
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(formatTime(positionMs), color = lcdText, style = MaterialTheme.typography.labelSmall.tabular())
                                    Text("-${formatTime((durationMs - positionMs).coerceAtLeast(0L))}", color = lcdDim, style = MaterialTheme.typography.labelSmall.tabular())
                                }
                            }
                        }
                    }
                }
            }

            // Authentic Metallic Click-Wheel
            Box(
                modifier = Modifier
                    .size(216.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(colorway.wheelRingTop, colorway.wheelRingBottom)))
                    .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "MENU",
                    color = colorway.glyph,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onMenuPress)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                )
                IconButton(
                    onClick = onPrevPress,
                    modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = colorway.glyph)
                }
                IconButton(
                    onClick = onNextPress,
                    modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = colorway.glyph)
                }
                IconButton(
                    onClick = onPlayPausePress,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play/Pause",
                        tint = colorway.glyph
                    )
                }
                // Center Select Button
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(colorway.wheelCenterTop, colorway.wheelCenterBottom)))
                        .border(1.dp, Color.Black.copy(alpha = 0.18f), CircleShape)
                        .clickable(onClick = onOkPress),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "OK",
                        color = colorway.glyph,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}

@Composable
private fun AurisPipelineDialog(
    fidelity: AudioFidelityScore?,
    activeRouteName: String,
    bitPerfectActive: Boolean,
    eqActive: Boolean,
    loudnessActive: Boolean,
    spatialActive: Boolean,
    bitExactVerdict: String,
    isBitExact: Boolean,
    onDismiss: () -> Unit
) {
    data class Stage(val icon: ImageVector, val title: String, val detail: String, val exact: Boolean)

    val stages = listOf(
        Stage(
            Icons.Rounded.Memory,
            "1. Decoder",
            fidelity?.let { "${it.codec.displayName} · ${"%.1f".format(it.sampleRateHz / 1000f)} kHz · ${it.bitDepth}-bit" }
                ?: "Media3 ExoPlayer (PCM Float32)",
            true
        ),
        Stage(
            Icons.Rounded.Tune,
            "2. Resampler",
            if (bitPerfectActive) "Bypassed (direct USB DAC rate)" else "Android OS Mixer (48 kHz)",
            bitPerfectActive
        ),
        Stage(
            Icons.Rounded.GraphicEq,
            "3. DSP / Equalizer",
            buildList {
                if (eqActive) add("10-Band EQ")
                if (loudnessActive) add("ReplayGain")
                if (spatialActive) add("Spatial Audio")
            }.ifEmpty { listOf("All stages idle") }.joinToString(" · "),
            !eqActive && !loudnessActive && !spatialActive
        ),
        Stage(
            Icons.AutoMirrored.Rounded.VolumeUp,
            "4. Output Device",
            activeRouteName,
            bitPerfectActive
        ),
        Stage(
            Icons.Rounded.GraphicEq,
            "5. Bit-Exact Verdict",
            bitExactVerdict,
            isBitExact
        )
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AurisSurface,
        title = {
            Column {
                Text("Audio Pipeline", color = AurisTextPrimary, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text("Live signal path inspection", color = AurisTextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                stages.forEachIndexed { idx, st ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (st.exact && idx == stages.lastIndex) AurisAccentEmerald.copy(alpha = 0.14f) else AurisSurfaceVariant)
                            .border(1.dp, if (st.exact && idx == stages.lastIndex) AurisAccentEmerald.copy(alpha = 0.4f) else AurisOutline, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = st.icon,
                            contentDescription = null,
                            tint = if (st.exact) AurisAccentEmerald else AurisTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(st.title, color = AurisTextPrimary, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold))
                            Text(st.detail, color = if (idx == stages.lastIndex && st.exact) AurisAccentEmerald else AurisTextSecondary, style = MaterialTheme.typography.bodySmall.tabular())
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = AurisTextPrimary, fontWeight = FontWeight.Bold)
            }
        }
    )
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
