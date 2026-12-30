package com.surf.music.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SponsorBlockCategory(val apiKey: String, val displayLabel: String) {
    SPONSOR("sponsor", "Sponsor"),
    INTRO("intro", "Intro / Intermission"),
    OUTRO("outro", "Outro / Credits"),
    SELF_PROMO("selfpromo", "Self-Promotion"),
    INTERACTION("interaction", "Subscribe Reminder"),
    MUSIC_OFFTOPIC("music_offtopic", "Non-Music Section"),
    PREVIEW("preview", "Preview / Recap"),
    FILLER("filler", "Filler")
}

@Serializable
data class SponsorBlockSegment(
    val uuid: String = "",
    val category: SponsorBlockCategory,
    val startMs: Long,
    val endMs: Long,
    val videoDurationMs: Long = 0L
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0L)
}

@Serializable
data class ReturnYouTubeDislikeInfo(
    val videoId: String,
    val likes: Long = 0L,
    val dislikes: Long = 0L,
    val viewCount: Long = 0L,
    val rating: Float = 0f
)

@Serializable
enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED
}

@Serializable
enum class DownloadType {
    AUDIO,
    VIDEO_4K
}

@Serializable
data class DownloadItem(
    val id: String,
    val track: Track,
    val type: DownloadType = DownloadType.AUDIO,
    val qualityLabel: String = "320k Opus",
    val videoQuality: VideoQuality? = null,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val localPath: String? = null,
    val errorMessage: String? = null,
    val addedAt: Long = 0L
)

@Serializable
data class ListeningEntry(
    val id: Long = 0L,
    val trackId: String,
    val title: String,
    val artist: String,
    val artworkUrl: String? = null,
    val durationPlayedMs: Long,
    val playedAt: Long,
    val source: TrackSource = TrackSource.YOUTUBE_MUSIC,
    val fidelityScore: Int = 70,
    val fidelityTier: AudioQualityTier = AudioQualityTier.HIGH
)

@Serializable
data class TopArtistStat(
    val artist: String,
    val playCount: Int,
    val totalTimeMs: Long,
    val imageUrl: String? = null
)

@Serializable
data class TopTrackStat(
    val trackId: String,
    val title: String,
    val artist: String,
    val playCount: Int,
    val totalTimeMs: Long,
    val artworkUrl: String? = null
)

@Serializable
data class ListeningStats(
    val totalListeningTimeMs: Long = 0L,
    val totalTracksPlayed: Int = 0,
    val averageFidelityScore: Int = 0,
    val hiResPercentage: Float = 0f,
    val losslessTracksPlayed: Int = 0,
    val topArtists: List<TopArtistStat> = emptyList(),
    val topTracks: List<TopTrackStat> = emptyList(),
    val fidelityDistribution: Map<String, Int> = emptyMap(),
    val periodLabel: String = "All Time"
)

@Serializable
data class SpotifyTrackRef(
    val spotifyId: String,
    val isrc: String? = null,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val matchedTrackId: String? = null,
    val matchConfidence: Float = 0f
)

@Serializable
data class SpotifyPlaylistRef(
    val spotifyId: String,
    val name: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val trackCount: Int = 0,
    val syncedAt: Long = 0L,
    val tracks: List<SpotifyTrackRef> = emptyList()
)

@Serializable
data class SpotifySyncState(
    val isConnected: Boolean = false,
    val accountName: String? = null,
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val importedPlaylists: List<SpotifyPlaylistRef> = emptyList(),
    val totalMatchedTracks: Int = 0,
    val errorMessage: String? = null
)

@Serializable
enum class SearchFilter(val label: String) {
    ALL("All"),
    SONGS("Songs"),
    VIDEOS("Videos"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    LOCAL("Local"),
    LYRICS("Lyrics")
}

@Serializable
data class MoodChip(
    val id: String,
    val label: String,
    val params: String? = null
)

@Serializable
data class HomeSection(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val playlists: List<Playlist> = emptyList()
)

@Serializable
data class SearchResult(
    val query: String,
    val suggestions: List<String> = emptyList(),
    val tracks: List<Track> = emptyList(),
    val videos: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val localTracks: List<Track> = emptyList(),
    val lyricsMatches: List<Track> = emptyList()
)
