package com.surf.music.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.Album
import com.surf.music.core.model.Artist
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.Track
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.ui.components.ArtworkCard
import com.surf.music.ui.components.FidelityBadge
import com.surf.music.ui.components.SectionHeader
import com.surf.music.ui.components.formatDurationMs
import com.surf.music.ui.theme.ArtworkPalette
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import com.surf.music.ui.theme.tabular
import com.surf.music.ui.theme.tvFocusHighlight

sealed interface DetailPayload {
    val id: String
    val title: String
    val subtitle: String
    val tracks: List<Track>

    data class AlbumDetail(val album: Album) : DetailPayload {
        override val id: String get() = "album_${album.id}"
        override val title: String get() = album.title
        override val subtitle: String get() = buildString {
            append(album.artist)
            album.year?.let { append(" · $it") }
            val count = album.trackCount.takeIf { it > 0 } ?: album.tracks.size
            if (count > 0) append(" · $count tracks")
        }
        override val tracks: List<Track> get() = album.tracks
    }

    data class ArtistDetail(val artist: Artist) : DetailPayload {
        override val id: String get() = "artist_${artist.id}"
        override val title: String get() = artist.name
        override val subtitle: String get() = buildString {
            artist.monthlyListeners?.let { append(it) }
                ?: artist.subscriberCount?.let { append("$it subscribers") }
                ?: append("Artist")
            if (artist.topTracks.isNotEmpty()) append(" · ${artist.topTracks.size} top tracks")
        }
        override val tracks: List<Track> get() = artist.topTracks
    }

    data class PlaylistDetail(val playlist: Playlist) : DetailPayload {
        override val id: String get() = "playlist_${playlist.id}"
        override val title: String get() = playlist.title
        override val subtitle: String get() = buildString {
            append(playlist.author)
            val count = playlist.trackCount.takeIf { it > 0 } ?: playlist.tracks.size
            if (count > 0) append(" · $count songs")
        }
        override val tracks: List<Track> get() = playlist.tracks
    }
}

@Composable
fun DetailScreen(
    payload: DetailPayload,
    relatedTracks: List<Track>,
    playbackState: PlaybackState,
    onBack: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onDownloadAll: (List<Track>) -> Unit,
    onShare: (String) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    val listState = rememberLazyListState()
    var isHeaderLiked by rememberSaveable(payload.id) { mutableStateOf(false) }

    val seedTrack = remember(payload) { payload.tracks.firstOrNull() }
    val palette = remember(seedTrack?.id, payload.title) { ArtworkPalette.fromTrack(seedTrack) }
    val totalDurationMs = remember(payload.tracks) { payload.tracks.sumOf { it.durationMs } }
    val isArtist = payload is DetailPayload.ArtistDetail

    val headerParallax by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset * 0.42f
            } else {
                180f
            }
        }
    }
    val headerAlpha by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                (1f - listState.firstVisibleItemScrollOffset / 520f).coerceIn(0.25f, 1f)
            } else {
                0.25f
            }
        }
    }

    val kindLabel = when (payload) {
        is DetailPayload.AlbumDetail -> if (payload.album.isSingle) "SINGLE" else "ALBUM"
        is DetailPayload.ArtistDetail -> "ARTIST"
        is DetailPayload.PlaylistDetail -> "PLAYLIST"
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Dynamic dominant-color gradient backdrop at top
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(380.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.primary.copy(alpha = if (colors.isDark) 0.58f else 0.34f),
                            palette.secondary.copy(alpha = if (colors.isDark) 0.28f else 0.14f),
                            Color.Transparent
                        )
                    )
                )
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = bottomPadding,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top back row
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.textPrimary
                        )
                    }
                    Text(
                        text = kindLabel,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(
                        onClick = { onShare("${payload.title} — ${payload.subtitle} on Surf") },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share",
                            tint = colors.textPrimary
                        )
                    }
                }
            }

            // Parallax Artwork Header
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .graphicsLayer {
                            translationY = headerParallax
                            alpha = headerAlpha
                        },
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ArtworkCard(
                        track = seedTrack,
                        shape = if (isArtist) CircleShape else RoundedCornerShape(22.dp),
                        modifier = Modifier.size(if (isArtist) 176.dp else 196.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = payload.title,
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(payload.subtitle)
                            if (totalDurationMs > 0L) append(" · ${formatDurationMs(totalDurationMs)}")
                        },
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium.tabular(),
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    if (payload is DetailPayload.PlaylistDetail && !payload.playlist.description.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = payload.playlist.description.orEmpty(),
                            color = colors.textTertiary,
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Primary Action Bar: Play, Shuffle, Radio, Like, Download All
            item {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { payload.tracks.firstOrNull()?.let { onPlayTrack(it, payload.tracks) } },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = if (colors.isDark) Color(0xFF041016) else Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play", style = MaterialTheme.typography.titleSmall)
                    }
                    Button(
                        onClick = {
                            val shuffled = payload.tracks.shuffled()
                            shuffled.firstOrNull()?.let { onPlayTrack(it, shuffled) }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.glassFillStrong,
                            contentColor = colors.textPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Shuffle", style = MaterialTheme.typography.titleSmall)
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .liquidGlass(RoundedCornerShape(20.dp)),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DetailQuickAction(
                        icon = Icons.Rounded.Radio,
                        label = "Radio",
                        tint = colors.textPrimary,
                        onClick = {
                            val queue = (payload.tracks + relatedTracks).distinctBy { it.id }.shuffled()
                            queue.firstOrNull()?.let { onPlayTrack(it, queue) }
                        }
                    )
                    DetailQuickAction(
                        icon = if (isHeaderLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = if (isHeaderLiked) "Liked" else "Like",
                        tint = if (isHeaderLiked) colors.danger else colors.textPrimary,
                        onClick = { isHeaderLiked = !isHeaderLiked }
                    )
                    DetailQuickAction(
                        icon = Icons.Rounded.Download,
                        label = "Download",
                        tint = colors.textPrimary,
                        onClick = { onDownloadAll(payload.tracks) }
                    )
                    DetailQuickAction(
                        icon = Icons.Rounded.Share,
                        label = "Share",
                        tint = colors.textPrimary,
                        onClick = { onShare("${payload.title} — ${payload.subtitle} on Surf") }
                    )
                }
            }

            // Numbered Tracklist
            if (payload.tracks.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(6.dp))
                    SectionHeader(
                        title = if (isArtist) "Popular Songs" else "Tracks",
                        subtitle = "${payload.tracks.size} items"
                    )
                }

                itemsIndexed(payload.tracks, key = { idx, t -> "${payload.id}_${t.id}_$idx" }) { index, track ->
                    val isCurrent = playbackState.currentTrack?.id == track.id
                    val fidelity = remember(track.id, track.codec, track.bitrateKbps, track.sampleRateHz, track.bitDepth) {
                        AudioFidelityEngine.score(track)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .tvFocusHighlight(RoundedCornerShape(14.dp))
                            .background(if (isCurrent) colors.accentSoft else Color.Transparent)
                            .clickable { onPlayTrack(track, payload.tracks) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.width(30.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCurrent) {
                                Icon(
                                    imageVector = if (playbackState.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playbackState.isPlaying) "Playing" else "Paused",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Text(
                                    text = "${index + 1}",
                                    color = colors.textTertiary,
                                    style = MaterialTheme.typography.labelLarge.tabular()
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                color = if (isCurrent) colors.accent else colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (fidelity.tier != AudioQualityTier.STANDARD) {
                                    FidelityBadge(tier = fidelity.tier, label = fidelity.tier.badgeText)
                                }
                                Text(
                                    text = "${track.artist} · ${formatDurationMs(track.durationMs)}",
                                    color = colors.textSecondary,
                                    style = MaterialTheme.typography.bodySmall.tabular(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        IconButton(
                            onClick = { onToggleLike(track) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (track.isLiked) "Unlike" else "Like",
                                tint = if (track.isLiked) colors.danger else colors.textTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Artist Albums shelf
            if (payload is DetailPayload.ArtistDetail && payload.artist.albums.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(10.dp))
                    SectionHeader(title = "Albums & Singles")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(payload.artist.albums, key = { "artist_alb_${it.id}" }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(138.dp)
                                    .liquidGlass(RoundedCornerShape(16.dp))
                                    .clickable {
                                        album.tracks.firstOrNull()?.let { onPlayTrack(it, album.tracks) }
                                    }
                                    .padding(10.dp)
                            ) {
                                ArtworkCard(
                                    track = album.tracks.firstOrNull(),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(118.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(album.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(album.year?.toString() ?: "Album", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                    }
                }
            }

            // You Might Also Like row
            val suggestions = relatedTracks.filter { rel -> payload.tracks.none { it.id == rel.id } }
            if (suggestions.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(12.dp))
                    SectionHeader(title = "You Might Also Like", subtitle = "Recommended based on this collection")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(suggestions, key = { "rec_${it.id}" }) { track ->
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .liquidGlass(RoundedCornerShape(16.dp))
                                    .tvFocusHighlight(RoundedCornerShape(16.dp))
                                    .clickable { onPlayTrack(track, suggestions) }
                                    .padding(10.dp)
                            ) {
                                ArtworkCard(
                                    track = track,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(116.dp)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(track.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.artist, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailQuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = tint.copy(alpha = 0.88f), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
