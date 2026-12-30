package com.surf.music.experiences.simpmusic

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.core.rust.LyricsEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.WavySeekBar
import com.surf.music.ui.components.formatCompactCount
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.lyrics.SyncedLyricsPanel
import com.surf.music.ui.theme.tabular

private enum class SimpTab(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Library"),
    EQ("EQ")
}

private val SimpAccent = Color(0xFF1DB954)
private val SimpBg = Color(0xFF0A0F0C)
private val SimpCard = Color(0xFF141D17)

/**
 * SimpMusic-inspired experience: M3 Expressive / Spotify layout with WavySeekBar,
 * SoundCloud-style waveform bar preview, SponsorBlock/RYD spotlight card,
 * quick lyrics/romanization bar, and instant 10-band EQ preset switcher.
 */
object SimpMusicExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.SIMPMUSIC)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings

        val playbackState by player.playbackState.collectAsState()
        val lyrics by player.lyrics.collectAsState()
        val sponsorSegments by player.sponsorSegments.collectAsState()
        val voteInfo by player.voteInfo.collectAsState()
        val visualizerBands by player.visualizerBands.collectAsState()
        val eqState by player.equalizerState.collectAsState()
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)
        val likedTracks by data.libraryRepository.likedTracks.collectAsState(initial = emptyList())

        var tab by rememberSaveable { mutableStateOf(SimpTab.HOME) }
        var searchQuery by rememberSaveable { mutableStateOf("") }
        var showLyricsSheet by rememberSaveable { mutableStateOf(false) }

        BackHandler(enabled = showLyricsSheet) { showLyricsSheet = false }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SimpBg)
        ) {
            if (showLyricsSheet) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("SimpMusic Lyrics", color = SimpAccent, style = MaterialTheme.typography.titleLarge)
                        GlassChip(label = "Close", selected = false, onClick = { showLyricsSheet = false })
                    }
                    SyncedLyricsPanel(
                        lyrics = lyrics,
                        track = playbackState.currentTrack,
                        positionMs = playbackState.positionMs,
                        style = settings.lyricsStyle,
                        showTranslation = settings.showTranslations,
                        showRomanization = settings.showRomanization,
                        onSelectStyle = { st -> context.onUpdateSettings { it.copy(lyricsStyle = st) } },
                        onToggleTranslation = { context.onUpdateSettings { it.copy(showTranslations = !it.showTranslations) } },
                        onSeekTo = player::seekTo,
                        onRefresh = { player.refreshLyrics(true) },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                ) {
                    // Header bar with Experience Switcher button
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "SimpMusic",
                                color = SimpAccent,
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.ExtraBold)
                            )
                            Text(
                                text = "Expressive · Wavy Seek · SponsorBlock",
                                color = Color(0xFF9EB5A6),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = context.onOpenExperienceSettings, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = SimpAccent)
                        }
                    }

                    // Main tab content
                    Box(modifier = Modifier.weight(1f)) {
                        when (tab) {
                            SimpTab.HOME -> {
                                val activeTrack = playbackState.currentTrack
                                val activeLine = remember(lyrics, playbackState.positionMs) {
                                    val idx = LyricsEngine.findActiveLineIndex(lyrics, playbackState.positionMs)
                                    lyrics.lines.getOrNull(idx)?.text
                                }
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    // Hero M3 Expressive Player Card with WavySeekBar & SoundCloud-style waveform
                                    if (activeTrack != null) {
                                        item {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(24.dp))
                                                    .background(SimpCard)
                                                    .padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    ArtworkCard(track = activeTrack, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(60.dp))
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(activeTrack.title, color = Color.White, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(activeTrack.artist, color = Color(0xFF9EB5A6), style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                                        playbackState.audioFidelity?.let {
                                                            Spacer(Modifier.height(4.dp))
                                                            FidelityBadge(tier = it.tier, label = "${it.tier.badgeText} · ${it.totalScore}")
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = player::togglePlayPause,
                                                        modifier = Modifier
                                                            .size(48.dp)
                                                            .clip(CircleShape)
                                                            .background(SimpAccent)
                                                    ) {
                                                        Icon(
                                                            if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                            contentDescription = "Play/Pause",
                                                            tint = Color(0xFF06150B)
                                                        )
                                                    }
                                                    IconButton(onClick = player::skipNext, modifier = Modifier.size(48.dp)) {
                                                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White)
                                                    }
                                                }

                                                // SoundCloud-style waveform bar preview
                                                Canvas(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(34.dp)
                                                ) {
                                                    val n = visualizerBands.size.coerceAtLeast(1)
                                                    val gap = 3.dp.toPx()
                                                    val bw = ((size.width - gap * (n - 1)) / n).coerceAtLeast(2f)
                                                    val prog = if (playbackState.durationMs > 0L) (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) else 0f
                                                    for (i in 0 until n) {
                                                        val raw = visualizerBands[i]
                                                        val amp = if (raw.isFinite()) raw.coerceIn(0.18f, 1f) else 0.18f
                                                        val bh = size.height * amp
                                                        val x = i * (bw + gap)
                                                        val passed = (i.toFloat() / n) <= prog
                                                        drawRoundRect(
                                                            color = if (passed) SimpAccent else Color(0xFF334A3B),
                                                            topLeft = Offset(x, (size.height - bh) / 2f),
                                                            size = Size(bw, bh),
                                                            cornerRadius = CornerRadius(bw / 2f, bw / 2f)
                                                        )
                                                    }
                                                }

                                                // WavySeekBar scrubber
                                                val progress = if (playbackState.durationMs > 0L) (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) else 0f
                                                val buf = if (playbackState.durationMs > 0L) (playbackState.bufferedPositionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) else 0f
                                                WavySeekBar(
                                                    progress = progress,
                                                    bufferedProgress = buf,
                                                    isPlaying = playbackState.isPlaying,
                                                    durationMs = playbackState.durationMs,
                                                    sponsorSegments = sponsorSegments,
                                                    activeColor = SimpAccent,
                                                    inactiveColor = Color(0xFF28382E),
                                                    bufferedColor = Color(0xFF476252),
                                                    sponsorColor = Color(0xFFFBBF24),
                                                    onSeekToFraction = { f -> player.seekTo((f * playbackState.durationMs).toLong()) }
                                                )
                                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                    Text(formatDurationMs(playbackState.positionMs), color = Color(0xFF9EB5A6), style = MaterialTheme.typography.labelSmall.tabular())
                                                    Text(formatDurationMs(playbackState.durationMs), color = Color(0xFF9EB5A6), style = MaterialTheme.typography.labelSmall.tabular())
                                                }

                                                // Quick Lyrics + Romanization Bar
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color(0xFF0E1611))
                                                        .clickable { showLyricsSheet = true }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = SimpAccent, modifier = Modifier.size(18.dp))
                                                    Text(
                                                        text = activeLine ?: "Tap to open synced lyrics & romanization",
                                                        color = Color.White,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // SponsorBlock & RYD Spotlight Card
                                    item {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(16.dp))
                                                .background(SimpCard)
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("SponsorBlock Shield", color = Color.White, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = if (sponsorSegments.isEmpty()) "Watching intros, sponsors & outros" else "${sponsorSegments.size} segments auto-skipped",
                                                    color = Color(0xFF9EB5A6),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            }
                                            if (voteInfo != null) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Rounded.ThumbUp, contentDescription = null, tint = SimpAccent, modifier = Modifier.size(16.dp))
                                                    Text(formatCompactCount(voteInfo!!.likes), color = Color.White, style = MaterialTheme.typography.labelSmall.tabular())
                                                    Icon(Icons.Rounded.ThumbDown, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                                                    Text(formatCompactCount(voteInfo!!.dislikes), color = Color.White, style = MaterialTheme.typography.labelSmall.tabular())
                                                }
                                            }
                                        }
                                    }

                                    // Mood Chips
                                    item {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            data.defaultMoods.forEach { mood ->
                                                GlassChip(label = mood.label, selected = false, onClick = {
                                                    searchQuery = mood.label
                                                    tab = SimpTab.SEARCH
                                                })
                                            }
                                        }
                                    }

                                    item {
                                        Text("Quick Picks", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                    }
                                    items(allTracks.ifEmpty { data.demoTracks }, key = { "simp_${it.id}" }) { track ->
                                        TrackRow(
                                            track = track,
                                            isCurrent = playbackState.currentTrack?.id == track.id,
                                            isPlaying = playbackState.isPlaying,
                                            onClick = { player.playTrack(track, allTracks.ifEmpty { data.demoTracks }) }
                                        )
                                    }
                                }
                            }

                            SimpTab.SEARCH -> {
                                val pool = allTracks.ifEmpty { data.demoTracks }
                                val results = remember(searchQuery, pool) {
                                    if (searchQuery.isBlank()) pool else FuzzySearchEngine.rankTracks(searchQuery, pool)
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Search SimpMusic catalog…") },
                                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = SimpAccent) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        items(results, key = { "simps_${it.id}" }) { track ->
                                            TrackRow(
                                                track = track,
                                                isCurrent = playbackState.currentTrack?.id == track.id,
                                                isPlaying = playbackState.isPlaying,
                                                onClick = { player.playTrack(track, results) }
                                            )
                                        }
                                    }
                                }
                            }

                            SimpTab.LIBRARY -> {
                                val list = likedTracks.ifEmpty { allTracks.ifEmpty { data.demoTracks } }
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    item {
                                        Text("Your Library (${list.size})", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                        Spacer(Modifier.height(6.dp))
                                    }
                                    items(list, key = { "simpl_${it.id}" }) { track ->
                                        TrackRow(
                                            track = track,
                                            isCurrent = playbackState.currentTrack?.id == track.id,
                                            isPlaying = playbackState.isPlaying,
                                            onClick = { player.playTrack(track, list) }
                                        )
                                    }
                                }
                            }

                            SimpTab.EQ -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text("10-Band EQ Presets", color = Color.White, style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = "Active: ${eqState.preset.label} · ${if (eqState.enabled) "ON" else "BYPASSED"}",
                                        color = SimpAccent,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        EqPreset.entries.forEach { preset ->
                                            GlassChip(
                                                label = preset.label,
                                                selected = eqState.preset == preset,
                                                onClick = {
                                                    player.setEqEnabled(true)
                                                    player.selectEqPreset(preset)
                                                }
                                            )
                                        }
                                    }
                                    GlassChip(
                                        label = if (eqState.enabled) "Disable EQ" else "Enable EQ",
                                        selected = eqState.enabled,
                                        onClick = { player.setEqEnabled(!eqState.enabled) }
                                    )
                                }
                            }
                        }
                    }

                    // Bottom bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .background(Color(0xFF0E1611))
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        val icons = listOf(Icons.Rounded.Home, Icons.Rounded.Search, Icons.Rounded.LibraryMusic, Icons.Rounded.GraphicEq)
                        SimpTab.entries.forEachIndexed { idx, entry ->
                            val selected = tab == entry
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { tab = entry }
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(icons[idx], contentDescription = entry.label, tint = if (selected) SimpAccent else Color(0xFF8AA393))
                                Text(entry.label, color = if (selected) SimpAccent else Color(0xFF8AA393), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
