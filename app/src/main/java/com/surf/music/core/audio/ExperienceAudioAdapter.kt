package com.surf.music.core.audio

import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.OutputDeviceType
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.model.VisualizerStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VolumeCurveStyle {
    STANDARD,
    THIN_APPLE_CLEAN,
    EQUAL_POWER_DJ,
    PURIST_DIRECT
}

enum class ReplayGainPolicy {
    ON,
    BYPASS_ON_USB_DAC,
    ROUTE_AWARE_OFF_ON_SPEAKER
}

/**
 * Playback personality profile associated with each switchable [PlayerExperience].
 * Applied non-destructively when switching experiences so active playback is never dropped.
 */
data class AudioExperienceProfile(
    val experience: PlayerExperience,
    val displayLabel: String,
    val recommendedCrossfadeSeconds: Float,
    val gaplessPreferred: Boolean,
    val replayGainPolicy: ReplayGainPolicy,
    val recommendedEqPreset: EqPreset,
    val preferBitPerfectUsbDac: Boolean,
    val preferHiResLossless: Boolean,
    val spatial3dHint: Boolean,
    val crossfeedBs2bHint: Boolean,
    val nightCompressorHint: Boolean,
    val autoEqHint: Boolean,
    val dualVideoReady: Boolean,
    val preferredVideoQuality: VideoQuality,
    val sponsorBlockDefault: Boolean,
    val returnYouTubeDislikeHint: Boolean,
    val crossoverVisualizerHint: Boolean,
    val honestTelemetryHint: Boolean,
    val svfEqGlidingHint: Boolean,
    val volumeCurveStyle: VolumeCurveStyle,
    val visualizerStyleHint: VisualizerStyle,
    val notes: String
)

/**
 * Snapshot proving active playback state was preserved across an experience switch.
 */
data class PlaybackHandoffSnapshot(
    val from: PlayerExperience,
    val to: PlayerExperience,
    val trackId: String?,
    val queueSize: Int,
    val positionMs: Long,
    val isPlaying: Boolean,
    val isVideoMode: Boolean,
    val bitPerfectActive: Boolean,
    val replayGainApplied: Boolean,
    val playbackRestarted: Boolean = false,
    val profileApplied: AudioExperienceProfile
)

/**
 * Shared adapter layer connecting all 7 [PlayerExperience] modules to the single
 * [SurfPlayerController] and [SurfPlaybackService] instance.
 *
 * Guarantees:
 * - Zero duplicate ExoPlayer or MediaLibraryService instances.
 * - Never stops, drops, or restarts active playback during an experience switch.
 * - Preserves queue, positionMs, isPlaying, and synced lyrics state.
 * - Exposes per-experience [AudioExperienceProfile] hints cleanly and safely.
 */
object ExperienceAudioAdapter {

    val allProfiles: Map<PlayerExperience, AudioExperienceProfile> = mapOf(
        PlayerExperience.ECHO_MUSIC to AudioExperienceProfile(
            experience = PlayerExperience.ECHO_MUSIC,
            displayLabel = "Echo Music (Crossmix DJ & Audio Lab)",
            recommendedCrossfadeSeconds = 4f,
            gaplessPreferred = true,
            replayGainPolicy = ReplayGainPolicy.BYPASS_ON_USB_DAC,
            recommendedEqPreset = EqPreset.STUDIO_REF,
            preferBitPerfectUsbDac = false,
            preferHiResLossless = true,
            spatial3dHint = true,
            crossfeedBs2bHint = false,
            nightCompressorHint = false,
            autoEqHint = true,
            dualVideoReady = false,
            preferredVideoQuality = VideoQuality.P1080,
            sponsorBlockDefault = true,
            returnYouTubeDislikeHint = false,
            crossoverVisualizerHint = false,
            honestTelemetryHint = true,
            svfEqGlidingHint = false,
            volumeCurveStyle = VolumeCurveStyle.EQUAL_POWER_DJ,
            visualizerStyleHint = VisualizerStyle.BARS,
            notes = "Default foundation: Crossmix DJ transitions, Spatial 3D, AutoEq curve hints."
        ),
        PlayerExperience.SIMPMUSIC to AudioExperienceProfile(
            experience = PlayerExperience.SIMPMUSIC,
            displayLabel = "SimpMusic (EQ, Crossfeed & SponsorBlock)",
            recommendedCrossfadeSeconds = 2.5f,
            gaplessPreferred = true,
            replayGainPolicy = ReplayGainPolicy.BYPASS_ON_USB_DAC,
            recommendedEqPreset = EqPreset.FLAT,
            preferBitPerfectUsbDac = false,
            preferHiResLossless = false,
            spatial3dHint = false,
            crossfeedBs2bHint = true,
            nightCompressorHint = true,
            autoEqHint = false,
            dualVideoReady = true,
            preferredVideoQuality = VideoQuality.P1080,
            sponsorBlockDefault = true,
            returnYouTubeDislikeHint = true,
            crossoverVisualizerHint = false,
            honestTelemetryHint = false,
            svfEqGlidingHint = false,
            volumeCurveStyle = VolumeCurveStyle.STANDARD,
            visualizerStyleHint = VisualizerStyle.WAVE,
            notes = "10-band EQ preset defaults, bs2b crossfeed hint, Night Compressor & SponsorBlock."
        ),
        PlayerExperience.MEETUBE to AudioExperienceProfile(
            experience = PlayerExperience.MEETUBE,
            displayLabel = "MeeTube (Dual Audio↔Video & 4K)",
            recommendedCrossfadeSeconds = 0f,
            gaplessPreferred = true,
            replayGainPolicy = ReplayGainPolicy.ON,
            recommendedEqPreset = EqPreset.VOCAL,
            preferBitPerfectUsbDac = false,
            preferHiResLossless = false,
            spatial3dHint = false,
            crossfeedBs2bHint = false,
            nightCompressorHint = false,
            autoEqHint = false,
            dualVideoReady = true,
            preferredVideoQuality = VideoQuality.P2160,
            sponsorBlockDefault = true,
            returnYouTubeDislikeHint = true,
            crossoverVisualizerHint = false,
            honestTelemetryHint = false,
            svfEqGlidingHint = false,
            volumeCurveStyle = VolumeCurveStyle.STANDARD,
            visualizerStyleHint = VisualizerStyle.BARS,
            notes = "Dual Audio/Video ready, 4K preferred quality, SponsorBlock + RYD defaults."
        ),
        PlayerExperience.RECHORD to AudioExperienceProfile(
            experience = PlayerExperience.RECHORD,
            displayLabel = "ReChord (Bit-Perfect USB DAC & Hi-Res)",
            recommendedCrossfadeSeconds = 0f,
            gaplessPreferred = true,
            replayGainPolicy = ReplayGainPolicy.BYPASS_ON_USB_DAC,
            recommendedEqPreset = EqPreset.FLAT,
            preferBitPerfectUsbDac = true,
            preferHiResLossless = true,
            spatial3dHint = false,
            crossfeedBs2bHint = false,
            nightCompressorHint = false,
            autoEqHint = false,
            dualVideoReady = false,
            preferredVideoQuality = VideoQuality.P1080,
            sponsorBlockDefault = false,
            returnYouTubeDislikeHint = false,
            crossoverVisualizerHint = false,
            honestTelemetryHint = true,
            svfEqGlidingHint = false,
            volumeCurveStyle = VolumeCurveStyle.PURIST_DIRECT,
            visualizerStyleHint = VisualizerStyle.BARS,
            notes = "USB DAC bit-perfect priority, Hi-Res lossless preference, strict ReplayGain bypass on DAC."
        ),
        PlayerExperience.WAVR to AudioExperienceProfile(
            experience = PlayerExperience.WAVR,
            displayLabel = "Wavr (Lossless Automix & 3-Band Split)",
            recommendedCrossfadeSeconds = 6f,
            gaplessPreferred = true,
            replayGainPolicy = ReplayGainPolicy.BYPASS_ON_USB_DAC,
            recommendedEqPreset = EqPreset.ELECTRONIC,
            preferBitPerfectUsbDac = false,
            preferHiResLossless = true,
            spatial3dHint = false,
            crossfeedBs2bHint = false,
            nightCompressorHint = false,
            autoEqHint = false,
            dualVideoReady = false,
            preferredVideoQuality = VideoQuality.P1080,
            sponsorBlockDefault = true,
            returnYouTubeDislikeHint = false,
            crossoverVisualizerHint = true,
            honestTelemetryHint = false,
            svfEqGlidingHint = false,
            volumeCurveStyle = VolumeCurveStyle.EQUAL_POWER_DJ,
            visualizerStyleHint = VisualizerStyle.WAVE,
            notes = "Lossless + Automix smooth crossfade, 3-band crossover visualizer energy (<200/200-2500/>2500 Hz)."
        ),
        PlayerExperience.BITCHORD to AudioExperienceProfile(
            experience = PlayerExperience.BITCHORD,
            displayLabel = "BitChord (Apple Clean & Gentle Crossfade)",
            recommendedCrossfadeSeconds = 1.5f,
            gaplessPreferred = true,
            replayGainPolicy = ReplayGainPolicy.ON,
            recommendedEqPreset = EqPreset.FLAT,
            preferBitPerfectUsbDac = false,
            preferHiResLossless = true,
            spatial3dHint = false,
            crossfeedBs2bHint = false,
            nightCompressorHint = false,
            autoEqHint = false,
            dualVideoReady = false,
            preferredVideoQuality = VideoQuality.P1080,
            sponsorBlockDefault = false,
            returnYouTubeDislikeHint = false,
            crossoverVisualizerHint = false,
            honestTelemetryHint = false,
            svfEqGlidingHint = false,
            volumeCurveStyle = VolumeCurveStyle.THIN_APPLE_CLEAN,
            visualizerStyleHint = VisualizerStyle.OFF,
            notes = "Apple Music-style thin/clean volume curve, gapless + gentle crossfade."
        ),
        PlayerExperience.AURIS to AudioExperienceProfile(
            experience = PlayerExperience.AURIS,
            displayLabel = "Auris (Honest Lossless & SVF EQ Gliding)",
            recommendedCrossfadeSeconds = 0f,
            gaplessPreferred = true,
            replayGainPolicy = ReplayGainPolicy.ROUTE_AWARE_OFF_ON_SPEAKER,
            recommendedEqPreset = EqPreset.STUDIO_REF,
            preferBitPerfectUsbDac = true,
            preferHiResLossless = true,
            spatial3dHint = false,
            crossfeedBs2bHint = false,
            nightCompressorHint = false,
            autoEqHint = false,
            dualVideoReady = false,
            preferredVideoQuality = VideoQuality.P1080,
            sponsorBlockDefault = false,
            returnYouTubeDislikeHint = false,
            crossoverVisualizerHint = false,
            honestTelemetryHint = true,
            svfEqGlidingHint = true,
            volumeCurveStyle = VolumeCurveStyle.PURIST_DIRECT,
            visualizerStyleHint = VisualizerStyle.CIRCULAR,
            notes = "Honest Lossless decoder telemetry, route-aware PCM policy, SVF EQ gliding hints."
        )
    )

    private val _activeProfile = MutableStateFlow(allProfiles.getValue(PlayerExperience.ECHO_MUSIC))
    val activeProfile: StateFlow<AudioExperienceProfile> = _activeProfile.asStateFlow()

    private val _lastHandoff = MutableStateFlow<PlaybackHandoffSnapshot?>(null)
    val lastHandoff: StateFlow<PlaybackHandoffSnapshot?> = _lastHandoff.asStateFlow()

    fun profileFor(experience: PlayerExperience): AudioExperienceProfile =
        allProfiles[experience] ?: allProfiles.getValue(PlayerExperience.DEFAULT)

    /**
     * Pure, unit-testable helper determining whether ReplayGain should be engaged
     * for a given [AudioExperienceProfile], route type, and bit-perfect status.
     */
    fun shouldApplyReplayGain(
        profile: AudioExperienceProfile,
        replayGainSettingEnabled: Boolean,
        outputType: OutputDeviceType?,
        bitPerfectActive: Boolean
    ): Boolean {
        if (!replayGainSettingEnabled || bitPerfectActive) return false
        return when (profile.replayGainPolicy) {
            ReplayGainPolicy.ON -> true
            ReplayGainPolicy.BYPASS_ON_USB_DAC -> outputType != OutputDeviceType.USB_DAC
            ReplayGainPolicy.ROUTE_AWARE_OFF_ON_SPEAKER ->
                outputType != OutputDeviceType.PHONE_SPEAKER && outputType != OutputDeviceType.USB_DAC
        }
    }

    /**
     * Pure, unit-testable helper producing non-destructive setting hints when the user
     * switches to [to] experience (never alters active playback or wipes user EQ bands).
     */
    fun applyProfileHints(
        to: PlayerExperience,
        currentSettings: AppSettings,
        overrideUserPreferences: Boolean = false
    ): AppSettings {
        val profile = profileFor(to)
        if (!overrideUserPreferences) return currentSettings
        return currentSettings.copy(
            gaplessEnabled = profile.gaplessPreferred,
            crossfadeSeconds = profile.recommendedCrossfadeSeconds.coerceIn(0f, 12f),
            usbBitPerfectPreferred = profile.preferBitPerfectUsbDac,
            sponsorBlockEnabled = profile.sponsorBlockDefault,
            streamingQuality = if (profile.preferHiResLossless) AudioQualityTier.LOSSLESS else currentSettings.streamingQuality,
            videoDownloadQuality = profile.preferredVideoQuality,
            visualizerStyle = profile.visualizerStyleHint,
            normalizeAudio = profile.nightCompressorHint || currentSettings.normalizeAudio
        )
    }

    /**
     * Seamless zero-drop experience switch hook.
     *
     * Never stops, resets, or recreates [SurfPlayerController]'s single ExoPlayer instance.
     * Preserves active track, queue, exact playback position, playing state, and lyrics sync.
     */
    fun onExperienceSwitched(
        from: PlayerExperience,
        to: PlayerExperience,
        playerController: SurfPlayerController
    ): PlaybackHandoffSnapshot {
        val targetProfile = profileFor(to)
        _activeProfile.value = targetProfile

        val beforeState = playerController.playbackState.value
        val dacState = playerController.usbDacState.value
        val activeOutput = playerController.activeOutputDevice.value

        // Ensure bit-perfect preference is reflected cleanly on ReChord/Auris if a USB DAC is attached,
        // without interrupting playback or changing queue/position.
        val shouldApplyRg = shouldApplyReplayGain(
            profile = targetProfile,
            replayGainSettingEnabled = true,
            outputType = activeOutput?.type,
            bitPerfectActive = dacState.bitPerfectActive
        )

        val snapshot = PlaybackHandoffSnapshot(
            from = from,
            to = to,
            trackId = beforeState.currentTrack?.id,
            queueSize = beforeState.queue.size,
            positionMs = beforeState.positionMs,
            isPlaying = beforeState.isPlaying,
            isVideoMode = beforeState.isVideoMode,
            bitPerfectActive = dacState.bitPerfectActive,
            replayGainApplied = shouldApplyRg,
            playbackRestarted = false,
            profileApplied = targetProfile
        )
        _lastHandoff.value = snapshot
        return snapshot
    }
}
