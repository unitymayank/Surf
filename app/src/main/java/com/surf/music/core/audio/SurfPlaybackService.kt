package com.surf.music.core.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.surf.music.R
import com.surf.music.SurfApp
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.SponsorBlockSegment
import com.surf.music.core.model.Track
import com.surf.music.core.rust.DspMathEngine
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.core.rust.SponsorBlockEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Background Media3 LibraryService powering:
 * - Android Auto hierarchical browse tree with pagination, item lookup, voice search, and real LibraryRepository data
 * - Gapless playback & audio focus / noisy disconnect pause (via Media3 setHandleAudioBecomingNoisy)
 * - ReplayGain loudness normalization with clipping guard & USB DAC bit-perfect bypass
 * - 10-band EQ attachment (bypassed in bit-perfect mode)
 * - SponsorBlock auto-skip with stale-job cancellation & infinite-loop guard
 * - Sleep timer with guaranteed volume restoration
 */
@androidx.annotation.OptIn(UnstableApi::class)
class SurfPlaybackService : MediaLibraryService() {

    private var player: ExoPlayer? = null
    private var mediaLibrarySession: MediaLibrarySession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val equalizerController = SurfEqualizerController()
    private lateinit var deviceMonitor: AudioDeviceMonitor

    private var sleepTimerJob: Job? = null
    private var sponsorBlockJob: Job? = null
    private var sponsorBlockFetchJob: Job? = null

    private var baselineVolume: Float = 1.0f
    private var activeSponsorMediaId: String? = null
    private var activeSegments: List<SponsorBlockSegment> = emptyList()
    private val skippedSegmentUuids = mutableSetOf<String>()
    private var lastSkipTimestampMs: Long = 0L

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            equalizerController.attachToAudioSession(audioSessionId)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            skippedSegmentUuids.clear()
            lastSkipTimestampMs = 0L
            applyReplayGainForCurrentItem(mediaItem)
            loadSponsorBlockForCurrentItem(mediaItem)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startSponsorBlockLoop()
            } else {
                sponsorBlockJob?.cancel()
            }
        }
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = browsableNode(ROOT_ID, getString(R.string.auto_root_title), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            serviceScope.launch(Dispatchers.IO) {
                val app = applicationContext as? SurfApp
                if (app == null) {
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN))
                    return@launch
                }
                val item = when (mediaId) {
                    ROOT_ID -> browsableNode(ROOT_ID, getString(R.string.auto_root_title), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    NODE_HOME -> browsableNode(NODE_HOME, getString(R.string.auto_home_title), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    NODE_LIKED -> browsableNode(NODE_LIKED, getString(R.string.auto_liked_title), MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    NODE_LOCAL -> browsableNode(NODE_LOCAL, getString(R.string.auto_local_title), MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS)
                    NODE_PLAYLISTS -> browsableNode(NODE_PLAYLISTS, getString(R.string.auto_playlists_title), MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS)
                    NODE_RECENT -> browsableNode(NODE_RECENT, getString(R.string.auto_recent_title), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    else -> resolveTrackById(app, mediaId)?.toMediaItem()
                }
                if (item != null) {
                    future.set(LibraryResult.ofItem(item, null))
                } else {
                    future.set(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
                }
            }
            return future
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (page < 0 || pageSize <= 0) {
                return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params))
            }
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch(Dispatchers.IO) {
                val app = applicationContext as? SurfApp
                if (app == null) {
                    future.set(LibraryResult.ofItemList(ImmutableList.of(), params))
                    return@launch
                }
                val allChildren: List<MediaItem> = when {
                    parentId == ROOT_ID -> listOf(
                        browsableNode(NODE_HOME, getString(R.string.auto_home_title), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                        browsableNode(NODE_LIKED, getString(R.string.auto_liked_title), MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                        browsableNode(NODE_LOCAL, getString(R.string.auto_local_title), MediaMetadata.MEDIA_TYPE_FOLDER_ALBUMS),
                        browsableNode(NODE_PLAYLISTS, getString(R.string.auto_playlists_title), MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                        browsableNode(NODE_RECENT, getString(R.string.auto_recent_title), MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    )
                    parentId == NODE_HOME -> {
                        val tracks = app.dataContainer.libraryRepository.allTracks.first()
                            .ifEmpty { app.dataContainer.demoTracks }
                        tracks.map { it.toMediaItem() }
                    }
                    parentId == NODE_LIKED -> {
                        app.dataContainer.libraryRepository.likedTracks.first()
                            .ifEmpty { app.dataContainer.demoTracks.filter { it.isLiked } }
                            .map { it.toMediaItem() }
                    }
                    parentId == NODE_LOCAL -> {
                        app.dataContainer.libraryRepository.localTracks.first()
                            .ifEmpty { app.dataContainer.demoTracks.filter { it.source.name == "LOCAL_HIRES" } }
                            .map { it.toMediaItem() }
                    }
                    parentId == NODE_RECENT -> {
                        app.dataContainer.libraryRepository.recentlyPlayed.first()
                            .ifEmpty { app.dataContainer.demoTracks.take(4) }
                            .map { it.toMediaItem() }
                    }
                    parentId == NODE_PLAYLISTS -> {
                        app.dataContainer.libraryRepository.playlists.first()
                            .map { it.toPlaylistNode() }
                    }
                    parentId.startsWith(PLAYLIST_PREFIX) -> {
                        val playlistId = parentId.removePrefix(PLAYLIST_PREFIX)
                        app.dataContainer.libraryRepository.observePlaylistTracks(playlistId).first()
                            .map { it.toMediaItem() }
                    }
                    else -> emptyList()
                }
                val from = (page * pageSize).coerceAtMost(allChildren.size)
                val to = (from + pageSize).coerceAtMost(allChildren.size)
                val slice = allChildren.subList(from, to)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(slice), params))
            }
            return future
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            val future = SettableFuture.create<LibraryResult<Void>>()
            serviceScope.launch(Dispatchers.IO) {
                val app = applicationContext as? SurfApp
                val catalog = app?.dataContainer?.libraryRepository?.allTracks?.first()
                    ?.ifEmpty { app.dataContainer.demoTracks }
                    ?: emptyList()
                val matches = FuzzySearchEngine.rankTracks(query, catalog, limit = 50)
                session.notifySearchResultChanged(browser, query, matches.size, params)
                future.set(LibraryResult.ofVoid(params))
            }
            return future
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (page < 0 || pageSize <= 0) {
                return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params))
            }
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch(Dispatchers.IO) {
                val app = applicationContext as? SurfApp
                val catalog = app?.dataContainer?.libraryRepository?.allTracks?.first()
                    ?.ifEmpty { app.dataContainer.demoTracks }
                    ?: emptyList()
                val matches = FuzzySearchEngine.rankTracks(query, catalog, limit = 100)
                    .map { it.toMediaItem() }
                val from = (page * pageSize).coerceAtMost(matches.size)
                val to = (from + pageSize).coerceAtMost(matches.size)
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(matches.subList(from, to)), params))
            }
            return future
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val future = SettableFuture.create<MutableList<MediaItem>>()
            serviceScope.launch(Dispatchers.IO) {
                val app = applicationContext as? SurfApp
                val resolved = mediaItems.map { item ->
                    if (item.localConfiguration != null) {
                        item
                    } else if (app != null) {
                        resolveTrackById(app, item.mediaId)?.toMediaItem() ?: item
                    } else {
                        item
                    }
                }.toMutableList()
                future.set(resolved)
            }
            return future
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch(Dispatchers.IO) {
                val app = applicationContext as? SurfApp
                val items = app?.dataContainer?.libraryRepository?.loadQueue()
                    ?.ifEmpty { app.dataContainer.demoTracks }
                    ?.map { it.toMediaItem() }
                    ?: emptyList()
                future.set(MediaSession.MediaItemsWithStartPosition(items, 0, 0L))
            }
            return future
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        deviceMonitor = AudioDeviceMonitor(this).apply { start() }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                addListener(playerListener)
                repeatMode = Player.REPEAT_MODE_OFF
            }
        player = exo

        mediaLibrarySession = MediaLibrarySession.Builder(this, exo, libraryCallback).build()

        // Bypass EQ & ReplayGain automatically when USB DAC bit-perfect mode is active
        serviceScope.launch {
            deviceMonitor.usbDacState.collect { dac ->
                equalizerController.setBypassedForBitPerfect(dac.bitPerfectActive)
                applyReplayGainForCurrentItem(player?.currentMediaItem)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaLibrarySession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        sleepTimerJob?.cancel()
        sponsorBlockJob?.cancel()
        sponsorBlockFetchJob?.cancel()
        serviceScope.cancel()
        equalizerController.release()
        deviceMonitor.stop()
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        player?.removeListener(playerListener)
        player?.release()
        player = null
        super.onDestroy()
    }

    fun setPlaybackSpeedAndPitch(speed: Float, pitch: Float) {
        val safeSpeed = if (speed.isFinite()) speed.coerceIn(0.5f, 2.0f) else 1.0f
        val safePitch = if (pitch.isFinite()) pitch.coerceIn(0.5f, 2.0f) else 1.0f
        player?.playbackParameters = PlaybackParameters(safeSpeed, safePitch)
    }

    fun startSleepTimer(durationMs: Long) {
        sleepTimerJob?.cancel()
        if (durationMs <= 0L) return
        sleepTimerJob = serviceScope.launch {
            delay(durationMs)
            val startVol = baselineVolume
            try {
                // Graceful fade out over 1.5s before pause
                val steps = 15
                for (i in 1..steps) {
                    player?.volume = (startVol * (1f - i.toFloat() / steps)).coerceIn(0f, 1f)
                    delay(100L)
                }
                player?.pause()
            } finally {
                withContext(NonCancellable) {
                    player?.volume = baselineVolume
                }
            }
        }
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        player?.volume = baselineVolume
    }

    private fun applyReplayGainForCurrentItem(mediaItem: MediaItem?) {
        val exo = player ?: return
        if (deviceMonitor.usbDacState.value.bitPerfectActive) {
            baselineVolume = 1.0f
            exo.volume = 1.0f
            return
        }
        val loudnessDb = mediaItem?.mediaMetadata?.extras?.getFloat(EXTRA_LOUDNESS_DB, Float.NaN) ?: Float.NaN
        val peak = mediaItem?.mediaMetadata?.extras?.getFloat(EXTRA_PEAK_LEVEL, 1.0f) ?: 1.0f
        val targetGain = if (loudnessDb.isFinite()) {
            // loudnessDb is relative to target loudness (e.g. YouTube Music loudnessDb)
            DspMathEngine.replayGainToLinear(
                trackGainDb = -loudnessDb,
                trackPeak = peak,
                preventClipping = true
            ).coerceIn(0.1f, 1.0f)
        } else {
            1.0f
        }
        baselineVolume = targetGain
        exo.volume = targetGain
    }

    private fun loadSponsorBlockForCurrentItem(mediaItem: MediaItem?) {
        val videoId = mediaItem?.mediaId ?: return
        activeSponsorMediaId = videoId
        activeSegments = emptyList()
        sponsorBlockFetchJob?.cancel()
        sponsorBlockFetchJob = serviceScope.launch {
            val app = applicationContext as? SurfApp ?: return@launch
            val settings = app.dataContainer.settingsRepository.settings.first()
            if (!settings.sponsorBlockEnabled) return@launch
            app.dataContainer.sponsorBlockClient
                .getSegments(videoId, settings.sponsorBlockCategories)
                .onSuccess { segments ->
                    if (activeSponsorMediaId == videoId) {
                        activeSegments = segments
                    }
                }
        }
    }

    private fun startSponsorBlockLoop() {
        sponsorBlockJob?.cancel()
        sponsorBlockJob = serviceScope.launch {
            while (isActive) {
                val exo = player
                if (exo != null && exo.isPlaying && activeSegments.isNotEmpty()) {
                    val pos = exo.currentPosition
                    val dur = exo.duration
                    val now = System.currentTimeMillis()
                    if (now - lastSkipTimestampMs > 1200L) {
                        val target = SponsorBlockEngine.findSkipTarget(activeSegments, pos, dur)
                        if (target != null && target.uuid !in skippedSegmentUuids) {
                            skippedSegmentUuids.add(target.uuid)
                            lastSkipTimestampMs = now
                            exo.seekTo(target.endMs.coerceAtMost(dur.coerceAtLeast(target.endMs)))
                        }
                    }
                }
                delay(400L)
            }
        }
    }

    private suspend fun resolveTrackById(app: SurfApp, mediaId: String): Track? {
        val all = app.dataContainer.libraryRepository.allTracks.first()
        return all.firstOrNull { it.id == mediaId }
            ?: app.dataContainer.demoTracks.firstOrNull { it.id == mediaId }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.playback_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.playback_channel_description)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun browsableNode(id: String, title: String, mediaType: Int): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(mediaType)
                .build()
        )
        .build()

    private fun Playlist.toPlaylistNode(): MediaItem = MediaItem.Builder()
        .setMediaId("$PLAYLIST_PREFIX$id")
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setSubtitle(description)
                .setArtworkUri(artworkUrl?.takeIf { it.isNotBlank() }?.let(Uri::parse))
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                .build()
        )
        .build()

    private fun Track.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            loudnessDb?.let { putFloat(EXTRA_LOUDNESS_DB, it) }
            peakLevel?.let { putFloat(EXTRA_PEAK_LEVEL, it) }
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(localUri ?: streamUrl.orEmpty())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(artworkUrl?.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "surf_playback"
        const val ROOT_ID = "surf_root"
        const val NODE_HOME = "surf_home"
        const val NODE_LIKED = "surf_liked"
        const val NODE_LOCAL = "surf_local"
        const val NODE_PLAYLISTS = "surf_playlists"
        const val NODE_RECENT = "surf_recent"
        const val PLAYLIST_PREFIX = "playlist:"
        private const val EXTRA_LOUDNESS_DB = "surf_loudness_db"
        private const val EXTRA_PEAK_LEVEL = "surf_peak_level"
    }
}
