package com.surf.music.core.experience

import com.surf.music.core.model.ExperienceCapability
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.PlayerExperience
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Central registry managing all 7 Surf player experiences.
 * Guarantees:
 * - [PlayerExperience.ECHO_MUSIC] is the default experience.
 * - Safe fallback to [PlayerExperience.ECHO_MUSIC] if any module is missing or fails to render.
 * - Single shared audio session (never creates duplicate ExoPlayer or MediaLibraryService).
 */
object ExperienceRegistry {

    private val modules = LinkedHashMap<PlayerExperience, ExperienceModule>()

    private val _activeExperience = MutableStateFlow(PlayerExperience.DEFAULT)
    val activeExperience: StateFlow<PlayerExperience> = _activeExperience.asStateFlow()

    private val _previousExperience = MutableStateFlow<PlayerExperience?>(null)
    val previousExperience: StateFlow<PlayerExperience?> = _previousExperience.asStateFlow()

    private val _lastSwitchError = MutableStateFlow<String?>(null)
    val lastSwitchError: StateFlow<String?> = _lastSwitchError.asStateFlow()

    val defaultDescriptors: List<ExperienceDescriptor> = listOf(
        ExperienceDescriptor(
            experience = PlayerExperience.ECHO_MUSIC,
            capabilities = listOf(
                ExperienceCapability.CROSSMIX_DJ,
                ExperienceCapability.AUDIO_LAB,
                ExperienceCapability.WORD_LYRICS,
                ExperienceCapability.USB_DAC
            )
        ),
        ExperienceDescriptor(
            experience = PlayerExperience.SIMPMUSIC,
            capabilities = listOf(
                ExperienceCapability.WAVY_SEEK,
                ExperienceCapability.SPONSOR_BLOCK,
                ExperienceCapability.WORD_LYRICS,
                ExperienceCapability.AUDIO_LAB
            )
        ),
        ExperienceDescriptor(
            experience = PlayerExperience.MEETUBE,
            capabilities = listOf(
                ExperienceCapability.VIDEO_4K,
                ExperienceCapability.SPONSOR_BLOCK,
                ExperienceCapability.WORD_LYRICS,
                ExperienceCapability.MESH_GRADIENT
            )
        ),
        ExperienceDescriptor(
            experience = PlayerExperience.RECHORD,
            capabilities = listOf(
                ExperienceCapability.VINYL_SKINS,
                ExperienceCapability.USB_DAC,
                ExperienceCapability.LOSSLESS_TELEMETRY,
                ExperienceCapability.WORD_LYRICS
            )
        ),
        ExperienceDescriptor(
            experience = PlayerExperience.WAVR,
            capabilities = listOf(
                ExperienceCapability.SPOTIFY_SYNC,
                ExperienceCapability.MESH_GRADIENT,
                ExperienceCapability.WORD_LYRICS,
                ExperienceCapability.AUDIO_LAB
            )
        ),
        ExperienceDescriptor(
            experience = PlayerExperience.BITCHORD,
            capabilities = listOf(
                ExperienceCapability.MESH_GRADIENT,
                ExperienceCapability.WORD_LYRICS,
                ExperienceCapability.LOSSLESS_TELEMETRY,
                ExperienceCapability.AUDIO_LAB
            )
        ),
        ExperienceDescriptor(
            experience = PlayerExperience.AURIS,
            capabilities = listOf(
                ExperienceCapability.LOSSLESS_TELEMETRY,
                ExperienceCapability.CLICK_WHEEL,
                ExperienceCapability.USB_DAC,
                ExperienceCapability.AUDIO_LAB
            )
        )
    )

    fun register(module: ExperienceModule) {
        modules[module.descriptor.experience] = module
    }

    fun registerAll(list: List<ExperienceModule>) {
        list.forEach(::register)
    }

    fun getModule(experience: PlayerExperience): ExperienceModule? =
        modules[experience] ?: modules[PlayerExperience.DEFAULT]

    fun getRegisteredExperiences(): List<PlayerExperience> =
        if (modules.isEmpty()) PlayerExperience.entries else modules.keys.toList()

    fun getAllDescriptors(): List<ExperienceDescriptor> =
        PlayerExperience.entries.map { exp ->
            modules[exp]?.descriptor ?: defaultDescriptors.first { it.experience == exp }
        }

    fun descriptorFor(experience: PlayerExperience): ExperienceDescriptor =
        modules[experience]?.descriptor ?: defaultDescriptors.first { it.experience == experience }

    fun isRegistered(experience: PlayerExperience): Boolean = modules.containsKey(experience)

    fun switchExperience(
        target: PlayerExperience,
        onBeforeSwitch: ((from: PlayerExperience, to: PlayerExperience) -> Unit)? = null
    ): PlayerExperience {
        val current = _activeExperience.value
        val resolved = if (modules.isEmpty() || modules.containsKey(target)) {
            target
        } else {
            _lastSwitchError.value = "${target.displayName} module unavailable — fell back to Echo Music"
            PlayerExperience.DEFAULT
        }
        if (resolved != current) {
            runCatching { onBeforeSwitch?.invoke(current, resolved) }
            _previousExperience.value = current
            _activeExperience.value = resolved
        }
        if (resolved == target) {
            _lastSwitchError.value = null
        }
        return resolved
    }

    fun fallbackToDefault(reason: String) {
        val current = _activeExperience.value
        if (current != PlayerExperience.DEFAULT) {
            _previousExperience.value = current
        }
        _activeExperience.value = PlayerExperience.DEFAULT
        _lastSwitchError.value = reason
    }

    fun clearError() {
        _lastSwitchError.update { null }
    }

    fun resetForTest() {
        modules.clear()
        _activeExperience.value = PlayerExperience.DEFAULT
        _previousExperience.value = null
        _lastSwitchError.value = null
    }
}
