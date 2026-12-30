package com.surf.music.core.data.network

import com.surf.music.core.data.db.LyricsCacheDao
import com.surf.music.core.data.db.LyricsCacheEntity
import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.LyricsLine
import com.surf.music.core.model.LyricsSource
import com.surf.music.core.model.LyricsSyncType
import com.surf.music.core.model.LyricsWord
import com.surf.music.core.model.Track
import com.surf.music.core.rust.LyricsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * Fetches synced/plain lyrics with fallback chain:
 * Room cache -> LRCLib `/api/get` (exact) -> LRCLib `/api/search` (±5s fuzzy, preferring synced) -> fallback.
 */
class LyricsRepository(
    private val lyricsCacheDao: LyricsCacheDao,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun getLyrics(track: Track, forceRefresh: Boolean = false): LyricsDocument = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            lyricsCacheDao.get(track.id)?.let { cached ->
                runCatching { json.decodeFromString<LyricsDocument>(cached.jsonPayload) }
                    .getOrNull()
                    ?.takeIf { !it.isEmpty }
                    ?.let { return@withContext it }
            }
        }

        // 1. Exact LRCLib lookup
        val exact = fetchFromLrcLibGet(track).getOrNull()
        if (exact != null && !exact.isEmpty && exact.isSynced) {
            cache(exact)
            return@withContext exact
        }

        // 2. Fuzzy LRCLib search (±5s duration guard, prefer synced over plain)
        val searched = fetchFromLrcLibSearch(track).getOrNull()
        if (searched != null && !searched.isEmpty) {
            if (exact == null || exact.isEmpty || (!exact.isSynced && searched.isSynced)) {
                cache(searched)
                return@withContext searched
            }
        }

        if (exact != null && !exact.isEmpty) {
            cache(exact)
            return@withContext exact
        }

        // 3. Graceful fallback (demo word-synced lyrics or empty state)
        fallbackLyricsFor(track)
    }

    suspend fun saveCustomLyrics(trackId: String, rawText: String): LyricsDocument {
        val doc = LyricsEngine.parseAuto(trackId = trackId, raw = rawText, source = LyricsSource.CUSTOM)
        cache(doc)
        return doc
    }

    private fun fetchFromLrcLibGet(track: Track): Result<LyricsDocument> = runCatching {
        val urlBuilder = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", track.title)
            .addQueryParameter("artist_name", track.artist)
        if (!track.album.isNullOrBlank()) {
            urlBuilder.addQueryParameter("album_name", track.album)
        }
        if (track.durationMs > 0L) {
            urlBuilder.addQueryParameter("duration", (track.durationMs / 1000L).toString())
        }

        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", "SurfMusic/1.0 (Android)")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("LRCLib HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val obj = json.parseToJsonElement(body).jsonObject
            parseLrcLibObject(track, obj)
        }
    }

    private fun fetchFromLrcLibSearch(track: Track): Result<LyricsDocument> = runCatching {
        val query = "${track.artist} ${track.title}".trim()
        val url = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .build()

        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SurfMusic/1.0 (Android)")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("LRCLib search HTTP ${response.code}")
            val body = response.body?.string().orEmpty()
            val array = json.parseToJsonElement(body).jsonArray
            val targetSec = track.durationMs / 1000.0

            val candidates = array.mapNotNull { elem ->
                val obj = elem.jsonObject
                val durSec = obj["duration"]?.jsonPrimitive?.doubleOrNull
                if (targetSec > 0 && durSec != null && abs(durSec - targetSec) > SAME_LENGTH_TOLERANCE_SEC) {
                    return@mapNotNull null
                }
                parseLrcLibObject(track, obj).takeIf { !it.isEmpty || it.isInstrumental }
            }

            candidates.firstOrNull { it.syncType == LyricsSyncType.SYLLABLE_SYNCED }
                ?: candidates.firstOrNull { it.syncType == LyricsSyncType.WORD_SYNCED }
                ?: candidates.firstOrNull { it.isSynced }
                ?: candidates.firstOrNull()
                ?: LyricsDocument(trackId = track.id, title = track.title, artist = track.artist)
        }
    }

    private fun parseLrcLibObject(track: Track, obj: JsonObject): LyricsDocument {
        val synced = obj["syncedLyrics"]?.jsonPrimitive?.contentOrNull
        val plain = obj["plainLyrics"]?.jsonPrimitive?.contentOrNull
        val instrumental = obj["instrumental"]?.jsonPrimitive?.booleanOrNull == true

        return when {
            instrumental -> LyricsDocument(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                syncType = LyricsSyncType.LINE_SYNCED,
                source = LyricsSource.LRCLIB,
                isInstrumental = true
            )
            !synced.isNullOrBlank() -> LyricsEngine.parseAuto(
                trackId = track.id,
                raw = synced,
                source = LyricsSource.LRCLIB,
                title = track.title,
                artist = track.artist
            )
            !plain.isNullOrBlank() -> LyricsEngine.parsePlain(
                trackId = track.id,
                raw = plain,
                source = LyricsSource.LRCLIB,
                title = track.title,
                artist = track.artist
            )
            else -> LyricsDocument(trackId = track.id, title = track.title, artist = track.artist)
        }
    }

    private suspend fun cache(doc: LyricsDocument) {
        runCatching {
            lyricsCacheDao.put(
                LyricsCacheEntity(
                    trackId = doc.trackId,
                    jsonPayload = json.encodeToString(doc)
                )
            )
        }
    }

    private fun fallbackLyricsFor(track: Track): LyricsDocument {
        if (track.id.startsWith("surf_demo_")) {
            val baseLines = listOf(
                0L to "Drifting through the midnight glass",
                4500L to "Neon waves across the tide",
                9000L to "Every frequency crystal clear",
                13500L to "Let the silence fall behind",
                18000L to "Holding on to every spark",
                22500L to "Spinning softly in the dark",
                27000L to "Floating weightless in the sound",
                31500L to "Pure horizons all around"
            )
            val lines = baseLines.map { (start, text) ->
                val tokens = text.split(" ")
                val step = 420L
                val words = tokens.mapIndexed { idx, w ->
                    LyricsWord(
                        text = if (idx < tokens.lastIndex) "$w " else w,
                        startMs = start + idx * step,
                        endMs = start + (idx + 1) * step
                    )
                }
                LyricsLine(
                    text = text,
                    startMs = start,
                    endMs = start + 4200L,
                    words = words,
                    translation = "Surfacing pure sound in stillness"
                )
            }
            return LyricsDocument(
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                syncType = LyricsSyncType.WORD_SYNCED,
                source = LyricsSource.FALLBACK,
                lines = lines
            )
        }
        return LyricsDocument(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            syncType = LyricsSyncType.NONE,
            source = LyricsSource.FALLBACK
        )
    }

    companion object {
        private const val SAME_LENGTH_TOLERANCE_SEC = 5.0
    }
}
