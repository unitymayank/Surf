package com.surf.music.ui.screens

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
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
    LIKED("Liked Songs"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    LOCAL_HIRES("Local Hi-Res"),
    SPOTIFY("Spotify Sync"),
    HISTORY("History"),
    PODCASTS("Podcasts")
}

private enum class LibrarySort(val label: String) {
    RECENT("Recent"),
    TITLE("Title"),
    ARTIST("Artist"),
    QUALITY("Sample Rate"),
    DURATION("Duration")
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
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp),
    onRenamePlaylist: (Playlist, String) -> Unit = { _, _ -> },
    onDeletePlaylist: (Playlist) -> Unit = {},
    onImportSpotifyCsv: (Uri) -> Unit = {},
    onImportM3u: (Uri) -> Unit = {},
    isScanningLocal: Boolean = false
) {
    val colors = LocalSurfColors.current
    var activeTab by rememberSaveable { mutableStateOf(LibraryTab.LIKED) }
    var sortBy by rememberSaveable { mutableStateOf(LibrarySort.RECENT) }
    var isGrid by rememberSaveable { mutableStateOf(false) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var newPlaylistName by rememberSaveable { mutableStateOf("") }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var renameText by rememberSaveable { mutableStateOf("") }
    var playlistToDelete by remember { mutableStateOf<Playlist?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var lastCsvName by rememberSaveable { mutableStateOf<String?>(null) }

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionMessage = null
            onScanLocalHiRes()
        } else {
            permissionMessage = "Storage permission required to scan local Hi-Res FLAC/DSD files."
        }
    }

    val csvPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            lastCsvName = uri.lastPathSegment ?: "Spotify CSV selected"
            onImportSpotifyCsv(uri)
        }
    }

    val m3uPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportM3u(uri)
        }
    }

    fun sortTracks(list: List<Track>): List<Track> = when (sortBy) {
        LibrarySort.RECENT -> list.sortedByDescending { it.lastPlayedAt }
        LibrarySort.TITLE -> list.sortedBy { it.title.lowercase() }
        LibrarySort.ARTIST -> list.sortedBy { it.artist.lowercase() }
        LibrarySort.QUALITY -> list.sortedByDescending { it.sampleRateHz * it.bitDepth }
        LibrarySort.DURATION -> list.sortedByDescending { it.durationMs }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Library", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                    Text(
                        "${allTracks.size} tracks · ${playlists.size} playlists",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Button(onClick = { showCreateDialog = true }, modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Playlist")
                }
            }
        }

        // All 8 tabs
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

        // Sort + Grid/List bar
        if (activeTab != LibraryTab.SPOTIFY) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box {
                        TextButton(
                            onClick = { sortMenuExpanded = true },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Sort, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Sort: ${sortBy.label}", color = colors.textPrimary)
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            LibrarySort.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        sortBy = option
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = { isGrid = !isGrid },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            if (isGrid) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                            contentDescription = if (isGrid) "Switch to list view" else "Switch to grid view",
                            tint = colors.accent
                        )
                    }
                }
            }
        }

        when (activeTab) {
            LibraryTab.LIKED -> {
                val list = sortTracks(likedTracks.ifEmpty { allTracks.filter { it.isLiked } })
                if (list.isEmpty()) {
                    item {
                        LibraryEmptyCard("No liked songs yet", "Tap the heart on any track to save it here.")
                    }
                } else if (isGrid) {
                    items(list.chunked(2), key = { "liked_row_${it.first().id}" }) { pair ->
                        TrackGridRow(pair, onPlayTrack = { onPlayTrack(it, list) })
                    }
                } else {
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
            }

            LibraryTab.PLAYLISTS -> {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .liquidGlass(RoundedCornerShape(16.dp))
                            .clickable { m3uPickerLauncher.launch(arrayOf("audio/x-mpegurl", "text/plain", "*/*")) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, tint = colors.accent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Import .m3u8 / .pls Playlist", color = colors.textPrimary, style = MaterialTheme.typography.titleSmall)
                            Text("Load local or cross-fork playlist backups", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (playlists.isEmpty()) {
                    item { LibraryEmptyCard("No playlists yet", "Create your first playlist or import an .m3u8 file.") }
                } else {
                    items(playlists, key = { "pl_${it.id}" }) { playlist ->
                        PlaylistCardRow(
                            playlist = playlist,
                            onOpen = { playlist.tracks.firstOrNull()?.let { onPlayTrack(it, playlist.tracks) } },
                            onRename = {
                                playlistToRename = playlist
                                renameText = playlist.title
                            },
                            onDelete = { playlistToDelete = playlist }
                        )
                    }
                }
            }

            LibraryTab.ALBUMS -> {
                val grouped = allTracks
                    .groupBy { it.album?.takeIf { a -> a.isNotBlank() } ?: "Singles & Misc" }
                    .entries
                    .toList()
                    .let { list ->
                        if (sortBy == LibrarySort.TITLE) list.sortedBy { it.key.lowercase() }
                        else list.sortedByDescending { it.value.size }
                    }
                if (grouped.isEmpty()) {
                    item { LibraryEmptyCard("No albums indexed", "Play or scan tracks to populate your albums.") }
                } else {
                    items(grouped.chunked(2), key = { "alb_row_${it.first().key}" }) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { (albumName, tracks) ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .liquidGlass(RoundedCornerShape(18.dp))
                                        .clickable { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } }
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(colors.accent.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val art = tracks.firstOrNull()?.artworkUrl
                                        if (!art.isNullOrBlank()) {
                                            AsyncImage(model = art, contentDescription = albumName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                        } else {
                                            Icon(Icons.Rounded.Album, contentDescription = null, tint = colors.accent, modifier = Modifier.size(36.dp))
                                        }
                                    }
                                    Text(albumName, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${tracks.firstOrNull()?.artist.orEmpty()} · ${tracks.size}", color = colors.textSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            LibraryTab.ARTISTS -> {
                val grouped = allTracks.groupBy { it.artist }.entries.sortedBy { it.key.lowercase() }
                if (grouped.isEmpty()) {
                    item { LibraryEmptyCard("No artists indexed", "Your saved artists will appear here.") }
                } else {
                    items(grouped, key = { "art_${it.key}" }) { (artistName, tracks) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .liquidGlass(RoundedCornerShape(16.dp))
                                .clickable { tracks.firstOrNull()?.let { onPlayTrack(it, tracks) } }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                val art = tracks.firstOrNull()?.artworkUrl
                                if (!art.isNullOrBlank()) {
                                    AsyncImage(model = art, contentDescription = artistName, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                                } else {
                                    Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.accent)
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(artistName, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${tracks.size} track(s)", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            LibraryTab.LOCAL_HIRES -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .liquidGlass(RoundedCornerShape(18.dp), strong = true)
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = colors.accent)
                                Column {
                                    Text("Local Hi-Res Scanner", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                                    Text("FLAC, ALAC, AIFF, MKA, WAV, DSD (.cue split)", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Button(
                                onClick = { permissionLauncher.launch(audioPermission) },
                                enabled = !isScanningLocal,
                                modifier = Modifier.height(48.dp)
                            ) {
                                if (isScanningLocal) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                                } else {
                                    Text("Scan")
                                }
                            }
                        }
                        if (isScanningLocal) {
                            LinearProgressIndicator(
                                color = colors.accent,
                                trackColor = colors.glassBorder.copy(alpha = 0.3f),
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                            )
                        }
                        if (permissionMessage != null) {
                            Text(permissionMessage!!, color = colors.danger, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                val locals = sortTracks(allTracks.filter { it.source == TrackSource.LOCAL_HIRES })
                if (locals.isEmpty()) {
                    item { LibraryEmptyCard("No local Hi-Res files found", "Grant storage access and tap Scan to index your library.") }
                } else {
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
            }

            LibraryTab.SPOTIFY -> {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .liquidGlass(RoundedCornerShape(20.dp), strong = true)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Sync, contentDescription = null, tint = colors.success)
                            Text("Spotify Library Sync", color = colors.textPrimary, style = MaterialTheme.typography.titleLarge)
                        }
                        Text(
                            text = if (spotifySyncState.isConnected) {
                                "Connected as ${spotifySyncState.accountName ?: "User"} · ${spotifySyncState.totalMatchedTracks} tracks matched across ${spotifySyncState.importedPlaylists.size} playlist(s)"
                            } else {
                                "Import exported Spotify playlists (.csv) to auto-match tracks in Surf Hi-Res."
                            },
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (lastCsvName != null) {
                            Text("Last selected: $lastCsvName", color = colors.accent, style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = { csvPickerLauncher.launch(arrayOf("text/*", "application/csv", "*/*")) },
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Import Spotify CSV")
                        }
                    }
                }
            }

            LibraryTab.HISTORY -> {
                val recent = sortTracks(allTracks)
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

            LibraryTab.PODCASTS -> {
                val podcasts = sortTracks(allTracks.filter { it.source == TrackSource.PODCAST })
                if (podcasts.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 24.dp)
                                .liquidGlass(RoundedCornerShape(18.dp))
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Podcasts, contentDescription = null, tint = colors.accent, modifier = Modifier.size(34.dp))
                            Text("No podcast episodes saved", color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
                            Text("Subscribe or save episodes from Explore to listen offline.", color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    items(podcasts, key = { "pod_${it.id}" }) { track ->
                        TrackRow(
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            onClick = { onPlayTrack(track, podcasts) },
                            onToggleLike = { onToggleLike(track) },
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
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

    playlistToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistToRename = null },
            title = { Text("Rename Playlist") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    placeholder = { Text("New name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenamePlaylist(target, renameText.trim())
                        }
                        playlistToRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { playlistToRename = null }) { Text("Cancel") }
            }
        )
    }

    playlistToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Delete \"${target.title}\"?") },
            text = { Text("This removes the playlist from your library.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(target)
                        playlistToDelete = null
                    }
                ) { Text("Delete", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun PlaylistCardRow(
    playlist: Playlist,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalSurfColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .liquidGlass(RoundedCornerShape(18.dp))
            .clickable(onClick = onOpen)
            .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(28.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(playlist.title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${playlist.trackCount} tracks · ${playlist.description ?: playlist.author}",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Playlist options", tint = colors.textSecondary)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Rename") },
                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    onClick = { menuExpanded = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                    onClick = { menuExpanded = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun TrackGridRow(
    pair: List<Track>,
    onPlayTrack: (Track) -> Unit
) {
    val colors = LocalSurfColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        pair.forEach { track ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlass(RoundedCornerShape(18.dp))
                    .clickable { onPlayTrack(track) }
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (!track.artworkUrl.isNullOrBlank()) {
                        AsyncImage(model = track.artworkUrl, contentDescription = track.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = colors.accent, modifier = Modifier.size(32.dp))
                    }
                }
                Text(track.title, color = colors.textPrimary, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(track.artist, color = colors.textSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun LibraryEmptyCard(title: String, subtitle: String) {
    val colors = LocalSurfColors.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 20.dp)
            .liquidGlass(RoundedCornerShape(18.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
    }
}
