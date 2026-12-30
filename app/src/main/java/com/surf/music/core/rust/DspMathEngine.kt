package com.surf.music.core.rust

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * DSP / Equalizer math engine mirroring rust-core.
 * Guards against NaN/Inf and extreme values on every function.
 */
object DspMathEngine {

    data class BiquadCoefficients(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    )

    /**
     * Converts ReplayGain dB adjustment to linear multiplier with peak clipping guard.
     */
    fun replayGainToLinear(
        trackGainDb: Float,
        preampDb: Float = 0f,
        trackPeak: Float = 1.0f,
        preventClipping: Boolean = true
    ): Float {
        val safeGain = if (trackGainDb.isFinite()) trackGainDb.coerceIn(-24f, 24f) else 0f
        val safePreamp = if (preampDb.isFinite()) preampDb.coerceIn(-12f, 12f) else 0f
        val safePeak = if (trackPeak.isFinite() && trackPeak > 0f) trackPeak.coerceIn(0.01f, 4f) else 1f

        var linear = 10.0.pow(((safeGain + safePreamp) / 20.0)).toFloat()
        if (preventClipping && safePeak * linear > 1.0f) {
            linear = 1.0f / safePeak
        }
        return if (linear.isFinite()) linear.coerceIn(0.01f, 2.0f) else 1.0f
    }

    /**
     * Equal-power crossfade curve for normalized progress t in [0, 1].
     * Returns Pair(outgoingVolume, incomingVolume).
     */
    fun equalPowerCrossfade(progress: Float): Pair<Float, Float> {
        val t = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        val angle = t * (PI / 2.0)
        return cos(angle).toFloat().coerceIn(0f, 1f) to sin(angle).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Computes normalized RBJ Audio EQ Cookbook peaking biquad coefficients for one EQ band.
     */
    fun peakingEqCoefficients(
        sampleRateHz: Double,
        centerFreqHz: Double,
        gainDb: Double,
        q: Double = 1.41
    ): BiquadCoefficients {
        val fs = if (sampleRateHz.isFinite() && sampleRateHz > 0) sampleRateHz.coerceIn(8000.0, 384_000.0) else 48_000.0
        val f0 = if (centerFreqHz.isFinite()) centerFreqHz.coerceIn(20.0, fs * 0.45) else 1000.0
        val safeGain = if (gainDb.isFinite()) gainDb.coerceIn(-12.0, 12.0) else 0.0
        val safeQ = if (q.isFinite() && q > 0.0) q.coerceIn(0.1, 20.0) else 1.41

        val a = 10.0.pow(safeGain / 40.0)
        val omega = 2.0 * PI * f0 / fs
        val sinW = sin(omega)
        val cosW = cos(omega)
        val alpha = sinW / (2.0 * safeQ)

        val b0 = 1.0 + alpha * a
        val b1 = -2.0 * cosW
        val b2 = 1.0 - alpha * a
        val a0 = 1.0 + alpha / a
        val a1 = -2.0 * cosW
        val a2 = 1.0 - alpha / a

        return BiquadCoefficients(
            b0 = b0 / a0,
            b1 = b1 / a0,
            b2 = b2 / a0,
            a1 = a1 / a0,
            a2 = a2 / a0
        )
    }

    /**
     * Generates smooth visualizer band energies [0f..1f] from time/amplitude or raw FFT bytes.
     * Used by the wavr-style frequency visualizer.
     */
    fun computeVisualizerBands(
        rawWaveform: ByteArray?,
        bandCount: Int = 32,
        previous: FloatArray? = null,
        smoothing: Float = 0.65f
    ): FloatArray {
        val count = bandCount.coerceIn(4, 128)
        val out = FloatArray(count)
        if (rawWaveform == null || rawWaveform.isEmpty()) {
            for (i in 0 until count) {
                val prev = previous?.getOrNull(i) ?: 0f
                out[i] = (prev * 0.85f).coerceIn(0f, 1f)
            }
            return out
        }

        val chunkSize = (rawWaveform.size / count).coerceAtLeast(1)
        val alpha = if (smoothing.isFinite()) smoothing.coerceIn(0f, 0.95f) else 0.65f
        for (i in 0 until count) {
            val start = i * chunkSize
            val end = (start + chunkSize).coerceAtMost(rawWaveform.size)
            var sumSq = 0.0
            for (j in start until end) {
                val sample = ((rawWaveform[j].toInt() and 0xFF) - 128) / 128.0
                sumSq += sample * sample
            }
            val rms = sqrt(sumSq / (end - start).coerceAtLeast(1)).toFloat()
            val normalized = (rms * 2.8f).coerceIn(0f, 1f)
            val prev = previous?.getOrNull(i) ?: 0f
            out[i] = (prev * alpha + normalized * (1f - alpha)).coerceIn(0f, 1f)
        }
        return out
    }
}
