package com.surf.music.core.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import com.surf.music.core.model.EqPreset
import com.surf.music.core.model.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Safely binds Surf's 10-band EQ state to Android audio effects (Equalizer, BassBoost, Virtualizer).
 * All band levels and strengths are strictly NaN-safe and clamped to hardware limits.
 * Supports bit-perfect bypass when a USB DAC is active.
 */
class SurfEqualizerController {

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var boundSessionId: Int = 0
    private var bypassedForBitPerfect: Boolean = false

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == boundSessionId) return
        release()
        val ok = runCatching {
            equalizer = Equalizer(0, audioSessionId)
            bassBoost = BassBoost(0, audioSessionId)
            virtualizer = Virtualizer(0, audioSessionId)
            applyCurrentState()
        }.isSuccess
        if (ok) {
            boundSessionId = audioSessionId
        } else {
            release()
        }
    }

    fun setBypassedForBitPerfect(bypassed: Boolean) {
        if (bypassedForBitPerfect == bypassed) return
        bypassedForBitPerfect = bypassed
        applyCurrentState()
    }

    fun updateState(newState: EqualizerState) {
        val clamped = newState.copy(
            preampDb = safeClamp(newState.preampDb, -12f, 12f, 0f),
            bassBoostStrength = safeClamp(newState.bassBoostStrength, 0f, 1f, 0f),
            virtualizerStrength = safeClamp(newState.virtualizerStrength, 0f, 1f, 0f),
            balance = safeClamp(newState.balance, -1f, 1f, 0f),
            bands = newState.bands.map { it.copy(gainDb = safeClamp(it.gainDb, -12f, 12f, 0f)) }
        )
        _state.value = clamped
        applyCurrentState()
    }

    fun setEnabled(enabled: Boolean) {
        updateState(_state.value.copy(enabled = enabled))
    }

    fun selectPreset(preset: EqPreset) {
        val bands = EqualizerState.defaultEqBands(preset.gainsDb)
        updateState(_state.value.copy(preset = preset, bands = bands))
    }

    fun setBandGain(index: Int, gainDb: Float) {
        val safeGain = safeClamp(gainDb, -12f, 12f, 0f)
        val updated = _state.value.bands.map { band ->
            if (band.index == index) band.copy(gainDb = safeGain) else band
        }
        updateState(_state.value.copy(preset = EqPreset.CUSTOM, bands = updated))
    }

    private fun applyCurrentState() {
        val st = _state.value
        val active = st.enabled && !bypassedForBitPerfect
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = active
                if (active) {
                    val range = eq.bandLevelRange ?: shortArrayOf(-1500, 1500)
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val hwBands = eq.numberOfBands.toInt()
                    for (i in 0 until hwBands) {
                        val centerHz = eq.getCenterFreq(i.toShort()) / 1000
                        val nearest = st.bands.minByOrNull { kotlin.math.abs(it.centerFreqHz - centerHz) }
                        val targetMb = (((nearest?.gainDb ?: 0f) + st.preampDb) * 100f)
                            .roundToInt()
                            .coerceIn(minMb, maxMb)
                        eq.setBandLevel(i.toShort(), targetMb.toShort())
                    }
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = active && st.bassBoostStrength > 0.01f
                if (bb.strengthSupported) {
                    bb.setStrength((st.bassBoostStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { v ->
                v.enabled = active && st.virtualizerStrength > 0.01f
                if (v.strengthSupported) {
                    v.setStrength((st.virtualizerStrength * 1000f).roundToInt().coerceIn(0, 1000).toShort())
                }
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        boundSessionId = 0
    }

    private fun safeClamp(value: Float, min: Float, max: Float, fallback: Float): Float =
        if (value.isFinite()) value.coerceIn(min, max) else fallback
}
