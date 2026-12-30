package com.surf.music.core.rust

import com.surf.music.core.model.AudioCodec
import com.surf.music.core.model.AudioFidelityBreakdown
import com.surf.music.core.model.AudioFidelityScore
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.Track

/**
 * Auris/ReChord-inspired Audio Fidelity scoring engine (0–100).
 * Evaluates codec, sample rate, bit depth, bitrate, channels, and USB DAC bit-perfect path.
 */
object AudioFidelityEngine {

    fun parseCodec(raw: String?): AudioCodec {
        val norm = raw?.trim()?.uppercase().orEmpty()
        return when {
            norm.contains("FLAC") -> AudioCodec.FLAC
            norm.contains("ALAC") -> AudioCodec.ALAC
            norm.contains("DSD") || norm.contains("DSF") || norm.contains("DFF") -> AudioCodec.DSD
            norm.contains("WAV") || norm.contains("PCM") -> AudioCodec.WAV
            norm.contains("OPUS") -> AudioCodec.OPUS
            norm.contains("AAC") || norm.contains("M4A") || norm.contains("MP4A") -> AudioCodec.AAC
            norm.contains("VORBIS") || norm.contains("OGG") -> AudioCodec.OGG_VORBIS
            norm.contains("MP3") || norm.contains("MPEG") -> AudioCodec.MP3
            else -> AudioCodec.UNKNOWN
        }
    }

    fun score(
        track: Track,
        isUsbDacConnected: Boolean = false,
        isBitPerfectActive: Boolean = false
    ): AudioFidelityScore = score(
        codecRaw = track.codec,
        bitrateKbps = track.bitrateKbps,
        sampleRateHz = track.sampleRateHz,
        bitDepth = track.bitDepth,
        channels = track.channels,
        isUsbDacConnected = isUsbDacConnected,
        isBitPerfectActive = isBitPerfectActive
    )

    fun score(
        codecRaw: String,
        bitrateKbps: Int,
        sampleRateHz: Int,
        bitDepth: Int,
        channels: Int = 2,
        isUsbDacConnected: Boolean = false,
        isBitPerfectActive: Boolean = false
    ): AudioFidelityScore {
        val codec = parseCodec(codecRaw)
        val safeRate = sampleRateHz.coerceAtLeast(8000)
        val safeDepth = bitDepth.coerceIn(8, 32)
        val safeBitrate = bitrateKbps.coerceAtLeast(0)
        val safeChannels = channels.coerceIn(1, 8)

        // Codec weight (max 30)
        val codecScore = when (codec) {
            AudioCodec.DSD -> 30
            AudioCodec.FLAC, AudioCodec.ALAC, AudioCodec.WAV -> 28
            AudioCodec.OPUS -> 21
            AudioCodec.AAC -> 18
            AudioCodec.OGG_VORBIS -> 17
            AudioCodec.MP3 -> 13
            AudioCodec.UNKNOWN -> 10
        }

        // Sample rate weight (max 22)
        val sampleRateScore = when {
            safeRate >= 192_000 -> 22
            safeRate >= 96_000 -> 20
            safeRate >= 88_200 -> 19
            safeRate >= 48_000 -> 15
            safeRate >= 44_100 -> 13
            safeRate >= 32_000 -> 8
            else -> 4
        }

        // Bit depth weight (max 18)
        val bitDepthScore = when {
            safeDepth >= 32 -> 18
            safeDepth >= 24 -> 16
            safeDepth >= 16 -> 11
            else -> 5
        }

        // Bitrate weight (max 18)
        val bitrateScore = when {
            codec.isLossless && safeBitrate >= 1411 -> 18
            codec.isLossless && safeBitrate >= 700 -> 16
            safeBitrate >= 320 -> 14
            safeBitrate >= 256 -> 13
            safeBitrate >= 160 -> 11
            safeBitrate >= 128 -> 8
            safeBitrate >= 64 -> 5
            else -> 2
        }

        // Channel layout weight (max 4)
        val channelScore = when {
            safeChannels >= 6 -> 4
            safeChannels >= 2 -> 4
            else -> 1
        }

        // USB DAC bit-perfect bonus (max 8)
        val bitPerfect = isUsbDacConnected && isBitPerfectActive
        val usbDacBonus = when {
            bitPerfect -> 8
            isUsbDacConnected -> 4
            else -> 0
        }

        val total = (codecScore + sampleRateScore + bitDepthScore + bitrateScore + channelScore + usbDacBonus)
            .coerceIn(0, 100)

        val tier = when {
            bitPerfect && codec.isLossless -> AudioQualityTier.BIT_PERFECT
            codec.isLossless && (safeRate > 48_000 || safeDepth >= 24) -> AudioQualityTier.HI_RES
            codec.isLossless -> AudioQualityTier.LOSSLESS
            total >= 68 || safeBitrate >= 256 -> AudioQualityTier.HIGH
            total >= 48 || safeBitrate >= 128 -> AudioQualityTier.STANDARD
            else -> AudioQualityTier.LOW
        }

        val dynamicRangeNote = when {
            codec.isLossless && safeDepth >= 24 -> "Studio dynamic headroom (24-bit+)"
            codec.isLossless -> "CD-grade lossless fidelity"
            codec == AudioCodec.OPUS && safeBitrate >= 160 -> "Transparent perceptual Opus"
            else -> "Lossy compressed stream"
        }

        val khz = if (safeRate % 1000 == 0) "${safeRate / 1000} kHz" else String.format("%.1f kHz", safeRate / 1000.0)
        val detailLine = buildString {
            append(codec.displayName)
            append(" · ")
            append("$safeDepth-bit / $khz")
            if (safeBitrate > 0) append(" · ${safeBitrate} kbps")
            if (bitPerfect) append(" · Bit-Perfect")
        }

        return AudioFidelityScore(
            totalScore = total,
            tier = tier,
            codec = codec,
            sampleRateHz = safeRate,
            bitDepth = safeDepth,
            bitrateKbps = safeBitrate,
            channels = safeChannels,
            isBitPerfect = bitPerfect,
            label = tier.label,
            detailLine = detailLine,
            breakdown = AudioFidelityBreakdown(
                codecScore = codecScore,
                sampleRateScore = sampleRateScore,
                bitDepthScore = bitDepthScore,
                bitrateScore = bitrateScore,
                channelScore = channelScore,
                usbDacBonus = usbDacBonus,
                dynamicRangeNote = dynamicRangeNote
            )
        )
    }
}
