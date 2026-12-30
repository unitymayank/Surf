package com.surf.music.core.data

import com.surf.music.core.model.Playlist
import com.surf.music.core.model.SpotifyPlaylistRef
import com.surf.music.core.model.SpotifySyncState
import com.surf.music.core.model.SpotifyTrackRef
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.rust.FuzzySearchEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Manages Spotify playlist/library import and fuzzy matching to Surf/YTM/local tracks.
 * Supports CSV/JSON export imports without requiring embedded Spotify client secrets.
 */
class SpotifySyncManager {

    private val _state = MutableStateFlow(SpotifySyncState())
    val state: StateFlow<SpotifySyncState> = _state.asStateFlow()

    fun importFromCsv(
        playlistName: String,
        csvContent: String,
        catalog: List<Track>
    ): Result<Playlist> = runCatching {
        val cleaned = csvContent.removePrefix("\uFEFF")
        val lines = cleaned.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        require(lines.size >= 2) { "CSV must contain a header and at least one track row" }

        val headers = parseCsvLine(lines.first()).map { it.trim().lowercase() }
        val titleIdx = headers.indexOfFirst { it.contains("track name") || it == "title" || it == "track" }.takeIf { it >= 0 } ?: 0
        val artistIdx = headers.indexOfFirst { it.contains("artist") }.takeIf { it >= 0 } ?: 1
        val albumIdx = headers.indexOfFirst { it.contains("album") }.takeIf { it >= 0 } ?: 2

        val refs = mutableListOf<SpotifyTrackRef>()
        val matchedTracks = mutableListOf<Track>()

        for (line in lines.drop(1)) {
            val cols = parseCsvLine(line)
            val title = cols.getOrNull(titleIdx)?.trim().orEmpty()
            val artist = cols.getOrNull(artistIdx)?.trim().orEmpty()
            val album = cols.getOrNull(albumIdx)?.trim()?.takeIf { it.isNotEmpty() }
            if (title.isEmpty()) continue

            val best = FuzzySearchEngine.rankTracks("$title $artist", catalog, limit = 1).firstOrNull()
            val confidence = if (best != null) {
                FuzzySearchEngine.scoreField(title.lowercase(), best.title).toFloat()
            } else 0f

            val ref = SpotifyTrackRef(
                spotifyId = "sp_${UUID.randomUUID().toString().take(8)}",
                title = title,
                artist = artist.ifBlank { "Unknown Artist" },
                album = album,
                matchedTrackId = best?.id?.takeIf { confidence >= 0.7f },
                matchConfidence = confidence
            )
            refs.add(ref)

            matchedTracks.add(
                best ?: Track(
                    id = ref.spotifyId,
                    title = ref.title,
                    artist = ref.artist,
                    album = ref.album,
                    source = TrackSource.SPOTIFY_IMPORT,
                    codec = "OPUS",
                    bitrateKbps = 160
                )
            )
        }

        val now = System.currentTimeMillis()
        val spPlaylist = SpotifyPlaylistRef(
            spotifyId = "sp_pl_${UUID.randomUUID().toString().take(8)}",
            name = playlistName.ifBlank { "Spotify Import" },
            trackCount = refs.size,
            syncedAt = now,
            tracks = refs
        )

        _state.update { current ->
            current.copy(
                isConnected = true,
                lastSyncedAt = now,
                importedPlaylists = current.importedPlaylists + spPlaylist,
                totalMatchedTracks = current.totalMatchedTracks + refs.count { it.matchedTrackId != null },
                errorMessage = null
            )
        }

        Playlist(
            id = spPlaylist.spotifyId,
            title = spPlaylist.name,
            description = "Imported from Spotify (${refs.size} tracks)",
            author = "Spotify Sync",
            trackCount = matchedTracks.size,
            isSyncedFromSpotify = true,
            spotifyPlaylistId = spPlaylist.spotifyId,
            updatedAt = now,
            tracks = matchedTracks
        )
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    sb.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
            i++
        }
        result.add(sb.toString())
        return result
    }
}
