package com.surf.music.core.data.network

import com.surf.music.core.model.Album
import com.surf.music.core.model.Artist
import com.surf.music.core.model.HomeSection
import com.surf.music.core.model.MoodChip
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.SearchResult
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Lightweight InnerTube / YouTube Music API client with safe timeouts and graceful fallbacks.
 */
class InnerTubeClient(
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun baseContext(): JsonObject = buildJsonObject {
        putJsonObject("context") {
            putJsonObject("client") {
                put("clientName", "WEB_REMIX")
                put("clientVersion", "1.20241120.01.00")
                put("hl", "en")
                put("gl", "US")
            }
        }
    }

    suspend fun getSearchSuggestions(query: String): Result<List<String>> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext Result.success(emptyList())
        runCatching {
            val payload = buildJsonObject {
                put("context", baseContext()["context"]!!)
                put("input", query)
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/music/get_search_suggestions")
                .header("User-Agent", USER_AGENT)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList()
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                extractSuggestions(root)
            }
        }
    }

    suspend fun search(query: String): Result<SearchResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext Result.success(SearchResult(query = query))
        runCatching {
            val payload = buildJsonObject {
                put("context", baseContext()["context"]!!)
                put("query", query)
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/search")
                .header("User-Agent", USER_AGENT)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("InnerTube search HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                parseSearchResponse(query, root)
            }
        }
    }

    suspend fun fetchMoodChips(): List<MoodChip> = listOf(
        MoodChip("energize", "Energize"),
        MoodChip("focus", "Focus"),
        MoodChip("relax", "Relax"),
        MoodChip("workout", "Workout"),
        MoodChip("commute", "Commute"),
        MoodChip("late_night", "Late Night"),
        MoodChip("hires", "Hi-Res"),
        MoodChip("party", "Party")
    )

    suspend fun fetchHomeSections(): Result<List<HomeSection>> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = buildJsonObject {
                put("context", baseContext()["context"]!!)
                put("browseId", "FEmusic_home")
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/browse")
                .header("User-Agent", USER_AGENT)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("InnerTube browse HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val tracks = extractTracksRecursively(root, limit = 24)
                if (tracks.isEmpty()) emptyList()
                else listOf(HomeSection(id = "ytm_quick_picks", title = "Quick Picks", tracks = tracks))
            }
        }
    }

    private fun extractSuggestions(root: JsonObject): List<String> {
        val out = mutableListOf<String>()
        val contents = root["contents"] as? JsonArray ?: return out
        for (item in contents) {
            val section = item.jsonObject["searchSuggestionsSectionRenderer"]?.jsonObject ?: continue
            val list = section["contents"] as? JsonArray ?: continue
            for (entry in list) {
                val runs = entry.jsonObject["searchSuggestionRenderer"]
                    ?.jsonObject?.get("suggestion")
                    ?.jsonObject?.get("runs") as? JsonArray ?: continue
                val text = runs.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
                if (text.isNotBlank()) out.add(text)
            }
        }
        return out.distinct().take(10)
    }

    private fun parseSearchResponse(query: String, root: JsonObject): SearchResult {
        val tracks = extractTracksRecursively(root, limit = 30)
        return SearchResult(
            query = query,
            tracks = tracks.filter { !it.hasVideo || it.source == TrackSource.YOUTUBE_MUSIC },
            videos = tracks.filter { it.hasVideo },
            albums = emptyList<Album>(),
            artists = emptyList<Artist>(),
            playlists = emptyList<Playlist>()
        )
    }

    private fun extractTracksRecursively(element: JsonElement, limit: Int): List<Track> {
        val out = LinkedHashMap<String, Track>()
        fun walk(el: JsonElement) {
            if (out.size >= limit) return
            when (el) {
                is JsonObject -> {
                    val renderer = el["musicResponsiveListItemRenderer"] as? JsonObject
                    if (renderer != null) {
                        parseListItem(renderer)?.let { out.putIfAbsent(it.id, it) }
                    }
                    for ((_, v) in el) walk(v)
                }
                is JsonArray -> for (child in el) walk(child)
                else -> Unit
            }
        }
        walk(element)
        return out.values.toList()
    }

    private fun parseListItem(renderer: JsonObject): Track? {
        val videoId = renderer["playlistItemData"]?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: renderer["overlay"]?.jsonObject?.get("musicItemThumbnailOverlayRenderer")
                ?.jsonObject?.get("content")?.jsonObject?.get("musicPlayButtonRenderer")
                ?.jsonObject?.get("playNavigationEndpoint")?.jsonObject?.get("watchEndpoint")
                ?.jsonObject?.get("videoId")?.jsonPrimitive?.contentOrNull
            ?: return null

        val flexColumns = renderer["flexColumns"] as? JsonArray ?: return null
        val title = flexColumns.getOrNull(0)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.get("runs")?.jsonArray
            ?.firstOrNull()?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: return null

        val subtitleRuns = flexColumns.getOrNull(1)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.get("runs")?.jsonArray
        val artist = subtitleRuns
            ?.firstOrNull { !it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.isNullOrBlank() && it.jsonObject["text"]?.jsonPrimitive?.contentOrNull != " • " }
            ?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: "Unknown Artist"

        val thumb = renderer["thumbnail"]?.jsonObject
            ?.get("musicThumbnailRenderer")?.jsonObject
            ?.get("thumbnail")?.jsonObject?.get("thumbnails")?.jsonArray
            ?.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull

        return Track(
            id = videoId,
            title = title,
            artist = artist,
            artworkUrl = thumb,
            source = TrackSource.YOUTUBE_MUSIC,
            codec = "OPUS",
            bitrateKbps = 160,
            sampleRateHz = 48_000,
            bitDepth = 16,
            hasVideo = true
        )
    }

    companion object {
        private const val YTM_API_BASE = "https://music.youtube.com/youtubei/v1"
        private const val YTM_ORIGIN = "https://music.youtube.com"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
