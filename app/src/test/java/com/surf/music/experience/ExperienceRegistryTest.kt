package com.surf.music.experience

import androidx.compose.runtime.Composable
import com.surf.music.core.audio.ExperienceAudioAdapter
import com.surf.music.core.audio.ReplayGainPolicy
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceModule
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.ExperienceDescriptor
import com.surf.music.core.model.OutputDeviceType
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.VideoQuality
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ExperienceRegistryTest {

    private class FakeExperienceModule(
        override val descriptor: ExperienceDescriptor
    ) : ExperienceModule {
        @Composable
        override fun Content(context: ExperienceContext) {
            // Headless unit-test fake
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Before
    fun setUp() {
        ExperienceRegistry.resetForTest()
    }

    @After
    fun tearDown() {
        ExperienceRegistry.resetForTest()
    }

    @Test
    fun defaultExperience_isEchoMusic() {
        assertEquals(PlayerExperience.ECHO_MUSIC, PlayerExperience.DEFAULT)
        assertEquals(PlayerExperience.ECHO_MUSIC, ExperienceRegistry.activeExperience.value)
        assertEquals(PlayerExperience.ECHO_MUSIC, AppSettings().selectedExperience)
        assertTrue(ExperienceRegistry.descriptorFor(PlayerExperience.ECHO_MUSIC).isDefault)
    }

    @Test
    fun allSevenExperiences_haveUniqueIdsAndNonEmptyMetadata() {
        val entries = PlayerExperience.entries
        assertEquals(7, entries.size)
        assertEquals(
            setOf(
                PlayerExperience.ECHO_MUSIC,
                PlayerExperience.SIMPMUSIC,
                PlayerExperience.MEETUBE,
                PlayerExperience.RECHORD,
                PlayerExperience.WAVR,
                PlayerExperience.BITCHORD,
                PlayerExperience.AURIS
            ),
            entries.toSet()
        )

        val descriptors = ExperienceRegistry.getAllDescriptors()
        assertEquals(7, descriptors.size)
        assertEquals(7, descriptors.map { it.id }.toSet().size)
        assertEquals(7, descriptors.map { it.displayName }.toSet().size)
        assertEquals(1, descriptors.count { it.isDefault })

        descriptors.forEach { d ->
            assertTrue("id blank for ${d.experience}", d.id.isNotBlank())
            assertTrue("displayName blank for ${d.experience}", d.displayName.isNotBlank())
            assertTrue("tagline blank for ${d.experience}", d.tagline.isNotBlank())
            assertTrue("sourceRepo blank for ${d.experience}", d.sourceRepo.isNotBlank())
            assertTrue("license blank for ${d.experience}", d.license.isNotBlank())
            assertTrue("capabilities empty for ${d.experience}", d.capabilities.isNotEmpty())
        }
    }

    @Test
    fun allSevenExperiences_haveDistinctAudioProfiles() {
        assertEquals(7, ExperienceAudioAdapter.allProfiles.size)
        val labels = ExperienceAudioAdapter.allProfiles.values.map { it.displayLabel }.toSet()
        assertEquals(7, labels.size)

        assertTrue(ExperienceAudioAdapter.profileFor(PlayerExperience.ECHO_MUSIC).spatial3dHint)
        assertTrue(ExperienceAudioAdapter.profileFor(PlayerExperience.SIMPMUSIC).crossfeedBs2bHint)
        assertEquals(
            VideoQuality.P2160,
            ExperienceAudioAdapter.profileFor(PlayerExperience.MEETUBE).preferredVideoQuality
        )
        assertTrue(ExperienceAudioAdapter.profileFor(PlayerExperience.RECHORD).preferBitPerfectUsbDac)
        assertTrue(ExperienceAudioAdapter.profileFor(PlayerExperience.WAVR).crossoverVisualizerHint)
        assertTrue(ExperienceAudioAdapter.profileFor(PlayerExperience.AURIS).honestTelemetryHint)
        assertTrue(ExperienceAudioAdapter.profileFor(PlayerExperience.AURIS).svfEqGlidingHint)
    }

    @Test
    fun switchForwardAndBackThroughAllSeven_invokesBeforeSwitchAndPreservesOrder() {
        val fakeModules = ExperienceRegistry.defaultDescriptors.map { FakeExperienceModule(it) }
        ExperienceRegistry.registerAll(fakeModules)

        assertEquals(7, ExperienceRegistry.getRegisteredExperiences().size)
        PlayerExperience.entries.forEach { assertTrue(ExperienceRegistry.isRegistered(it)) }

        val transitions = mutableListOf<Pair<PlayerExperience, PlayerExperience>>()
        val forwardOrder = listOf(
            PlayerExperience.SIMPMUSIC,
            PlayerExperience.MEETUBE,
            PlayerExperience.RECHORD,
            PlayerExperience.WAVR,
            PlayerExperience.BITCHORD,
            PlayerExperience.AURIS,
            PlayerExperience.ECHO_MUSIC
        )

        forwardOrder.forEach { target ->
            val resolved = ExperienceRegistry.switchExperience(target) { from, to ->
                transitions.add(from to to)
            }
            assertEquals(target, resolved)
            assertEquals(target, ExperienceRegistry.activeExperience.value)
            assertNull(ExperienceRegistry.lastSwitchError.value)
        }

        assertEquals(7, transitions.size)
        assertEquals(PlayerExperience.ECHO_MUSIC to PlayerExperience.SIMPMUSIC, transitions.first())
        assertEquals(PlayerExperience.AURIS to PlayerExperience.ECHO_MUSIC, transitions.last())
        assertEquals(PlayerExperience.AURIS, ExperienceRegistry.previousExperience.value)
    }

    @Test
    fun switchToMissingModule_fallsBackSafelyToEchoMusicWithError() {
        val echoOnly = FakeExperienceModule(
            ExperienceRegistry.descriptorFor(PlayerExperience.ECHO_MUSIC)
        )
        ExperienceRegistry.register(echoOnly)

        val resolved = ExperienceRegistry.switchExperience(PlayerExperience.AURIS)
        assertEquals(PlayerExperience.ECHO_MUSIC, resolved)
        assertEquals(PlayerExperience.ECHO_MUSIC, ExperienceRegistry.activeExperience.value)
        assertNotNull(ExperienceRegistry.lastSwitchError.value)

        ExperienceRegistry.clearError()
        assertNull(ExperienceRegistry.lastSwitchError.value)
    }

    @Test
    fun fallbackToDefault_recordsPreviousExperienceAndReason() {
        ExperienceRegistry.registerAll(
            ExperienceRegistry.defaultDescriptors.map { FakeExperienceModule(it) }
        )
        ExperienceRegistry.switchExperience(PlayerExperience.RECHORD)
        ExperienceRegistry.fallbackToDefault("Render failure")

        assertEquals(PlayerExperience.ECHO_MUSIC, ExperienceRegistry.activeExperience.value)
        assertEquals(PlayerExperience.RECHORD, ExperienceRegistry.previousExperience.value)
        assertEquals("Render failure", ExperienceRegistry.lastSwitchError.value)
    }

    @Test
    fun experienceIdParsing_roundTripsAndFallsBackOnInvalidInput() {
        PlayerExperience.entries.forEach { exp ->
            assertEquals(exp, PlayerExperience.fromIdOrDefault(exp.id))
            assertEquals(exp, PlayerExperience.fromIdOrDefault(exp.name))
            assertEquals(exp, PlayerExperience.fromIdOrDefault("  ${exp.id.uppercase()}  "))
        }

        assertEquals(PlayerExperience.ECHO_MUSIC, PlayerExperience.fromIdOrDefault(null))
        assertEquals(PlayerExperience.ECHO_MUSIC, PlayerExperience.fromIdOrDefault(""))
        assertEquals(PlayerExperience.ECHO_MUSIC, PlayerExperience.fromIdOrDefault("nonexistent_player"))
    }

    @Test
    fun backupRestoreJson_preservesSelectedExperienceAcrossRestart() {
        val original = AppSettings(
            selectedExperience = PlayerExperience.AURIS,
            crossfadeSeconds = 3.5f,
            gaplessEnabled = true,
            replayGainEnabled = true,
            streamingQuality = AudioQualityTier.HI_RES
        )
        val encoded = json.encodeToString(original)
        assertTrue(encoded.contains("\"selectedExperience\":\"AURIS\""))

        val restored = json.decodeFromString<AppSettings>(encoded)
        assertEquals(PlayerExperience.AURIS, restored.selectedExperience)
        assertEquals(original.crossfadeSeconds, restored.crossfadeSeconds, 0.001f)
        assertEquals(original.streamingQuality, restored.streamingQuality)

        // Legacy backup without selectedExperience defaults cleanly to ECHO_MUSIC
        val legacy = json.decodeFromString<AppSettings>("""{"gaplessEnabled":true}""")
        assertEquals(PlayerExperience.ECHO_MUSIC, legacy.selectedExperience)
    }

    @Test
    fun audioAdapter_replayGainPolicyAndNonDestructiveHints() {
        val rechord = ExperienceAudioAdapter.profileFor(PlayerExperience.RECHORD)
        assertEquals(ReplayGainPolicy.BYPASS_ON_USB_DAC, rechord.replayGainPolicy)
        assertFalse(
            ExperienceAudioAdapter.shouldApplyReplayGain(
                profile = rechord,
                replayGainSettingEnabled = true,
                outputType = OutputDeviceType.USB_DAC,
                bitPerfectActive = true
            )
        )
        assertTrue(
            ExperienceAudioAdapter.shouldApplyReplayGain(
                profile = rechord,
                replayGainSettingEnabled = true,
                outputType = OutputDeviceType.WIRED_HEADPHONES,
                bitPerfectActive = false
            )
        )

        val userSettings = AppSettings(
            selectedExperience = PlayerExperience.ECHO_MUSIC,
            crossfadeSeconds = 5f,
            videoDownloadQuality = VideoQuality.P1440
        )
        val nonDestructive = ExperienceAudioAdapter.applyProfileHints(
            to = PlayerExperience.MEETUBE,
            currentSettings = userSettings,
            overrideUserPreferences = false
        )
        assertEquals(PlayerExperience.ECHO_MUSIC, nonDestructive.selectedExperience)
        assertEquals(5f, nonDestructive.crossfadeSeconds, 0.001f)
        assertEquals(VideoQuality.P1440, nonDestructive.videoDownloadQuality)

        val overridden = ExperienceAudioAdapter.applyProfileHints(
            to = PlayerExperience.MEETUBE,
            currentSettings = userSettings,
            overrideUserPreferences = true
        )
        assertEquals(VideoQuality.P2160, overridden.videoDownloadQuality)
    }
}
