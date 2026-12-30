package com.surf.music.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackSource {
    YOUTUBE_MUSIC,
    YOUTUBE_VIDEO,
    LOCAL_HIRES,
    SPOTIFY_IMPORT,
    PODCAST
}

@Serializable
enum class AudioQualityTier(val label: String, val badgeText: String) {
    LOW("Low", "96k"),
    STANDARD("Standard", "160k"),
    HIGH("High", "320k"),
    LOSSLESS("Lossless", "FLAC"),
    HI_RES("Hi-Res Lossless", "HI-RES"),
    BIT_PERFECT("Bit-Perfect", "DAC DIRECT")
}

@Serializable
enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

@Serializable
enum class VideoQuality(val label: String, val height: Int, val itagHint: Int) {
    AUTO("Auto", 0, 0),
    P360("360p", 360, 18),
    P480("480p", 480, 135),
    P720("720p HD", 720, 22),
    P1080("1080p FHD", 1080, 137),
    P1440("1440p QHD", 1440, 271),
    P2160("4K UHD", 2160, 313)
}

@Serializable
data class VideoStream(
    val url: String,
    val quality: VideoQuality,
    val mimeType: String = "video/mp4",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Int = 30,
    val bitrateBps: Long = 0L,
    val hasAudio: Boolean = false
)

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val album: String? = null,
    val albumId: String? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val streamUrl: String? = null,
    val localUri: String? = null,
    val source: TrackSource = TrackSource.YOUTUBE_MUSIC,
    val codec: String = "OPUS",
    val bitrateKbps: Int = 160,
    val sampleRateHz: Int = 48000,
    val bitDepth: Int = 16,
    val channels: Int = 2,
    val loudnessDb: Float? = null,
    val peakLevel: Float? = null,
    val isExplicit: Boolean = false,
    val isLiked: Boolean = false,
    val isDownloaded: Boolean = false,
    val hasVideo: Boolean = false,
    val videoStreams: List<VideoStream> = emptyList(),
    val year: Int? = null,
    val genre: String? = null,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L
)

@Serializable
data class Album(
    val id: String,
    val title: String,
    val artist: String,
    val artistId: String? = null,
    val artworkUrl: String? = null,
    val year: Int? = null,
    val trackCount: Int = 0,
    val totalDurationMs: Long = 0L,
    val isSingle: Boolean = false,
    val source: TrackSource = TrackSource.YOUTUBE_MUSIC,
    val tracks: List<Track> = emptyList()
)

@Serializable
data class Artist(
    val id: String,
    val name: String,
    val imageUrl: String? = null,
    val subscriberCount: String? = null,
    val description: String? = null,
    val monthlyListeners: String? = null,
    val topTracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList()
)

@Serializable
data class Playlist(
    val id: String,
    val title: String,
    val description: String? = null,
    val artworkUrl: String? = null,
    val author: String = "You",
    val trackCount: Int = 0,
    val isEditable: Boolean = true,
    val isSyncedFromSpotify: Boolean = false,
    val spotifyPlaylistId: String? = null,
    val updatedAt: Long = 0L,
    val tracks: List<Track> = emptyList()
)

@Serializable
data class PlaybackState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val isVideoMode: Boolean = false,
    val activeVideoQuality: VideoQuality = VideoQuality.AUTO,
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerEndOfTrack: Boolean = false,
    val errorMessage: String? = null,
    val audioFidelity: AudioFidelityScore? = null,
    val activeOutputDevice: AudioOutputDevice? = null,
    val sponsorBlockSkipNotice: String? = null
)
