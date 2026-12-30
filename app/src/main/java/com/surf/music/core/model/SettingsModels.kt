package com.surf.music.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SkinType(val label: String, val subtitle: String) {
    LIQUID_GLASS("Liquid Glass", "Frosted Apple-style refraction"),
    BITCHORD("BitChord", "Clean Apple Music mesh"),
    VINYL("Vinyl", "Spinning turntable & tonearm"),
    POSTER("Poster", "Bold editorial typography"),
    VIDEO_MODE("Video", "Dual audio / 4K video"),
    MINIMALIST("Minimalist", "Pure focus, zero distraction")
}

@Serializable
enum class LyricsStyle(val label: String, val subtitle: String) {
    KARAOKE_WORD("Word Karaoke", "Glowing word-by-word fill"),
    SYLLABLE_FLUID("Syllable Fluid", "Silky liquid syllable sweep"),
    APPLE_BLUR("Classic Blur", "Depth-of-field active line"),
    CENTERED_EDITORIAL("Editorial", "Centered large-type poster"),
    TRANSLATION_DUAL("Translation", "Side-by-side translation & romanization")
}

@Serializable
enum class VisualizerStyle(val label: String) {
    BARS("Spectrum Bars"),
    WAVE("Fluid Wave"),
    CIRCULAR("Circular Halo"),
    OFF("Off")
}

@Serializable
enum class ThemeMode(val label: String) {
    DARK("Deep Dark"),
    AMOLED("OLED Black"),
    LIGHT("Daylight"),
    SYSTEM("System")
}

@Serializable
data class AppSettings(
    val selectedExperience: PlayerExperience = PlayerExperience.ECHO_MUSIC,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColors: Boolean = true,
    val albumArtMeshEnabled: Boolean = true,
    val liquidGlassEnabled: Boolean = true,
    val skinType: SkinType = SkinType.LIQUID_GLASS,
    val lyricsStyle: LyricsStyle = LyricsStyle.KARAOKE_WORD,
    val visualizerStyle: VisualizerStyle = VisualizerStyle.BARS,
    val streamingQuality: AudioQualityTier = AudioQualityTier.HIGH,
    val downloadQuality: AudioQualityTier = AudioQualityTier.LOSSLESS,
    val videoDownloadQuality: VideoQuality = VideoQuality.P1080,
    val gaplessEnabled: Boolean = true,
    val crossfadeSeconds: Float = 0f,
    val replayGainEnabled: Boolean = true,
    val replayGainPreampDb: Float = 0f,
    val normalizeAudio: Boolean = true,
    val usbBitPerfectPreferred: Boolean = true,
    val sponsorBlockEnabled: Boolean = true,
    val sponsorBlockCategories: Set<SponsorBlockCategory> = setOf(
        SponsorBlockCategory.SPONSOR,
        SponsorBlockCategory.INTRO,
        SponsorBlockCategory.OUTRO,
        SponsorBlockCategory.MUSIC_OFFTOPIC,
        SponsorBlockCategory.SELF_PROMO
    ),
    val skipSilenceEnabled: Boolean = false,
    val showTranslations: Boolean = true,
    val showRomanization: Boolean = false,
    val showFidelityBadge: Boolean = true,
    val cacheSizeMb: Int = 512,
    val offlineMode: Boolean = false,
    val wifiOnlyDownloads: Boolean = true,
    val spotifyAutoSync: Boolean = false,
    val androidAutoEnabled: Boolean = true,
    val tvFocusGlowEnabled: Boolean = true,
    val equalizer: EqualizerState = EqualizerState()
)
