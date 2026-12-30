package com.surf.music.core.model

import kotlinx.serialization.Serializable

/**
 * All 7 switchable Surf player experiences.
 * [ECHO_MUSIC] is the default foundation experience.
 */
@Serializable
enum class PlayerExperience(
    val id: String,
    val displayName: String,
    val shortName: String,
    val tagline: String,
    val accentHex: Long,
    val sourceRepo: String,
    val license: String
) {
    ECHO_MUSIC(
        id = "echo_music",
        displayName = "Echo Music",
        shortName = "Echo",
        tagline = "Nothing-inspired default foundation with Crossmix DJ & Audio Lab",
        accentHex = 0xFFD71921,
        sourceRepo = "EchoMusicApp/Echo-Music",
        license = "GPL-3.0"
    ),
    SIMPMUSIC(
        id = "simpmusic",
        displayName = "SimpMusic",
        shortName = "Simp",
        tagline = "M3 Expressive Spotify-inspired player with wavy seek & SponsorBlock",
        accentHex = 0xFF22D3EE,
        sourceRepo = "maxrave-dev/SimpMusic",
        license = "GPL-3.0"
    ),
    MEETUBE(
        id = "meetube",
        displayName = "MeeTube",
        shortName = "MeeTube",
        tagline = "Dual YouTube + MeeTune mode with Liquid Glass rod & 4K video",
        accentHex = 0xFF3B82F6,
        sourceRepo = "yashoncode/meetube",
        license = "GPL-3.0"
    ),
    RECHORD(
        id = "rechord",
        displayName = "ReChord",
        shortName = "ReChord",
        tagline = "Audiophile Hi-Res hub with Vinyl, Poster, Tape Deck & USB DAC",
        accentHex = 0xFFF59E0B,
        sourceRepo = "dabestakoh/ReChord",
        license = "GPL-3.0"
    ),
    WAVR(
        id = "wavr",
        displayName = "Wavr",
        shortName = "Wavr",
        tagline = "Obsidian silver glass with Dot Matrix, Dial & Spotify Sync",
        accentHex = 0xFFE2E8F0,
        sourceRepo = "flamex111/wavr",
        license = "AGPL-3.0"
    ),
    BITCHORD(
        id = "bitchord",
        displayName = "BitChord",
        shortName = "BitChord",
        tagline = "Apple Music-inspired clean mesh, thin scrubber & held-note lyrics",
        accentHex = 0xFFFA2D48,
        sourceRepo = "TeamBitChord/BitChord",
        license = "GPL-3.0"
    ),
    AURIS(
        id = "auris",
        displayName = "Auris",
        shortName = "Auris",
        tagline = "Honest Lossless telemetry, 5-stage pipeline & Classipod Click-Wheel",
        accentHex = 0xFF10B981,
        sourceRepo = "OreoMuncher45/Auris",
        license = "GPL-3.0"
    );

    companion object {
        val DEFAULT: PlayerExperience = ECHO_MUSIC

        fun fromIdOrDefault(id: String?): PlayerExperience =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) || it.name.equals(id?.trim(), ignoreCase = true) }
                ?: DEFAULT
    }
}

@Serializable
enum class ExperienceCapability(val label: String) {
    VIDEO_4K("4K Video"),
    VINYL_SKINS("Vinyl & Poster"),
    USB_DAC("USB DAC"),
    CROSSMIX_DJ("Crossmix DJ"),
    SPONSOR_BLOCK("SponsorBlock"),
    WAVY_SEEK("Wavy Seek"),
    SPOTIFY_SYNC("Spotify Sync"),
    CLICK_WHEEL("Click-Wheel"),
    LOSSLESS_TELEMETRY("NerdStats"),
    WORD_LYRICS("Word Lyrics"),
    MESH_GRADIENT("Mesh Art"),
    AUDIO_LAB("Audio Lab")
}

@Serializable
data class ExperienceDescriptor(
    val experience: PlayerExperience,
    val id: String = experience.id,
    val displayName: String = experience.displayName,
    val tagline: String = experience.tagline,
    val accentHex: Long = experience.accentHex,
    val sourceRepo: String = experience.sourceRepo,
    val license: String = experience.license,
    val capabilities: List<ExperienceCapability> = emptyList(),
    val isDefault: Boolean = experience == PlayerExperience.DEFAULT
)
