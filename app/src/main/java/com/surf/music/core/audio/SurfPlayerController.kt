package com.surf.music.core.audio

import android.content.Context
import com.surf.music.core.data.SurfDataContainer
import com.surf.music.core.model.AudioOutputDevice
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.EqualizerState
import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.PlaybackState
import com.surf.music.core.model.RepeatMode
import com.surf.music.core.model.ReturnYouTubeDislikeInfo
import com.surf.music.core.model.SponsorBlockSegment
import com.surf.music.core.model.Track
import com.surf.music.core.model.UsbDacState
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.rust.AudioFidelityEngine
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
import kotlin.math.PI
import kotlin.math.sin

/**
 * Unified UI-facing playback controller for Surf.
 * Coordinates queue state, smooth playback progress, Audio Fidelity scoring,
 * lyrics fetching, SponsorBlock skipping, sleep timer, EQ, USB DAC state, and visualizer energy.
 */
class SurfPlayerController(
    context: Context,
    private val dataContainer: SurfDataContainer
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val deviceMonitor = AudioDeviceMonitor(context.applicationContext).apply { start() }
    val equalizerController = SurfEqualizerController()

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _lyrics = MutableStateFlow(LyricsDocument(trackId = ""))
    val lyrics: StateFlow<LyricsDocument> = _lyrics.asStateFlow()

    private val _sponsorSegments = MutableStateFlow<List<SponsorBlockSegment>>(emptyList())
    val sponsorSegments: StateFlow<List<SponsorBlockSegment>> = _sponsorSegments.asStateFlow()

    private val _voteInfo = MutableStateFlow<ReturnYouTubeDislikeInfo?>(null)
    val voteInfo: StateFlow<ReturnYouTubeDislikeInfo?> = _voteInfo.asStateFlow()

    private val _visualizerBands = MutableStateFlow(FloatArray(32))
    val visualizerBands: StateFlow<FloatArray> = _visualizerBands.asStateFlow()

    val equalizerState: StateFlow<EqualizerState> = equalizerController.state
    val usbDacState: StateFlow<UsbDacState> = deviceMonitor.usbDacState
    val outputDevices: StateFlow<List<AudioOutputDevice>> = deviceMonitor.devices
    val activeOutputDevice: StateFlow<AudioOutputDevice?> = deviceMonitor.activeDevice

    private var tickJob: Job? = null
    private var sleepJob: Job? = null
    private var lyricsFetchJob: Job? = null
    private var sponsorFetchJob: Job? = null
    private var voteFetchJob: Job? = null
    private val skippedUuids = mutableSetOf<String>()
    private var lastSkipWallMs: Long = 0L
    private var visualizerPhase = 0.0

    init {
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

        // Keep active output device, EQ bypass, & fidelity score synced when DAC connects/disconnects
        scope.launch {
            deviceMonitor.usbDacState.collect { dac ->
                equalizerController.setBypassedForBitPerfect(dac.bitPerfectActive)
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

    fun playTrack(track: Track, queue: List<Track> = _playbackState.value.queue.ifEmpty { listOf(track) }) {
        val effectiveQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
        val idx = effectiveQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        skippedUuids.clear()
        lastSkipWallMs = 0L

        val dac = usbDacState.value
        val fidelity = AudioFidelityEngine.score(track, dac.isConnected, dac.bitPerfectActive)

        _playbackState.update {
            it.copy(
                currentTrack = track,
                queue = effectiveQueue,
                currentIndex = idx,
                isPlaying = true,
                isBuffering = false,
                positionMs = 0L,
                bufferedPositionMs = (track.durationMs * 0.35f).toLong(),
                durationMs = track.durationMs.coerceAtLeast(1_000L),
                audioFidelity = fidelity,
                sponsorBlockSkipNotice = null,
                errorMessage = null
            )
        }
        loadTrackMetadata(track)
        ensureTickLoop()

        scope.launch(Dispatchers.IO) {
            dataContainer.libraryRepository.upsertTrack(track)
            dataContainer.libraryRepository.recordPlay(track, durationPlayedMs = 30_000L, dac.isConnected, dac.bitPerfectActive)
            dataContainer.libraryRepository.saveQueue(effectiveQueue)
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
        _playbackState.update { it.copy(isPlaying = nextPlaying) }
        if (nextPlaying) ensureTickLoop()
    }

    fun seekTo(positionMs: Long) {
        _playbackState.update { state ->
            val clamped = positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(0L))
            state.copy(positionMs = clamped)
        }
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
        _playbackState.update { it.copy(isVideoMode = enabled) }
    }

    fun setVideoQuality(quality: VideoQuality) {
        _playbackState.update { it.copy(activeVideoQuality = quality) }
    }

    fun setPlaybackSpeed(speed: Float) {
        val safe = if (speed.isFinite()) speed.coerceIn(0.5f, 2.0f) else 1.0f
        _playbackState.update { it.copy(playbackSpeed = safe) }
    }

    fun setPlaybackPitch(pitch: Float) {
        val safe = if (pitch.isFinite()) pitch.coerceIn(0.5f, 2.0f) else 1.0f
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
        _playbackState.update { state ->
            val idx = state.queue.indexOfFirst { it.id == trackId }
            if (idx < 0) return@update state
            val updated = state.queue.toMutableList().also { it.removeAt(idx) }
            if (updated.isEmpty()) {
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
            val newCurrentTrack = if (idx == state.currentIndex) updated[newCurrentIdx] else state.currentTrack
            val dac = usbDacState.value
            val fidelity = if (idx == state.currentIndex) {
                AudioFidelityEngine.score(newCurrentTrack!!, dac.isConnected, dac.bitPerfectActive)
            } else state.audioFidelity
            state.copy(
                queue = updated,
                currentIndex = newCurrentIdx,
                currentTrack = newCurrentTrack,
                durationMs = if (idx == state.currentIndex) newCurrentTrack!!.durationMs else state.durationMs,
                positionMs = if (idx == state.currentIndex) 0L else state.positionMs,
                audioFidelity = fidelity
            )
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

    fun refreshLyrics(force: Boolean = true) {
        val track = _playbackState.value.currentTrack ?: return
        val targetId = track.id
        lyricsFetchJob?.cancel()
        lyricsFetchJob = scope.launch {
            val doc = dataContainer.lyricsRepository.getLyrics(track, forceRefresh = force)
            if (_playbackState.value.currentTrack?.id == targetId) {
                _lyrics.value = doc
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

        lyricsFetchJob = scope.launch {
            val doc = dataContainer.lyricsRepository.getLyrics(track)
            if (_playbackState.value.currentTrack?.id == targetId) {
                _lyrics.value = doc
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

    private fun ensureTickLoop() {
        if (tickJob?.isActive == true) return
        tickJob = scope.launch {
            while (isActive) {
                val state = _playbackState.value
                if (state.isPlaying && state.currentTrack != null) {
                    val stepMs = (100L * state.playbackSpeed).toLong().coerceAtLeast(20L)
                    var nextPos = state.positionMs + stepMs

                    // SponsorBlock auto-skip check with infinite-loop guard
                    val now = System.currentTimeMillis()
                    if (_sponsorSegments.value.isNotEmpty() && now - lastSkipWallMs > 1200L) {
                        val hit = SponsorBlockEngine.findSkipTarget(_sponsorSegments.value, nextPos, state.durationMs)
                        if (hit != null && hit.uuid !in skippedUuids) {
                            skippedUuids.add(hit.uuid)
                            lastSkipWallMs = now
                            nextPos = hit.endMs
                            _playbackState.update {
                                it.copy(sponsorBlockSkipNotice = "Skipped ${hit.category.displayLabel}")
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

                    if (nextPos >= state.durationMs && state.durationMs > 0L) {
                        when {
                            state.sleepTimerEndOfTrack -> {
                                _playbackState.update {
                                    it.copy(positionMs = 0L, isPlaying = false, sleepTimerEndOfTrack = false)
                                }
                            }
                            state.repeatMode == RepeatMode.ONE -> {
                                skippedUuids.clear()
                                _playbackState.update { it.copy(positionMs = 0L) }
                            }
                            else -> {
                                _playbackState.update { it.copy(positionMs = state.durationMs) }
                                skipNext()
                            }
                        }
                    } else {
                        _playbackState.update { it.copy(positionMs = nextPos) }
                    }
                } else {
                    // Gently decay visualizer bars when paused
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
        lyricsFetchJob?.cancel()
        sponsorFetchJob?.cancel()
        voteFetchJob?.cancel()
        scope.cancel()
        deviceMonitor.stop()
        equalizerController.release()
    }
}
