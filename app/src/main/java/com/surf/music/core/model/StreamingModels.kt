package com.surf.music.core.model

import kotlinx.serialization.Serializable

@Serializable
data class StreamInfo(
    val videoId: String,
    val audioUrl: String,
    val videoUrl: String? = null,
    val mimeType: String = "audio/webm; codecs=\"opus\"",
    val bitrateKbps: Int = 160,
    val sampleRateHz: Int = 48_000,
    val codec: String = "OPUS",
    val loudnessDb: Float? = null,
    val expiresAtMs: Long = 0L,
    val clientUsed: String = "ANDROID_VR",
    val headers: Map<String, String> = emptyMap(),
    val videoStreams: List<VideoStream> = emptyList(),
    val videoHasAudio: Boolean = false
)

@Serializable
enum class DetailContentType {
    ALBUM,
    ARTIST,
    PLAYLIST
}

@Serializable
data class DetailPage(
    val id: String,
    val type: DetailContentType,
    val title: String,
    val subtitle: String? = null,
    val description: String? = null,
    val artworkUrl: String? = null,
    val year: Int? = null,
    val trackCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val tracks: List<Track> = emptyList(),
    val relatedAlbums: List<Album> = emptyList(),
    val relatedPlaylists: List<Playlist> = emptyList()
)

@Serializable
data class ExploreFeed(
    val newReleases: List<Album> = emptyList(),
    val topSongs: List<Track> = emptyList(),
    val topVideos: List<Track> = emptyList(),
    val topArtists: List<Artist> = emptyList(),
    val moodChips: List<MoodChip> = emptyList(),
    val radioPlaylists: List<Playlist> = emptyList()
)

@Serializable
data class LyricsRaceResult(
    val best: LyricsDocument,
    val providers: List<LyricsDocument> = emptyList()
)
