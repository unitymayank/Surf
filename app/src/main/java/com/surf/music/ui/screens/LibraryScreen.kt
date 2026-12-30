package com.surf.music.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.SpotifySyncState
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass

private enum class LibraryTab(val label: String) {
    LIKED("Liked"),
    PLAYLISTS("Playlists"),
    LOCAL_HIRES("Local Hi-Res"),
    SPOTIFY("Spotify Sync"),
    HISTORY("History")
}

@Composable
fun LibraryScreen(
    allTracks: List<Track>,
    likedTracks: List<Track>,
    playlists: List<Playlist>,
    spotifySyncState: SpotifySyncState,
    playbackState: PlaybackState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onScanLocalHiRes: () -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp)
) {
    val colors = LocalSurfColors.current
    var activeTab by rememberSaveable { mutableStateOf(LibraryTab.LIKED) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var newPlaylistName by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Library", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                    Text("${allTracks.size} tracks · ${playlists.size} playlists", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Button(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Playlist")
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryTab.entries.forEach { tab ->
                    GlassChip(
                        label = tab.label,
                        selected = activeTab == tab,
                        onClick = { activeTab = tab }
                    )
                }
            }
        }

        when (activeTab) {
            LibraryTab.LIKED -> {
                val list = likedTracks.ifEmpty { allTracks.filter { it.isLiked } }
                items(list, key = { "liked_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying,
                        onClick = { onPlayTrack(track, list) },
                        onToggleLike = { onToggleLike(track) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            LibraryTab.PLAYLISTS -> {
                items(playlists, key = { "pl_${it.id}" }) { playlist ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .liquidGlass(RoundedCornerShape(18.dp))
                            .clickable {
                                playlist.tracks.firstOrNull()?.let { onPlayTrack(it, playlist.tracks) }
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(playlist.title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${playlist.trackCount} tracks · ${playlist.description ?: playlist.author}",
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            LibraryTab.LOCAL_HIRES -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .liquidGlass(RoundedCornerShape(18.dp))
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Local Hi-Res Scanner", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                            Text("FLAC, ALAC, WAV, DSD from device storage", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(onClick = onScanLocalHiRes) { Text("Scan") }
                    }
                }
                val locals = allTracks.filter { it.source == TrackSource.LOCAL_HIRES }
                items(locals, key = { "local_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying,
                        onClick = { onPlayTrack(track, locals) },
                        onToggleLike = { onToggleLike(track) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
            LibraryTab.SPOTIFY -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .liquidGlass(RoundedCornerShape(20.dp), strong = true)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = colors.success)
                            Text("Spotify Library Sync", color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = if (spotifySyncState.isConnected) {
                                "Connected as ${spotifySyncState.accountName ?: "User"} · ${spotifySyncState.totalMatchedTracks} tracks matched"
                            } else {
                                "Import Spotify playlists via CSV or connect to auto-match tracks in Surf Hi-Res."
                            },
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
            LibraryTab.HISTORY -> {
                val recent = allTracks.sortedByDescending { it.lastPlayedAt }
                items(recent, key = { "hist_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isCurrent = playbackState.currentTrack?.id == track.id,
                        isPlaying = playbackState.isPlaying,
                        onClick = { onPlayTrack(track, recent) },
                        onToggleLike = { onToggleLike(track) },
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Playlist") },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName.trim())
                            newPlaylistName = ""
                            showCreateDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}
