package com.surf.music.experiences.bitchord

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.ListeningStats
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.rust.LyricsEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.lyrics.SyncedLyricsPanel
import com.surf.music.ui.theme.ArtworkPalette
import com.surf.music.ui.theme.MeshGradientBackground
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular

private val BitChordRed = Color(0xFFFA2D48)

/**
 * BitChord-inspired Apple Music experience:
 * Large bold editorial headers, animated artwork mesh gradient backdrop,
 * spring-scaled artwork, thin scrubber, held-note glow lyrics preview,
 * Play/Pause morph, and clean Replay highlight.
 */
object BitChordExperience : ExperienceModule {
    override val descriptor: ExperienceDescriptor =
        ExperienceRegistry.descriptorFor(PlayerExperience.BITCHORD)

    @Composable
    override fun Content(context: ExperienceContext) {
        val player = context.player
        val data = context.data
        val settings = context.settings

        val playbackState by player.playbackState.collectAsState()
        val lyrics by player.lyrics.collectAsState()
        val stats by data.libraryRepository.listeningStats.collectAsState(initial = ListeningStats())
        val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)

        var showLyrics by rememberSaveable { mutableStateOf(false) }
        val catalog = allTracks.ifEmpty { data.demoTracks }
        val track = playbackState.currentTrack
        val palette = remember(track?.id) { ArtworkPalette.fromTrack(track) }

        val artScale by animateFloatAsState(
            targetValue = if (playbackState.isPlaying) 1.0f else 0.90f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
            label = "bcArtScale"
        )

        Box(modifier = Modifier.fillMaxSize()) {
            MeshGradientBackground(palette = palette, intensity = 0.75f)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Listen Now",
                        color = Color.White,
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = context.onOpenExperienceSettings, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch experience", tint = Color.White)
                    }
                }

                if (showLyrics && track != null) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Synced Lyrics", color = BitChordRed, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Done",
                                color = Color.White,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { showLyrics = false }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        SyncedLyricsPanel(
                            lyrics = lyrics,
                            track = track,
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
                    val activeLine = remember(lyrics, playbackState.positionMs) {
                        lyrics.lines.getOrNull(LyricsEngine.findActiveLineIndex(lyrics, playbackState.positionMs))?.text
                    }
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (track != null) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlass(RoundedCornerShape(28.dp), strong = true)
                                        .padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ArtworkCard(
                                        track = track,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .size(200.dp)
                                            .scale(artScale)
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(track.title, color = Color.White, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(track.artist, color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodyLarge)
                                    }
                                    // Held-note glow lyrics preview
                                    Text(
                                        text = activeLine ?: "Tap to reveal time-synced lyrics",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            shadow = Shadow(color = BitChordRed.copy(alpha = 0.65f), blurRadius = 16f)
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable { showLyrics = true }
                                    )

                                    val prog = if (playbackState.durationMs > 0L) (playbackState.positionMs.toFloat() / playbackState.durationMs).coerceIn(0f, 1f) else 0f
                                    Slider(
                                        value = prog,
                                        onValueChange = { f -> player.seekTo((f * playbackState.durationMs).toLong()) },
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                        )
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(formatDurationMs(playbackState.positionMs), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall.tabular())
                                        Text(formatDurationMs(playbackState.durationMs), color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall.tabular())
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                        IconButton(onClick = player::skipPrevious, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(30.dp))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(58.dp)
                                                .clip(CircleShape)
                                                .background(BitChordRed)
                                                .clickable(onClick = player::togglePlayPause),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            AnimatedContent(
                                                targetState = playbackState.isPlaying,
                                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                                label = "bcPlayMorph"
                                            ) { playing ->
                                                Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color.White, modifier = Modifier.size(32.dp))
                                            }
                                        }
                                        IconButton(onClick = player::skipNext, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(30.dp))
                                        }
                                        IconButton(onClick = { showLyrics = true }, modifier = Modifier.size(48.dp)) {
                                            Icon(Icons.Rounded.Lyrics, contentDescription = "Open lyrics", tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }

                        // Replay highlight card
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(BitChordRed.copy(alpha = 0.22f))
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("BitChord Replay", color = Color.White, style = MaterialTheme.typography.titleMedium)
                                    Text("${stats.totalTracksPlayed} plays · ${formatDurationMs(stats.totalListeningTimeMs)}", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall.tabular())
                                }
                                Text("${stats.averageFidelityScore}/100", color = BitChordRed, style = MaterialTheme.typography.titleLarge.tabular())
                            }
                        }

                        item { Text("Top Picks", color = Color.White, style = MaterialTheme.typography.titleLarge) }
                        items(catalog, key = { "bc_${it.id}" }) { t ->
                            TrackRow(
                                track = t,
                                isCurrent = playbackState.currentTrack?.id == t.id,
                                isPlaying = playbackState.isPlaying,
                                onClick = { player.playTrack(t, catalog) }
                            )
                        }
                    }
                }
            }
        }
    }
}
