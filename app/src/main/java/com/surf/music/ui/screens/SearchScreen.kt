package com.surf.music.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.surf.music.core.data.network.InnerTubeClient
import com.surf.music.core.model.Album
import com.surf.music.core.model.Artist
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.SearchFilter
import com.surf.music.core.model.SearchResult
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.ui.components.GlassChip
import com.surf.music.ui.components.TrackRow
import com.surf.music.ui.theme.LocalSurfColors
import com.surf.music.ui.theme.liquidGlass
import kotlinx.coroutines.delay

@Composable
fun SearchScreen(
    allTracks: List<Track>,
    playbackState: PlaybackState,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    bottomPadding: PaddingValues = PaddingValues(bottom = 180.dp),
    onPlayNext: (Track) -> Unit = {},
    onAddToPlaylist: (Track) -> Unit = {},
    onDownloadTrack: (Track) -> Unit = {},
    innerTubeClient: InnerTubeClient? = null
) {
    val colors = LocalSurfColors.current
    val keyboard = LocalSoftwareKeyboardController.current
    val client = remember(innerTubeClient) { innerTubeClient ?: InnerTubeClient() }

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(SearchFilter.ALL) }
    var showSuggestions by rememberSaveable { mutableStateOf(false) }
    var recentSearchesRaw by rememberSaveable { mutableStateOf("Radiohead||Daft Punk||Hi-Res FLAC||Khruangbin") }
    var isSearchingOnline by remember { mutableStateOf(false) }
    var onlineResult by remember { mutableStateOf<SearchResult?>(null) }
    var onlineSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var voiceError by remember { mutableStateOf<String?>(null) }

    val recentSearches = remember(recentSearchesRaw) {
        recentSearchesRaw.split("||").map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun recordRecent(term: String) {
        val clean = term.trim()
        if (clean.isBlank()) return
        val updated = (listOf(clean) + recentSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
        recentSearchesRaw = updated.joinToString("||")
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                showSuggestions = false
                recordRecent(spoken)
                voiceError = null
            }
        }
    }

    // Debounced live YouTube Music suggestions + search with graceful local fallback
    LaunchedEffect(query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            onlineSuggestions = emptyList()
            onlineResult = null
            isSearchingOnline = false
            return@LaunchedEffect
        }
        delay(260)
        // Suggestions
        runCatching { client.getSearchSuggestions(trimmed).getOrNull() }
            .getOrNull()
            ?.let { onlineSuggestions = it.take(6) }

        if (trimmed.length >= 2) {
            isSearchingOnline = true
            val res = runCatching { client.search(trimmed).getOrNull() }.getOrNull()
            onlineResult = res
            isSearchingOnline = false
        }
    }

    // Combine local prefix hints with live YTM typeahead suggestions
    val mergedSuggestions = remember(query, onlineSuggestions, allTracks) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else {
            val localHints = allTracks
                .flatMap { listOf(it.title, it.artist) }
                .filter { it.lowercase().contains(q) }
                .distinct()
                .take(4)
            (onlineSuggestions + localHints).distinct().take(7)
        }
    }

    // Merged tracks per filter
    val localFiltered = remember(query, filter, allTracks) {
        val base = when (filter) {
            SearchFilter.VIDEOS -> allTracks.filter { it.hasVideo }
            SearchFilter.LOCAL -> allTracks.filter { it.source == TrackSource.LOCAL_HIRES }
            else -> allTracks
        }
        if (query.isBlank()) base else FuzzySearchEngine.rankTracks(query, base)
    }

    val displayedTracks = remember(filter, localFiltered, onlineResult, query) {
        val remote = onlineResult
        when (filter) {
            SearchFilter.LOCAL -> localFiltered
            SearchFilter.VIDEOS -> {
                val merged = (remote?.videos.orEmpty() + localFiltered).distinctBy { it.id }
                if (query.isBlank()) merged else merged
            }
            SearchFilter.LYRICS -> {
                val merged = (remote?.lyricsMatches.orEmpty() + localFiltered).distinctBy { it.id }
                merged
            }
            else -> {
                (remote?.tracks.orEmpty() + localFiltered).distinctBy { it.id }
            }
        }
    }

    val displayedAlbums: List<Album> = remember(onlineResult, allTracks, query) {
        val remote = onlineResult?.albums.orEmpty()
        if (remote.isNotEmpty()) remote
        else {
            allTracks
                .filter { !it.album.isNullOrBlank() }
                .groupBy { it.album.orEmpty() }
                .map { (name, list) ->
                    Album(
                        id = "local_album_$name",
                        title = name,
                        artist = list.first().artist,
                        artworkUrl = list.firstOrNull()?.artworkUrl,
                        trackCount = list.size,
                        tracks = list
                    )
                }
                .filter { query.isBlank() || it.title.contains(query, true) || it.artist.contains(query, true) }
        }
    }

    val displayedArtists: List<Artist> = remember(onlineResult, allTracks, query) {
        val remote = onlineResult?.artists.orEmpty()
        if (remote.isNotEmpty()) remote
        else {
            allTracks
                .groupBy { it.artist }
                .map { (name, list) ->
                    Artist(
                        id = "local_artist_$name",
                        name = name,
                        imageUrl = list.firstOrNull()?.artworkUrl,
                        topTracks = list
                    )
                }
                .filter { query.isBlank() || it.name.contains(query, true) }
        }
    }

    val displayedPlaylists: List<Playlist> = remember(onlineResult, query) {
        onlineResult?.playlists.orEmpty().filter {
            query.isBlank() || it.title.contains(query, true) || it.author.contains(query, true)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding(),
        contentPadding = bottomPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Search", color = colors.textPrimary, style = MaterialTheme.typography.displaySmall)
                    if (isSearchingOnline) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        showSuggestions = it.isNotBlank()
                        voiceError = null
                    },
                    placeholder = { Text("Songs, videos, albums, artists, lyrics…", color = colors.textTertiary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = colors.accent) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (query.isNotEmpty()) {
                                IconButton(onClick = {
                                    query = ""
                                    showSuggestions = false
                                    onlineResult = null
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = colors.textSecondary)
                                }
                            }
                            IconButton(
                                onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        putExtra(RecognizerIntent.EXTRA_PROMPT, "Search Surf music…")
                                    }
                                    runCatching { voiceLauncher.launch(intent) }
                                        .onFailure { voiceError = "Voice search unavailable on this device" }
                                },
                                modifier = Modifier.semantics { contentDescription = "Voice search" }
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Voice search", tint = colors.accent)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            showSuggestions = false
                            recordRecent(query)
                            keyboard?.hide()
                        }
                    ),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.glassBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlass(RoundedCornerShape(18.dp))
                )

                if (voiceError != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(voiceError!!, color = colors.textTertiary, style = MaterialTheme.typography.labelSmall)
                }

                // Typeahead suggestions dropdown
                AnimatedVisibility(
                    visible = showSuggestions && mergedSuggestions.isNotEmpty(),
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .liquidGlass(RoundedCornerShape(18.dp), strong = true)
                            .padding(vertical = 4.dp)
                    ) {
                        mergedSuggestions.forEachIndexed { idx, suggestion ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable {
                                        query = suggestion
                                        showSuggestions = false
                                        recordRecent(suggestion)
                                        keyboard?.hide()
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = suggestion,
                                    color = colors.textPrimary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    Icons.Rounded.NorthWest,
                                    contentDescription = "Fill query",
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (idx < mergedSuggestions.lastIndex) {
                                HorizontalDivider(
                                    color = colors.glassBorder.copy(alpha = 0.25f),
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // All 8 filter chips: All, Songs, Videos, Albums, Artists, Playlists, Local, Lyrics
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchFilter.entries.forEach { f ->
                    GlassChip(
                        label = f.label,
                        selected = filter == f,
                        onClick = { filter = f }
                    )
                }
            }
        }

        // Recent search history chips (clearable)
        if (query.isBlank() && recentSearches.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                            Text("Recent Searches", color = colors.textSecondary, style = MaterialTheme.typography.labelLarge)
                        }
                        TextButton(onClick = { recentSearchesRaw = "" }) {
                            Text("Clear all", color = colors.accent, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recentSearches.forEach { term ->
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(CircleShape)
                                    .liquidGlass(CircleShape)
                                    .clickable {
                                        query = term
                                        showSuggestions = false
                                    }
                                    .padding(start = 14.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(term, color = colors.textPrimary, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Remove $term",
                                    tint = colors.textTertiary,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable {
                                            recentSearchesRaw = recentSearches
                                                .filterNot { it == term }
                                                .joinToString("||")
                                        }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Source indicator banner
        if (query.isNotBlank()) {
            item {
                val badge = when {
                    isSearchingOnline -> "Searching YouTube Music…"
                    onlineResult != null -> "Live YouTube Music + Local library"
                    else -> "Local fuzzy search (offline fallback)"
                }
                Text(
                    text = badge,
                    color = colors.textTertiary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
            }
        }

        // Category-specific content
        when (filter) {
            SearchFilter.ALBUMS -> {
                if (displayedAlbums.isEmpty()) {
                    item { EmptySearchState(query) }
                } else {
                    items(displayedAlbums, key = { "salb_${it.id}" }) { album ->
                        SearchEntityRow(
                            title = album.title,
                            subtitle = "${album.artist} · ${album.trackCount} tracks",
                            artworkUrl = album.artworkUrl,
                            icon = { Icon(Icons.Rounded.Album, contentDescription = null, tint = colors.accent) },
                            onClick = { album.tracks.firstOrNull()?.let { onPlayTrack(it, album.tracks) } }
                        )
                    }
                }
            }

            SearchFilter.ARTISTS -> {
                if (displayedArtists.isEmpty()) {
                    item { EmptySearchState(query) }
                } else {
                    items(displayedArtists, key = { "sart_${it.id}" }) { artist ->
                        SearchEntityRow(
                            title = artist.name,
                            subtitle = artist.subscriberCount ?: "${artist.topTracks.size} tracks in library",
                            artworkUrl = artist.imageUrl,
                            isCircular = true,
                            icon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = colors.accent) },
                            onClick = { artist.topTracks.firstOrNull()?.let { onPlayTrack(it, artist.topTracks) } }
                        )
                    }
                }
            }

            SearchFilter.PLAYLISTS -> {
                if (displayedPlaylists.isEmpty()) {
                    item {
                        EmptySearchState(
                            query = query,
                            hint = "Try searching online playlists like \"Chill Vibes\" or \"Lo-Fi\"."
                        )
                    }
                } else {
                    items(displayedPlaylists, key = { "spl_${it.id}" }) { pl ->
                        SearchEntityRow(
                            title = pl.title,
                            subtitle = "${pl.author} · ${pl.trackCount} tracks",
                            artworkUrl = pl.artworkUrl,
                            icon = { Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = colors.accent) },
                            onClick = { pl.tracks.firstOrNull()?.let { onPlayTrack(it, pl.tracks) } }
                        )
                    }
                }
            }

            else -> {
                if (displayedTracks.isEmpty()) {
                    item { EmptySearchState(query) }
                } else {
                    items(displayedTracks, key = { "search_${filter.name}_${it.id}" }) { track ->
                        SearchTrackResultRow(
                            track = track,
                            isCurrent = playbackState.currentTrack?.id == track.id,
                            isPlaying = playbackState.isPlaying,
                            onPlay = {
                                recordRecent(query)
                                onPlayTrack(track, displayedTracks)
                            },
                            onToggleLike = { onToggleLike(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onDownload = { onDownloadTrack(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchTrackResultRow(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onToggleLike: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownload: () -> Unit
) {
    val colors = LocalSurfColors.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TrackRow(
            track = track,
            isCurrent = isCurrent,
            isPlaying = isPlaying,
            onClick = onPlay,
            onToggleLike = onToggleLike,
            modifier = Modifier.weight(1f)
        )
        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", tint = colors.textSecondary)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Play now") },
                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                    onClick = { menuExpanded = false; onPlay() }
                )
                DropdownMenuItem(
                    text = { Text("Play next") },
                    leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, contentDescription = null) },
                    onClick = { menuExpanded = false; onPlayNext() }
                )
                DropdownMenuItem(
                    text = { Text("Add to playlist") },
                    leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                    onClick = { menuExpanded = false; onAddToPlaylist() }
                )
                DropdownMenuItem(
                    text = { Text("Download") },
                    leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                    onClick = { menuExpanded = false; onDownload() }
                )
            }
        }
    }
}

@Composable
private fun SearchEntityRow(
    title: String,
    subtitle: String,
    artworkUrl: String?,
    isCircular: Boolean = false,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val colors = LocalSurfColors.current
    val shape = if (isCircular) CircleShape else RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .liquidGlass(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(shape)
                .background(colors.accent.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            if (!artworkUrl.isNullOrBlank()) {
                AsyncImage(
                    model = artworkUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                icon()
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = colors.textPrimary, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EmptySearchState(
    query: String,
    hint: String = "Try another keyword or switch filter chips."
) {
    val colors = LocalSurfColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(36.dp))
            Text(
                text = if (query.isBlank()) "Start typing to search" else "No results for \"$query\"",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
            Text(hint, color = colors.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}
