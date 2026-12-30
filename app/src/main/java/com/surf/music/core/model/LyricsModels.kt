package com.surf.music.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class LyricsSyncType {
    NONE,
    PLAIN,
    LINE_SYNCED,
    WORD_SYNCED,
    SYLLABLE_SYNCED
}

@Serializable
enum class LyricsSource {
    EMBEDDED,
    LRCLIB,
    BETTER_LYRICS,
    YTM_TIMED,
    NETEASE,
    CUSTOM,
    FALLBACK
}

@Serializable
data class LyricsWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val isBackground: Boolean = false
)

@Serializable
data class LyricsLine(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val words: List<LyricsWord> = emptyList(),
    val translation: String? = null,
    val romanization: String? = null,
    val isBackground: Boolean = false,
    val isInstrumental: Boolean = false,
    val agent: String? = null
)

@Serializable
data class LyricsDocument(
    val trackId: String,
    val title: String = "",
    val artist: String = "",
    val syncType: LyricsSyncType = LyricsSyncType.NONE,
    val source: LyricsSource = LyricsSource.FALLBACK,
    val lines: List<LyricsLine> = emptyList(),
    val offsetMs: Long = 0L,
    val isInstrumental: Boolean = false,
    val language: String? = null,
    val copyright: String? = null
) {
    val isEmpty: Boolean get() = lines.isEmpty() && !isInstrumental
    val isSynced: Boolean get() = syncType != LyricsSyncType.NONE && syncType != LyricsSyncType.PLAIN
}
