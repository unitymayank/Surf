package com.surf.music.core.data.network

import com.surf.music.core.data.db.LyricsCacheDao
import com.surf.music.core.data.db.LyricsCacheEntity
import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.LyricsLine
import com.surf.music.core.model.LyricsRaceResult
import com.surf.music.core.model.LyricsSource
import com.surf.music.core.model.LyricsSyncType
import com.surf.music.core.model.LyricsWord
import com.surf.music.core.model.Track
import com.surf.music.core.rust.LyricsEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
 * Multi-provider parallel lyrics race:
 * Room cache -> parallel race of BetterLyrics (TTML syllable-synced) + LRCLib exact + LRCLib fuzzy search (±5s) -> fallback.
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
        val race = raceLyricsProviders(track)
        if (!race.best.isEmpty && race.best.source != LyricsSource.FALLBACK) {
            cache(race.best)
        }
        race.best
    }

    /**
     * Runs BetterLyrics TTML, LRCLib exact, and LRCLib fuzzy search in parallel
     * and returns the best result plus all non-empty provider candidates for the UI picker.
     */
    suspend fun raceLyricsProviders(track: Track): LyricsRaceResult = withContext(Dispatchers.IO) {
        if (track.id.startsWith("surf_demo_")) {
            val demo = fallbackLyricsFor(track)
            return@withContext LyricsRaceResult(best = demo, providers = listOf(demo))
        }

        val candidates = coroutineScope {
            val betterJob = async { fetchFromBetterLyrics(track).getOrNull() }
            val exactJob = async { fetchFromLrcLibGet(track).getOrNull() }
            val searchJob = async { fetchFromLrcLibSearch(track).getOrNull() }
            listOfNotNull(betterJob.await(), exactJob.await(), searchJob.await())
                .filter { !it.isEmpty || it.isInstrumental }
        }

        val best = candidates.maxByOrNull { scoreSyncQuality(it) }
            ?: fallbackLyricsFor(track)

        LyricsRaceResult(
            best = best,
            providers = candidates.sortedByDescending { scoreSyncQuality(it) }
        )
    }

    suspend fun saveCustomLyrics(trackId: String, rawText: String): LyricsDocument {
        val doc = LyricsEngine.parseAuto(trackId = trackId, raw = rawText, source = LyricsSource.CUSTOM)
        cache(doc)
        return doc
    }

    private fun scoreSyncQuality(doc: LyricsDocument): Int = when {
        doc.syncType == LyricsSyncType.SYLLABLE_SYNCED -> 100
        doc.syncType == LyricsSyncType.WORD_SYNCED -> 85
        doc.syncType == LyricsSyncType.LINE_SYNCED -> 70
        doc.isInstrumental -> 60
        doc.syncType == LyricsSyncType.PLAIN -> 30
        else -> 0
    } + if (doc.source == LyricsSource.BETTER_LYRICS) 5 else 0

    private fun fetchFromBetterLyrics(track: Track): Result<LyricsDocument> = try {
        val urlBuilder = "https://lyrics-api.boidu.dev/getLyrics".toHttpUrl().newBuilder()
            .addQueryParameter("s", track.title)
            .addQueryParameter("a", track.artist)
        if (!track.album.isNullOrBlank()) {
            urlBuilder.addQueryParameter("al", track.album)
        }
        if (track.durationMs > 0L) {
            urlBuilder.addQueryParameter("d", (track.durationMs / 1000L).toString())
        }
        val request = Request.Builder()
            .url(urlBuilder.build())
            .header("User-Agent", "SurfMusic/1.0 (Android)")
            .get()
            .build()

        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return Result.failure(IllegalStateException("BetterLyrics HTTP ${response.code}"))
            val body = response.body?.string().orEmpty()
            val obj = json.parseToJsonElement(body).jsonObject
            val ttml = obj["ttml"]?.jsonPrimitive?.contentOrNull
                ?: return Result.success(LyricsDocument(trackId = track.id, title = track.title, artist = track.artist, source = LyricsSource.BETTER_LYRICS))
            Result.success(
                LyricsEngine.parseTtml(
                    trackId = track.id,
                    raw = ttml,
                    source = LyricsSource.BETTER_LYRICS,
                    title = track.title,
                    artist = track.artist
                )
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }

    private fun fetchFromLrcLibGet(track: Track): Result<LyricsDocument> = try {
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
            if (!response.isSuccessful) return Result.failure(IllegalStateException("LRCLib HTTP ${response.code}"))
            val body = response.body?.string().orEmpty()
            val obj = json.parseToJsonElement(body).jsonObject
            Result.success(parseLrcLibObject(track, obj))
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
    }

    private fun fetchFromLrcLibSearch(track: Track): Result<LyricsDocument> = try {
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
            if (!response.isSuccessful) return Result.failure(IllegalStateException("LRCLib search HTTP ${response.code}"))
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

            Result.success(
                candidates.maxByOrNull { scoreSyncQuality(it) }
                    ?: LyricsDocument(trackId = track.id, title = track.title, artist = track.artist)
            )
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (t: Throwable) {
        Result.failure(t)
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
