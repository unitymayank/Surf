package com.surf.music.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AudioCodec(val isLossless: Boolean, val displayName: String) {
    FLAC(true, "FLAC"),
    ALAC(true, "ALAC"),
    WAV(true, "WAV / PCM"),
    DSD(true, "DSD"),
    OPUS(false, "Opus"),
    AAC(false, "AAC"),
    MP3(false, "MP3"),
    OGG_VORBIS(false, "Vorbis"),
    UNKNOWN(false, "Unknown")
}

@Serializable
data class AudioFidelityBreakdown(
    val codecScore: Int,
    val sampleRateScore: Int,
    val bitDepthScore: Int,
    val bitrateScore: Int,
    val channelScore: Int,
    val usbDacBonus: Int,
    val dynamicRangeNote: String
)

@Serializable
data class AudioFidelityScore(
    val totalScore: Int,
    val tier: AudioQualityTier,
    val codec: AudioCodec,
    val sampleRateHz: Int,
    val bitDepth: Int,
    val bitrateKbps: Int,
    val channels: Int,
    val isBitPerfect: Boolean,
    val label: String,
    val detailLine: String,
    val breakdown: AudioFidelityBreakdown
)

@Serializable
data class EqualizerBand(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val gainDb: Float
)

@Serializable
enum class EqPreset(val label: String, val gainsDb: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    BASS_BOOST("Bass Boost", listOf(6f, 5f, 3.5f, 1.5f, 0f, 0f, 0f, 0f, 1f, 1.5f)),
    VOCAL("Vocal Clarity", listOf(-2f, -1f, 0f, 2f, 4f, 4.5f, 3f, 1f, 0f, -1f)),
    ACOUSTIC("Acoustic", listOf(3f, 2.5f, 1f, 0f, 1.5f, 2f, 2.5f, 3f, 2.5f, 1.5f)),
    ELECTRONIC("Electronic", listOf(5f, 4f, 1.5f, -1f, -1.5f, 1f, 2.5f, 4f, 4.5f, 4f)),
    ROCK("Rock", listOf(4f, 3f, 1.5f, -0.5f, -1f, 1f, 2.5f, 3.5f, 3.5f, 3f)),
    CLASSICAL("Classical", listOf(3.5f, 2.5f, 1f, 0f, 0f, 0f, -0.5f, 1.5f, 2.5f, 3f)),
    HIP_HOP("Hip-Hop", listOf(5.5f, 4.5f, 2f, 0.5f, -1f, -0.5f, 1f, 1.5f, 2.5f, 3f)),
    LATE_NIGHT("Late Night", listOf(2f, 1.5f, 0.5f, -0.5f, -1f, 0f, 1f, 0.5f, -1f, -2f)),
    STUDIO_REF("Studio Ref", listOf(0.5f, 0f, 0f, 0f, 0.5f, 0.5f, 0f, 0.5f, 1f, 0.5f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
}

@Serializable
data class EqualizerState(
    val enabled: Boolean = false,
    val preset: EqPreset = EqPreset.FLAT,
    val bands: List<EqualizerBand> = defaultEqBands(),
    val preampDb: Float = 0f,
    val bassBoostStrength: Float = 0f,
    val virtualizerStrength: Float = 0f,
    val balance: Float = 0f
) {
    companion object {
        val FREQUENCIES_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
        val LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

        fun defaultEqBands(gains: List<Float> = EqPreset.FLAT.gainsDb): List<EqualizerBand> =
            FREQUENCIES_HZ.mapIndexed { idx, freq ->
                EqualizerBand(
                    index = idx,
                    centerFreqHz = freq,
                    label = LABELS[idx],
                    gainDb = gains.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
                )
            }
    }
}

@Serializable
enum class OutputDeviceType {
    PHONE_SPEAKER,
    WIRED_HEADPHONES,
    BLUETOOTH_A2DP,
    BLUETOOTH_LE_AUDIO,
    USB_DAC,
    CAST_OR_REMOTE
}

@Serializable
data class AudioOutputDevice(
    val id: String,
    val name: String,
    val type: OutputDeviceType,
    val sampleRateHz: Int = 48000,
    val bitDepth: Int = 16,
    val channels: Int = 2,
    val isActive: Boolean = false,
    val supportsBitPerfect: Boolean = false
)

@Serializable
data class UsbDacState(
    val isConnected: Boolean = false,
    val deviceName: String? = null,
    val vendorId: Int? = null,
    val productId: Int? = null,
    val bitPerfectEnabled: Boolean = false,
    val bitPerfectActive: Boolean = false,
    val negotiatedSampleRateHz: Int = 0,
    val negotiatedBitDepth: Int = 0,
    val supportedSampleRatesHz: List<Int> = emptyList(),
    val exclusiveModeRequested: Boolean = false,
    val statusMessage: String = "No USB DAC detected"
)
