package com.surf.music.core.audio

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.surf.music.core.data.SurfDataContainer
import com.surf.music.core.model.AudioOutputDevice
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.EqualizerState
import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.LyricsRaceResult
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.RepeatMode
import com.surf.music.core.model.ReturnYouTubeDislikeInfo
import com.surf.music.core.model.SponsorBlockSegment
import com.surf.music.core.model.StreamInfo
import com.surf.music.core.model.Track
import com.surf.music.core.model.UsbDacState
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.core.rust.DspMathEngine
import com.surf.music.core.rust.SponsorBlockEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.sin

/**
 * Unified UI-facing playback controller for Surf backed by **live Media3 ExoPlayer**.
 * - Streams real YouTube Music audio & video via InnerTube multi-client resolution
 * - Merges adaptive video-only + audio streams with `MergingMediaSource`
 * - Checks offline downloaded files (`filesDir/downloads/`) and local MediaStore URIs first
 * - Exposes [activePlayer] for `VIDEO_MODE` `PlayerView`
 * - Provides live Radio/Autoplay via [startRadio]
 * - Falls back smoothly to simulated progress for `surf_demo_*` tracks or offline previews
 */
@androidx.annotation.OptIn(UnstableApi::class)
class SurfPlayerController(
    context: Context,
    private val dataContainer: SurfDataContainer
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val deviceMonitor = AudioDeviceMonitor(appContext).apply { start() }
    val equalizerController = SurfEqualizerController()

    @Volatile
    private var dynamicMediaHeaders: Map<String, String> = emptyMap()

    private val mediaOkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val reqBuilder = chain.request().newBuilder()
            dynamicMediaHeaders.forEach { (k, v) -> reqBuilder.header(k, v) }
            chain.proceed(reqBuilder.build())
        }
        .build()

    private val dataSourceFactory = DefaultDataSource.Factory(
        appContext,
        OkHttpDataSource.Factory(mediaOkHttpClient)
    )

    private val exoPlayer: ExoPlayer? = runCatching {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        ExoPlayer.Builder(appContext)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }.getOrNull()

    /** Active Media3 [Player] exposed for `VIDEO_MODE` `PlayerView` (`AndroidView`). */
    val activePlayer: Player? get() = exoPlayer

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _lyrics = MutableStateFlow(LyricsDocument(trackId = ""))
    val lyrics: StateFlow<LyricsDocument> = _lyrics.asStateFlow()

    private val _lyricsProviders = MutableStateFlow<List<LyricsDocument>>(emptyList())
    val lyricsProviders: StateFlow<List<LyricsDocument>> = _lyricsProviders.asStateFlow()

    private val _sponsorSegments = MutableStateFlow<List<SponsorBlockSegment>>(emptyList())
    val sponsorSegments: StateFlow<List<SponsorBlockSegment>> = _sponsorSegments.asStateFlow()

    private val _voteInfo = MutableStateFlow<ReturnYouTubeDislikeInfo?>(null)
    val voteInfo: StateFlow<ReturnYouTubeDislikeInfo?> = _voteInfo.asStateFlow()

    private val _visualizerBands = MutableStateFlow(FloatArray(32))
    val visualizerBands: StateFlow<FloatArray> = _visualizerBands.asStateFlow()

    private val _activeStreamInfo = MutableStateFlow<StreamInfo?>(null)
    val activeStreamInfo: StateFlow<StreamInfo?> = _activeStreamInfo.asStateFlow()

    val equalizerState: StateFlow<EqualizerState> = equalizerController.state
    val usbDacState: StateFlow<UsbDacState> = deviceMonitor.usbDacState
    val outputDevices: StateFlow<List<AudioOutputDevice>> = deviceMonitor.devices
    val activeOutputDevice: StateFlow<AudioOutputDevice?> = deviceMonitor.activeDevice

    private var usingRealPlayer = false
    private var tickJob: Job? = null
    private var sleepJob: Job? = null
    private var streamResolveJob: Job? = null
    private var lyricsFetchJob: Job? = null
    private var sponsorFetchJob: Job? = null
    private var voteFetchJob: Job? = null
    private var radioFetchJob: Job? = null
    private val skippedUuids = mutableSetOf<String>()
    private var lastSkipWallMs: Long = 0L
    private var visualizerPhase = 0.0

    private val exoListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            equalizerController.attachToAudioSession(audioSessionId)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (!usingRealPlayer) return
            when (playbackState) {
                Player.STATE_BUFFERING -> _playbackState.update { it.copy(isBuffering = true) }
                Player.STATE_READY -> {
                    val dur = exoPlayer?.duration?.takeIf { it > 0L } ?: _playbackState.value.durationMs
                    _playbackState.update { it.copy(isBuffering = false, durationMs = dur) }
                }
                Player.STATE_ENDED -> handleTrackEnded()
                else -> Unit
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!usingRealPlayer) return
            _playbackState.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlayerError(error: PlaybackException) {
            if (!usingRealPlayer) return
            _playbackState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = "Playback error (${error.errorCodeName})"
                )
            }
        }
    }

    init {
        exoPlayer?.addListener(exoListener)

        // Preload demo queue so Now Playing, Mini-Player, and Lyrics are immediately interactive
        val seedQueue = dataContainer.demoTracks
        if (seedQueue.isNotEmpty()) {
            val first = seedQueue.first()
            val fidelity = AudioFidelityEngine.score(
                first,
                isUsbDacConnected = usbDacState.value.isConnected,
                isBitPerfectActive = usbDacState.value.bitPerfectActive
            )
            _playbackState.value = PlaybackState(
                currentTrack = first,
                queue = seedQueue,
                currentIndex = 0,
                isPlaying = false,
                positionMs = 0L,
                durationMs = first.durationMs,
                audioFidelity = fidelity,
                activeOutputDevice = activeOutputDevice.value
            )
            loadTrackMetadata(first)
        }

        // Keep active output device, EQ bypass, ReplayGain & fidelity score synced when DAC connects/disconnects
        scope.launch {
            deviceMonitor.usbDacState.collect { dac ->
                equalizerController.setBypassedForBitPerfect(dac.bitPerfectActive)
                applyReplayGainForState(dac.bitPerfectActive)
                _playbackState.update { state ->
                    val track = state.currentTrack
                    state.copy(
                        audioFidelity = track?.let {
                            AudioFidelityEngine.score(it, dac.isConnected, dac.bitPerfectActive)
                        },
                        activeOutputDevice = deviceMonitor.activeDevice.value
                    )
                }
            }
        }
    }

    private fun applyReplayGainForState(bitPerfectActive: Boolean) {
        val exo = exoPlayer ?: return
        if (bitPerfectActive) {
            exo.volume = 1.0f
            return
        }
        val loudnessDb = _activeStreamInfo.value?.loudnessDb ?: _playbackState.value.currentTrack?.loudnessDb
        val peak = _playbackState.value.currentTrack?.peakLevel ?: 1.0f
        exo.volume = if (loudnessDb != null && loudnessDb.isFinite()) {
            DspMathEngine.replayGainToLinear(
                trackGainDb = -loudnessDb,
                trackPeak = peak,
                preventClipping = true
            ).coerceIn(0.1f, 1.0f)
        } else {
            1.0f
        }
    }

    fun playTrack(track: Track, queue: List<Track> = _playbackState.value.queue.ifEmpty { listOf(track) }) {
        val effectiveQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        val idx = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        skippedUuids.clear()
        lastSkipWallMs = 0L
        streamResolveJob?.cancel()
        _activeStreamInfo.value = null
        // Pause previous audio immediately so it never bleeds while resolving or on failure
        exoPlayer?.pause()

        val dac = usbDacState.value
        val fidelity = AudioFidelityEngine.score(track, dac.isConnected, dac.bitPerfectActive)
        val shouldResolveRemote = !track.id.startsWith("surf_demo_")

        _playbackState.update {
            it.copy(
                currentTrack = track,
                queue = effectiveQueue,
                currentIndex = idx,
                isPlaying = true,
                isBuffering = shouldResolveRemote && exoPlayer != null,
                positionMs = 0L,
                bufferedPositionMs = if (shouldResolveRemote) 0L else (track.durationMs * 0.35f).toLong(),
                durationMs = track.durationMs.coerceAtLeast(1_000L),
                audioFidelity = fidelity,
                sponsorBlockSkipNotice = null,
                errorMessage = null
            )
        }
        loadTrackMetadata(track)
        ensureTickLoop()

        if (shouldResolveRemote && exoPlayer != null) {
            resolveAndPlayWithExo(track, preferVideo = _playbackState.value.isVideoMode, startPositionMs = 0L)
        } else {
            usingRealPlayer = false
        }

        scope.launch(Dispatchers.IO) {
            dataContainer.libraryRepository.upsertTrack(track)
            dataContainer.libraryRepository.recordPlay(track, durationPlayedMs = 30_000L, dac.isConnected, dac.bitPerfectActive)
            dataContainer.libraryRepository.saveQueue(effectiveQueue)
        }
    }

    private fun resolveAndPlayWithExo(track: Track, preferVideo: Boolean, startPositionMs: Long = 0L) {
        val exo = exoPlayer ?: return
        val targetId = track.id
        streamResolveJob?.cancel()
        streamResolveJob = scope.launch {
            // 1. Check offline downloaded file first
            val offlinePath = dataContainer.downloadManager.getLocalFilePath(targetId)
            val localUri = track.localUri?.takeIf { it.isNotBlank() }

            if (offlinePath != null && File(offlinePath).exists()) {
                if (_playbackState.value.currentTrack?.id != targetId) return@launch
                usingRealPlayer = true
                dynamicMediaHeaders = emptyMap()
                playUriInExo(exo, Uri.fromFile(File(offlinePath)), track, startPositionMs = startPositionMs)
                return@launch
            }
            if (localUri != null) {
                if (_playbackState.value.currentTrack?.id != targetId) return@launch
                usingRealPlayer = true
                dynamicMediaHeaders = emptyMap()
                playUriInExo(exo, Uri.parse(localUri), track, startPositionMs = startPositionMs)
                return@launch
            }

            // 2. Resolve live YouTube Music stream via multi-client InnerTube
            val result = dataContainer.innerTubeClient.resolveStream(
                videoId = targetId,
                preferVideo = preferVideo,
                preferredQuality = _playbackState.value.activeVideoQuality
            )
            if (_playbackState.value.currentTrack?.id != targetId) return@launch

            result.onSuccess { info ->
                _activeStreamInfo.value = info
                dynamicMediaHeaders = info.headers
                val dac = usbDacState.value
                val enrichedTrack = track.copy(
                    codec = info.codec,
                    bitrateKbps = info.bitrateKbps,
                    sampleRateHz = info.sampleRateHz,
                    loudnessDb = info.loudnessDb ?: track.loudnessDb,
                    videoStreams = info.videoStreams.ifEmpty { track.videoStreams }
                )
                val updatedFidelity = AudioFidelityEngine.score(enrichedTrack, dac.isConnected, dac.bitPerfectActive)
                _playbackState.update {
                    it.copy(
                        currentTrack = enrichedTrack,
                        audioFidelity = updatedFidelity,
                        isBuffering = true,
                        errorMessage = null
                    )
                }
                applyReplayGainForState(dac.bitPerfectActive)
                usingRealPlayer = true

                val mergeVideoUrl = if (preferVideo && !info.videoUrl.isNullOrBlank() && !info.videoHasAudio) {
                    info.videoUrl
                } else null
                val primaryUrl = if (preferVideo && !info.videoUrl.isNullOrBlank()) info.videoUrl else info.audioUrl

                playUriInExo(
                    exo = exo,
                    uri = Uri.parse(primaryUrl),
                    track = enrichedTrack,
                    separateAudioUri = if (mergeVideoUrl != null) Uri.parse(info.audioUrl) else null,
                    startPositionMs = startPositionMs
                )
            }.onFailure { err ->
                // Graceful fallback so UI remains responsive offline
                usingRealPlayer = false
                exo.pause()
                _playbackState.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = "Stream unavailable offline (${err.message?.take(48) ?: "fallback"})"
                    )
                }
            }
        }
    }

    private fun playUriInExo(
        exo: ExoPlayer,
        uri: Uri,
        track: Track,
        separateAudioUri: Uri? = null,
        startPositionMs: Long = 0L
    ) {
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setArtworkUri(track.artworkUrl?.takeIf { it.isNotBlank() }?.let(Uri::parse))
            .build()

        val item = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()

        val safeStart = startPositionMs.coerceAtLeast(0L)
        if (separateAudioUri != null) {
            val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(item)
            val audioItem = MediaItem.Builder().setMediaId("${track.id}_audio").setUri(separateAudioUri).build()
            val audioSource = ProgressiveMediaSource.Factory(dataSourceFactory).createMediaSource(audioItem)
            exo.setMediaSource(MergingMediaSource(videoSource, audioSource), safeStart)
        } else {
            exo.setMediaItem(item, safeStart)
        }
        exo.prepare()
        exo.playWhenReady = true
    }

    /**
     * Fetches live YouTube Music Up Next / Radio queue for [track] and appends/plays it.
     */
    fun startRadio(track: Track? = _playbackState.value.currentTrack) {
        val target = track ?: return
        radioFetchJob?.cancel()
        radioFetchJob = scope.launch {
            dataContainer.innerTubeClient.getNextRadioQueue(target.id)
                .onSuccess { radioTracks ->
                    if (radioTracks.isNotEmpty()) {
                        val fullQueue = listOf(target) + radioTracks
                        playTrack(target, fullQueue)
                    }
                }
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        playTrack(tracks[safeIdx], tracks)
    }

    fun togglePlayPause() {
        val current = _playbackState.value
        if (current.currentTrack == null && current.queue.isNotEmpty()) {
            playTrack(current.queue.first(), current.queue)
            return
        }
        val nextPlaying = !current.isPlaying
        if (usingRealPlayer && exoPlayer != null) {
            if (nextPlaying) exoPlayer.play() else exoPlayer.pause()
        }
        _playbackState.update { it.copy(isPlaying = nextPlaying) }
        if (nextPlaying) ensureTickLoop()
    }

    fun seekTo(positionMs: Long) {
        val clamped = positionMs.coerceIn(0L, _playbackState.value.durationMs.coerceAtLeast(0L))
        if (usingRealPlayer && exoPlayer != null) {
            exoPlayer.seekTo(clamped)
        }
        _playbackState.update { it.copy(positionMs = clamped) }
    }

    fun skipNext() {
        val state = _playbackState.value
        val queue = state.queue
        if (queue.isEmpty()) return
        val nextIdx = if (state.shuffleEnabled && queue.size > 1) {
            val candidates = queue.indices.filter { it != state.currentIndex }
            candidates.random()
        } else if (state.currentIndex < queue.lastIndex) {
            state.currentIndex + 1
        } else if (state.repeatMode == RepeatMode.ALL) {
            0
        } else {
            return
        }
        playTrack(queue[nextIdx], queue)
    }

    fun skipPrevious() {
        val state = _playbackState.value
        if (state.positionMs > 3_500L) {
            seekTo(0L)
            return
        }
        val queue = state.queue
        if (queue.isEmpty()) return
        val prevIdx = if (state.currentIndex > 0) state.currentIndex - 1 else queue.lastIndex
        playTrack(queue[prevIdx], queue)
    }

    fun toggleShuffle() {
        _playbackState.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _playbackState.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun toggleVideoMode(enabled: Boolean = !_playbackState.value.isVideoMode) {
        val resumePos = _playbackState.value.positionMs
        _playbackState.update { it.copy(isVideoMode = enabled) }
        val current = _playbackState.value.currentTrack
        if (current != null && !current.id.startsWith("surf_demo_") && exoPlayer != null) {
            resolveAndPlayWithExo(current, preferVideo = enabled, startPositionMs = resumePos)
        }
    }

    fun setVideoQuality(quality: VideoQuality) {
        val resumePos = _playbackState.value.positionMs
        _playbackState.update { it.copy(activeVideoQuality = quality) }
        val current = _playbackState.value.currentTrack
        if (_playbackState.value.isVideoMode && current != null && !current.id.startsWith("surf_demo_")) {
            resolveAndPlayWithExo(current, preferVideo = true, startPositionMs = resumePos)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safe = if (speed.isFinite()) speed.coerceIn(0.5f, 2.0f) else 1.0f
        exoPlayer?.playbackParameters = PlaybackParameters(safe, _playbackState.value.playbackPitch)
        _playbackState.update { it.copy(playbackSpeed = safe) }
    }

    fun setPlaybackPitch(pitch: Float) {
        val safe = if (pitch.isFinite()) pitch.coerceIn(0.5f, 2.0f) else 1.0f
        exoPlayer?.playbackParameters = PlaybackParameters(_playbackState.value.playbackSpeed, safe)
        _playbackState.update { it.copy(playbackPitch = safe) }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0) {
            cancelSleepTimer()
            return
        }
        val totalMs = minutes * 60_000L
        _playbackState.update { it.copy(sleepTimerRemainingMs = totalMs, sleepTimerEndOfTrack = false) }
        sleepJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                delay(1_000L)
                remaining = (remaining - 1_000L).coerceAtLeast(0L)
                _playbackState.update { it.copy(sleepTimerRemainingMs = remaining) }
            }
            exoPlayer?.pause()
            _playbackState.update { it.copy(isPlaying = false, sleepTimerRemainingMs = null) }
        }
    }

    fun setSleepTimerEndOfTrack() {
        sleepJob?.cancel()
        _playbackState.update { it.copy(sleepTimerEndOfTrack = true, sleepTimerRemainingMs = null) }
    }

    fun cancelSleepTimer() {
        sleepJob?.cancel()
        sleepJob = null
        _playbackState.update { it.copy(sleepTimerRemainingMs = null, sleepTimerEndOfTrack = false) }
    }

    fun addToQueue(track: Track) {
        _playbackState.update { state ->
            if (state.queue.any { it.id == track.id }) state
            else state.copy(queue = state.queue + track)
        }
    }

    fun playNextInQueue(track: Track) {
        _playbackState.update { state ->
            val currentId = state.currentTrack?.id
            if (track.id == currentId) return@update state
            val existingIdx = state.queue.indexOfFirst { it.id == track.id }
            val updated = state.queue.toMutableList()
            var newCurrentIdx = state.currentIndex
            if (existingIdx >= 0) {
                updated.removeAt(existingIdx)
                if (existingIdx < newCurrentIdx) newCurrentIdx--
            }
            val insertAt = (newCurrentIdx + 1).coerceIn(0, updated.size)
            updated.add(insertAt, track)
            state.copy(queue = updated, currentIndex = newCurrentIdx)
        }
    }

    fun removeFromQueue(trackId: String) {
        var newTrackToPlay: Track? = null
        var removedActive = false
        _playbackState.update { state ->
            val idx = state.queue.indexOfFirst { it.id == trackId }
            if (idx < 0) return@update state
            val updated = state.queue.toMutableList().also { it.removeAt(idx) }
            if (updated.isEmpty()) {
                removedActive = true
                return@update state.copy(
                    queue = emptyList(),
                    currentIndex = -1,
                    currentTrack = null,
                    isPlaying = false,
                    positionMs = 0L,
                    durationMs = 0L
                )
            }
            val newCurrentIdx = when {
                idx < state.currentIndex -> state.currentIndex - 1
                idx == state.currentIndex -> state.currentIndex.coerceAtMost(updated.lastIndex)
                else -> state.currentIndex
            }
            removedActive = (idx == state.currentIndex)
            val newCurrentTrack = if (removedActive) updated[newCurrentIdx] else state.currentTrack
            if (removedActive) newTrackToPlay = newCurrentTrack
            val dac = usbDacState.value
            val fidelity = if (removedActive) {
                AudioFidelityEngine.score(newCurrentTrack!!, dac.isConnected, dac.bitPerfectActive)
            } else state.audioFidelity
            state.copy(
                queue = updated,
                currentIndex = newCurrentIdx,
                currentTrack = newCurrentTrack,
                durationMs = if (removedActive) newCurrentTrack!!.durationMs else state.durationMs,
                positionMs = if (removedActive) 0L else state.positionMs,
                audioFidelity = fidelity
            )
        }
        if (removedActive) {
            streamResolveJob?.cancel()
            exoPlayer?.stop()
            val next = newTrackToPlay
            if (next != null && !next.id.startsWith("surf_demo_") && exoPlayer != null && _playbackState.value.isPlaying) {
                resolveAndPlayWithExo(next, preferVideo = _playbackState.value.isVideoMode, startPositionMs = 0L)
            } else if (next == null) {
                usingRealPlayer = false
            }
        }
    }

    fun toggleLikeCurrent() {
        val current = _playbackState.value.currentTrack ?: return
        scope.launch(Dispatchers.IO) {
            val liked = dataContainer.libraryRepository.toggleLike(current)
            _playbackState.update { state ->
                val updatedTrack = state.currentTrack?.let { if (it.id == current.id) it.copy(isLiked = liked) else it }
                val updatedQueue = state.queue.map { if (it.id == current.id) it.copy(isLiked = liked) else it }
                state.copy(currentTrack = updatedTrack, queue = updatedQueue)
            }
        }
    }

    fun setEqEnabled(enabled: Boolean) {
        equalizerController.setEnabled(enabled)
        scope.launch(Dispatchers.IO) {
            dataContainer.settingsRepository.setEqualizer(equalizerController.state.value)
        }
    }

    fun selectEqPreset(preset: EqPreset) {
        equalizerController.selectPreset(preset)
        scope.launch(Dispatchers.IO) {
            dataContainer.settingsRepository.setEqualizer(equalizerController.state.value)
        }
    }

    fun setEqBand(index: Int, gainDb: Float) {
        equalizerController.setBandGain(index, gainDb)
        scope.launch(Dispatchers.IO) {
            dataContainer.settingsRepository.setEqualizer(equalizerController.state.value)
        }
    }

    fun setBitPerfectEnabled(enabled: Boolean) {
        deviceMonitor.setBitPerfectEnabled(enabled)
        scope.launch(Dispatchers.IO) {
            dataContainer.settingsRepository.update { it.copy(usbBitPerfectPreferred = enabled) }
        }
    }

    fun selectLyricsDocument(doc: LyricsDocument) {
        _lyrics.value = doc
    }

    fun refreshLyrics(force: Boolean = true) {
        val track = _playbackState.value.currentTrack ?: return
        val targetId = track.id
        lyricsFetchJob?.cancel()
        lyricsFetchJob = scope.launch {
            val race: LyricsRaceResult = dataContainer.lyricsRepository.raceLyricsProviders(track)
            if (_playbackState.value.currentTrack?.id == targetId) {
                _lyricsProviders.value = race.providers
                _lyrics.value = if (force) race.best else _lyrics.value.takeIf { !it.isEmpty } ?: race.best
            }
        }
    }

    private fun loadTrackMetadata(track: Track) {
        val targetId = track.id
        lyricsFetchJob?.cancel()
        sponsorFetchJob?.cancel()
        voteFetchJob?.cancel()

        _sponsorSegments.value = emptyList()
        _voteInfo.value = null
        _lyricsProviders.value = emptyList()

        lyricsFetchJob = scope.launch {
            val doc = dataContainer.lyricsRepository.getLyrics(track)
            if (_playbackState.value.currentTrack?.id == targetId) {
                _lyrics.value = doc
                _lyricsProviders.value = listOf(doc).filter { !it.isEmpty }
            }
        }
        sponsorFetchJob = scope.launch {
            val settings = dataContainer.settingsRepository.settings.first()
            if (settings.sponsorBlockEnabled) {
                dataContainer.sponsorBlockClient
                    .getSegments(targetId, settings.sponsorBlockCategories)
                    .onSuccess { segs ->
                        if (_playbackState.value.currentTrack?.id == targetId) {
                            _sponsorSegments.value = segs
                        }
                    }
            }
        }
        voteFetchJob = scope.launch {
            dataContainer.returnYouTubeDislikeClient.getVotes(targetId)
                .onSuccess { votes ->
                    if (_playbackState.value.currentTrack?.id == targetId) {
                        _voteInfo.value = votes
                    }
                }
        }
    }

    private fun handleTrackEnded() {
        val state = _playbackState.value
        when {
            state.sleepTimerEndOfTrack -> {
                exoPlayer?.pause()
                exoPlayer?.seekTo(0L)
                _playbackState.update {
                    it.copy(positionMs = 0L, isPlaying = false, sleepTimerEndOfTrack = false)
                }
            }
            state.repeatMode == RepeatMode.ONE -> {
                skippedUuids.clear()
                exoPlayer?.seekTo(0L)
                exoPlayer?.play()
                _playbackState.update { it.copy(positionMs = 0L) }
            }
            else -> skipNext()
        }
    }

    private fun ensureTickLoop() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                val state = _playbackState.value
                if (state.isPlaying && state.currentTrack != null) {
                    val currentPos = if (usingRealPlayer && exoPlayer != null) {
                        val exoDur = exoPlayer.duration.takeIf { it > 0L } ?: state.durationMs
                        val exoBuf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
                        val exoPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        _playbackState.update {
                            it.copy(positionMs = exoPos, durationMs = exoDur, bufferedPositionMs = exoBuf)
                        }
                        exoPos
                    } else {
                        val stepMs = (100L * state.playbackSpeed).toLong().coerceAtLeast(20L)
                        val nextPos = state.positionMs + stepMs
                        if (nextPos >= state.durationMs && state.durationMs > 0L) {
                            handleTrackEnded()
                            0L
                        } else {
                            _playbackState.update { it.copy(positionMs = nextPos) }
                            nextPos
                        }
                    }

                    // SponsorBlock auto-skip check with infinite-loop guard
                    val now = System.currentTimeMillis()
                    if (_sponsorSegments.value.isNotEmpty() && now - lastSkipWallMs > 1200L) {
                        val hit = SponsorBlockEngine.findSkipTarget(_sponsorSegments.value, currentPos, state.durationMs)
                        if (hit != null && hit.uuid !in skippedUuids) {
                            skippedUuids.add(hit.uuid)
                            lastSkipWallMs = now
                            val safeTarget = if (state.durationMs > 500L) {
                                hit.endMs.coerceAtMost(state.durationMs - 250L).coerceAtLeast(0L)
                            } else {
                                hit.endMs.coerceAtLeast(0L)
                            }
                            if (usingRealPlayer) exoPlayer?.seekTo(safeTarget)
                            _playbackState.update {
                                it.copy(positionMs = safeTarget, sponsorBlockSkipNotice = "Skipped ${hit.category.displayLabel}")
                            }
                        }
                    }

                    // Update smooth reactive visualizer energy bands
                    visualizerPhase += 0.22 * state.playbackSpeed
                    val bands = FloatArray(32) { i ->
                        val f = i.toDouble()
                        val w1 = sin(visualizerPhase * 1.1 + f * 0.35) * 0.5 + 0.5
                        val w2 = sin(visualizerPhase * 0.7 - f * 0.22 + PI / 3) * 0.5 + 0.5
                        val envelope = (1.0 - kotlin.math.abs(i - 12) / 24.0).coerceIn(0.25, 1.0)
                        ((w1 * 0.6 + w2 * 0.4) * envelope).toFloat().coerceIn(0.08f, 1.0f)
                    }
                    _visualizerBands.value = bands
                } else {
                    val cur = _visualizerBands.value
                    if (cur.any { it > 0.02f }) {
                        _visualizerBands.value = FloatArray(cur.size) { i -> (cur[i] * 0.86f).coerceAtLeast(0f) }
                    }
                }
                delay(100L)
            }
        }
    }

    fun release() {
        tickJob?.cancel()
        sleepJob?.cancel()
        streamResolveJob?.cancel()
        lyricsFetchJob?.cancel()
        sponsorFetchJob?.cancel()
        voteFetchJob?.cancel()
        radioFetchJob?.cancel()
        scope.cancel()
        exoPlayer?.removeListener(exoListener)
        exoPlayer?.release()
        deviceMonitor.stop()
        equalizerController.release()
    }
}
