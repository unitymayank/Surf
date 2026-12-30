package com.surf.music.core.data

import android.content.Context
import com.surf.music.core.data.db.SurfDatabase
import com.surf.music.core.data.network.InnerTubeClient
import com.surf.music.core.data.network.LyricsRepository
import com.surf.music.core.data.network.ReturnYouTubeDislikeClient
import com.surf.music.core.data.network.SponsorBlockClient
import com.surf.music.core.model.HomeSection
import com.surf.music.core.model.MoodChip
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.model.VideoStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Simple application-scoped service locator for Surf's core data layer.
 */
class SurfDataContainer(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: SurfDatabase = SurfDatabase.getInstance(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val libraryRepository = LibraryRepository(database)
    val innerTubeClient = InnerTubeClient()
    val lyricsRepository = LyricsRepository(database.lyricsCacheDao())
    val sponsorBlockClient = SponsorBlockClient()
    val returnYouTubeDislikeClient = ReturnYouTubeDislikeClient()
    val localHiResScanner = LocalHiResScanner(appContext)
    val spotifySyncManager = SpotifySyncManager()
    val downloadManager = SurfDownloadManager(appContext, libraryRepository, innerTubeClient)

    val demoTracks: List<Track> = listOf(
        Track(
            id = "surf_demo_1",
            title = "Midnight Glass",
            artist = "Aether Drift",
            album = "Refraction",
            durationMs = 242_000L,
            source = TrackSource.LOCAL_HIRES,
            codec = "FLAC",
            bitrateKbps = 2112,
            sampleRateHz = 96_000,
            bitDepth = 24,
            channels = 2,
            loudnessDb = -8.4f,
            peakLevel = 0.96f,
            isLiked = true,
            hasVideo = true,
            videoStreams = listOf(
                VideoStream("", VideoQuality.P1080, width = 1920, height = 1080, fps = 60, hasAudio = false),
                VideoStream("", VideoQuality.P2160, width = 3840, height = 2160, fps = 60, hasAudio = false)
            ),
            year = 2026,
            genre = "Ambient Electronic",
            playCount = 42,
            lastPlayedAt = System.currentTimeMillis() - 180_000L
        ),
        Track(
            id = "surf_demo_2",
            title = "Velvet Horizon",
            artist = "Nova & The Echoes",
            album = "Coastal Frequencies",
            durationMs = 218_000L,
            source = TrackSource.YOUTUBE_MUSIC,
            codec = "OPUS",
            bitrateKbps = 160,
            sampleRateHz = 48_000,
            bitDepth = 16,
            channels = 2,
            loudnessDb = -7.2f,
            peakLevel = 0.99f,
            isLiked = true,
            hasVideo = true,
            year = 2026,
            genre = "Indie Synth",
            playCount = 29,
            lastPlayedAt = System.currentTimeMillis() - 3_600_000L
        ),
        Track(
            id = "surf_demo_3",
            title = "Vinyl Rain (Master)",
            artist = "Kairo Sato",
            album = "Warm Analog",
            durationMs = 264_000L,
            source = TrackSource.LOCAL_HIRES,
            codec = "FLAC",
            bitrateKbps = 4608,
            sampleRateHz = 192_000,
            bitDepth = 24,
            channels = 2,
            loudnessDb = -11.5f,
            peakLevel = 0.88f,
            isLiked = true,
            year = 2025,
            genre = "Lo-Fi Jazz",
            playCount = 19,
            lastPlayedAt = System.currentTimeMillis() - 86_400_000L
        ),
        Track(
            id = "surf_demo_4",
            title = "Neon Tide",
            artist = "Solaris Pulse",
            album = "Night Drive",
            durationMs = 195_000L,
            source = TrackSource.YOUTUBE_MUSIC,
            codec = "OPUS",
            bitrateKbps = 256,
            sampleRateHz = 48_000,
            bitDepth = 16,
            channels = 2,
            hasVideo = true,
            year = 2026,
            genre = "Synthwave",
            playCount = 15,
            lastPlayedAt = System.currentTimeMillis() - 172_800_000L
        ),
        Track(
            id = "surf_demo_5",
            title = "Stillness in C Minor",
            artist = "Clara Vane",
            album = "Chamber Sessions",
            durationMs = 312_000L,
            source = TrackSource.LOCAL_HIRES,
            codec = "ALAC",
            bitrateKbps = 1680,
            sampleRateHz = 96_000,
            bitDepth = 24,
            channels = 2,
            loudnessDb = -14.2f,
            peakLevel = 0.82f,
            year = 2025,
            genre = "Neo-Classical",
            playCount = 11
        ),
        Track(
            id = "surf_demo_6",
            title = "Pacific Subbass",
            artist = "Depth Theory",
            album = "Trench 04",
            durationMs = 208_000L,
            source = TrackSource.YOUTUBE_MUSIC,
            codec = "AAC",
            bitrateKbps = 256,
            sampleRateHz = 48_000,
            bitDepth = 16,
            channels = 2,
            year = 2026,
            genre = "Deep House",
            playCount = 8
        )
    )

    val defaultMoods: List<MoodChip> = listOf(
        MoodChip("energize", "Energize"),
        MoodChip("focus", "Focus"),
        MoodChip("hires", "Hi-Res"),
        MoodChip("relax", "Relax"),
        MoodChip("late_night", "Late Night"),
        MoodChip("workout", "Workout"),
        MoodChip("commute", "Commute"),
        MoodChip("party", "Party")
    )

    val initialHomeSections: List<HomeSection> = listOf(
        HomeSection(
            id = "quick_picks",
            title = "Quick Picks",
            subtitle = "Instant Hi-Res & curated streams",
            tracks = demoTracks
        ),
        HomeSection(
            id = "hires_masters",
            title = "Hi-Res Studio Masters",
            subtitle = "24-bit FLAC / ALAC ready for USB DAC",
            tracks = demoTracks.filter { it.source == TrackSource.LOCAL_HIRES }
        ),
        HomeSection(
            id = "video_spotlights",
            title = "4K Video Spotlights",
            subtitle = "Switch seamlessly between Audio & Video",
            tracks = demoTracks.filter { it.hasVideo }
        )
    )

    init {
        // Seed initial library cleanly if empty so UI has rich content on first run
        scope.launch {
            val existing = libraryRepository.allTracks.first()
            if (existing.isEmpty()) {
                libraryRepository.upsertTracks(demoTracks)
                libraryRepository.createPlaylist(
                    title = "Surf Hi-Res Showcase",
                    description = "Reference 24-bit masters for testing EQ & Fidelity",
                    initialTracks = demoTracks.filter { it.source == TrackSource.LOCAL_HIRES }
                )
                libraryRepository.createPlaylist(
                    title = "Midnight Liquid Glass",
                    description = "Ambient electronic & synthwave picks",
                    initialTracks = demoTracks.take(4)
                )
                demoTracks.take(3).forEach { track ->
                    libraryRepository.recordPlay(track, durationPlayedMs = track.durationMs)
                }
            }
        }
    }
}
