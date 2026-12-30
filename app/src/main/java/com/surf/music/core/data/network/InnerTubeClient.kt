package com.surf.music.core.data.network

import com.surf.music.core.model.Album
import com.surf.music.core.model.Artist
import com.surf.music.core.model.DetailContentType
import com.surf.music.core.model.DetailPage
import com.surf.music.core.model.ExploreFeed
import com.surf.music.core.model.HomeSection
import com.surf.music.core.model.MoodChip
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.SearchFilter
import com.surf.music.core.model.SearchResult
import com.surf.music.core.model.StreamInfo
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.model.VideoStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * Full-featured InnerTube / YouTube Music API client with multi-client fallback
 * for live stream resolution (`ANDROID_VR`, `IOS`, `ANDROID_MUSIC`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`, `WEB_REMIX`),
 * live search, typeahead suggestions, Home/Explore feeds, Album/Artist/Playlist details, and Radio autoplay.
 */
class InnerTubeClient(
    private val httpClient: OkHttpClient = defaultClient()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private data class ClientSpec(
        val clientName: String,
        val clientVersion: String,
        val userAgent: String,
        val origin: String? = null,
        val osName: String? = null,
        val osVersion: String? = null,
        val deviceMake: String? = null,
        val deviceModel: String? = null,
        val androidSdkVersion: Int? = null
    ) {
        fun mediaHeaders(): Map<String, String> = buildMap {
            put("User-Agent", userAgent)
            origin?.let {
                put("Origin", it)
                put("Referer", "$it/")
            }
        }

        fun contextJson(): JsonObject = buildJsonObject {
            putJsonObject("client") {
                put("clientName", clientName)
                put("clientVersion", clientVersion)
                put("hl", "en")
                put("gl", "US")
                osName?.let { put("osName", it) }
                osVersion?.let { put("osVersion", it) }
                deviceMake?.let { put("deviceMake", it) }
                deviceModel?.let { put("deviceModel", it) }
                androidSdkVersion?.let { put("androidSdkVersion", it) }
            }
        }
    }

    private val streamClients = listOf(
        ClientSpec(
            clientName = "ANDROID_VR",
            clientVersion = "1.65.10",
            userAgent = "com.google.android.apps.youtube.vr.oculus/1.65.10 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
            osName = "Android",
            osVersion = "12L",
            deviceMake = "Oculus",
            deviceModel = "Quest 3",
            androidSdkVersion = 32
        ),
        ClientSpec(
            clientName = "IOS",
            clientVersion = "20.10.4",
            userAgent = "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)",
            osName = "iOS",
            osVersion = "18.3.2.22D82",
            deviceMake = "Apple",
            deviceModel = "iPhone16,2"
        ),
        ClientSpec(
            clientName = "ANDROID_MUSIC",
            clientVersion = "8.39.42",
            userAgent = "com.google.android.apps.youtube.music/8.39.42 (Linux; U; Android 15; en_US; Pixel 9 Pro; Build/AP4A.250205.002) gzip",
            osName = "Android",
            osVersion = "15",
            deviceMake = "Google",
            deviceModel = "Pixel 9 Pro",
            androidSdkVersion = 35
        ),
        ClientSpec(
            clientName = "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
            clientVersion = "2.0",
            userAgent = "Mozilla/5.0 (SMART-TV; Linux; Tizen 4.0.0.2) AppleWebKit/605.1.15 (KHTML, like Gecko) SamsungBrowser/9.2 TV Safari/605.1.15",
            origin = YT_ORIGIN
        ),
        ClientSpec(
            clientName = "WEB_REMIX",
            clientVersion = "1.20250115.01.00",
            userAgent = WEB_USER_AGENT,
            origin = YTM_ORIGIN
        )
    )

    private val browseClient = streamClients.last() // WEB_REMIX

    /**
     * Resolves a real playable audio (and optional video) stream URL for [videoId]
     * using multi-client InnerTube fallback.
     */
    suspend fun resolveStream(
        videoId: String,
        preferVideo: Boolean = false,
        preferredQuality: VideoQuality = VideoQuality.P1080
    ): Result<StreamInfo> = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || videoId.startsWith("local_") || videoId.startsWith("surf_demo_")) {
            return@withContext Result.failure(IllegalArgumentException("Not a streamable YouTube ID: $videoId"))
        }

        var lastError: Throwable? = null
        for (client in streamClients) {
            try {
                val payload = buildJsonObject {
                    put("context", client.contextJson())
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }.toString()

                val endpoint = if (client.clientName == "WEB_REMIX" || client.clientName == "ANDROID_MUSIC") {
                    "$YTM_API_BASE/player?prettyPrint=false"
                } else {
                    "$YT_API_BASE/player?prettyPrint=false"
                }

                val request = Request.Builder()
                    .url(endpoint)
                    .header("User-Agent", client.userAgent)
                    .apply {
                        client.origin?.let {
                            header("Origin", it)
                            header("Referer", "$it/")
                        }
                    }
                    .post(payload.toRequestBody(jsonMediaType))
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        lastError = IllegalStateException("${client.clientName} HTTP ${response.code}")
                        return@use
                    }
                    val body = response.body?.string().orEmpty()
                    val root = json.parseToJsonElement(body).jsonObject
                    val parsed = parsePlayerResponse(videoId, root, client, preferVideo, preferredQuality)
                    if (parsed != null) {
                        return@withContext Result.success(parsed)
                    } else {
                        val reason = root["playabilityStatus"]?.jsonObject?.get("reason")?.jsonPrimitive?.contentOrNull
                        lastError = IllegalStateException("${client.clientName}: ${reason ?: "no direct stream URL"}")
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
            }
        }
        Result.failure(lastError ?: IllegalStateException("Unable to resolve stream for $videoId"))
    }

    suspend fun getSearchSuggestions(query: String): Result<List<String>> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext Result.success(emptyList())
        try {
            val payload = buildJsonObject {
                put("context", browseClient.contextJson())
                put("input", query)
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/music/get_search_suggestions")
                .header("User-Agent", browseClient.userAgent)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.success(emptyList())
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                Result.success(extractSuggestions(root))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun search(query: String): Result<SearchResult> = search(query, SearchFilter.ALL)

    suspend fun search(query: String, filter: SearchFilter = SearchFilter.ALL): Result<SearchResult> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext Result.success(SearchResult(query = query))
        try {
            val params = when (filter) {
                SearchFilter.SONGS -> "EgWKAQIIAWoKEAkQBRAKEAMQBA%3D%3D"
                SearchFilter.VIDEOS -> "EgWKAQIQAWoKEAkQChAFEAMQBA%3D%3D"
                SearchFilter.ALBUMS -> "EgWKAQIYAWoKEAkQChAFEAMQBA%3D%3D"
                SearchFilter.ARTISTS -> "EgWKAQIgAWoKEAkQChAFEAMQBA%3D%3D"
                SearchFilter.PLAYLISTS -> "EgeKAQQoAEABagoQAxAEEAkQChAF"
                else -> null
            }
            val payload = buildJsonObject {
                put("context", browseClient.contextJson())
                put("query", query)
                params?.let { put("params", it) }
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/search")
                .header("User-Agent", browseClient.userAgent)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("InnerTube search HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                Result.success(parseSearchResponse(query, root))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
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
        MoodChip("party", "Party"),
        MoodChip("sad", "Sad"),
        MoodChip("romance", "Romance")
    )

    suspend fun fetchHomeSections(): Result<List<HomeSection>> = getHomeFeed()

    suspend fun getHomeFeed(): Result<List<HomeSection>> = withContext(Dispatchers.IO) {
        try {
            val payload = buildJsonObject {
                put("context", browseClient.contextJson())
                put("browseId", "FEmusic_home")
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/browse")
                .header("User-Agent", browseClient.userAgent)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("InnerTube browse HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val tracks = extractTracksRecursively(root, limit = 30)
                val albums = extractAlbumsRecursively(root, limit = 12)
                val playlists = extractPlaylistsRecursively(root, limit = 12)

                val sections = buildList {
                    if (tracks.isNotEmpty()) {
                        add(HomeSection(id = "ytm_quick_picks", title = "Quick Picks", subtitle = "Live from YouTube Music", tracks = tracks.take(12)))
                        if (tracks.size > 12) {
                            add(HomeSection(id = "ytm_trending", title = "Trending Now", tracks = tracks.drop(12).take(12)))
                        }
                    }
                    if (albums.isNotEmpty()) {
                        add(HomeSection(id = "ytm_new_albums", title = "New Releases", albums = albums))
                    }
                    if (playlists.isNotEmpty()) {
                        add(HomeSection(id = "ytm_mixes", title = "Mixed For You", playlists = playlists))
                    }
                }
                Result.success(sections)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun getExploreFeed(): Result<ExploreFeed> = withContext(Dispatchers.IO) {
        try {
            val payload = buildJsonObject {
                put("context", browseClient.contextJson())
                put("browseId", "FEmusic_explore")
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/browse")
                .header("User-Agent", browseClient.userAgent)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("InnerTube explore HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val tracks = extractTracksRecursively(root, limit = 24)
                val albums = extractAlbumsRecursively(root, limit = 12)
                val playlists = extractPlaylistsRecursively(root, limit = 12)
                val artists = extractArtistsRecursively(root, limit = 10)
                Result.success(
                    ExploreFeed(
                        newReleases = albums,
                        topSongs = tracks.take(12),
                        topVideos = tracks.filter { it.hasVideo }.take(10),
                        topArtists = artists,
                        moodChips = fetchMoodChips(),
                        radioPlaylists = playlists
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun getAlbumDetail(browseId: String): Result<DetailPage> =
        fetchDetailPage(browseId, DetailContentType.ALBUM)

    suspend fun getArtistDetail(browseId: String): Result<DetailPage> =
        fetchDetailPage(browseId, DetailContentType.ARTIST)

    suspend fun getPlaylistDetail(browseId: String): Result<DetailPage> =
        fetchDetailPage(browseId, DetailContentType.PLAYLIST)

    private suspend fun fetchDetailPage(
        browseId: String,
        type: DetailContentType
    ): Result<DetailPage> = withContext(Dispatchers.IO) {
        if (browseId.isBlank()) return@withContext Result.failure(IllegalArgumentException("Blank browseId"))
        try {
            val payload = buildJsonObject {
                put("context", browseClient.contextJson())
                put("browseId", browseId)
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/browse")
                .header("User-Agent", browseClient.userAgent)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("InnerTube detail HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val tracks = extractTracksRecursively(root, limit = 100)
                val albums = extractAlbumsRecursively(root, limit = 10)
                val playlists = extractPlaylistsRecursively(root, limit = 10)

                val header = root["header"]?.jsonObject
                val detailHeader = header?.get("musicDetailHeaderRenderer")?.jsonObject
                    ?: header?.get("musicImmersiveHeaderRenderer")?.jsonObject
                    ?: header?.get("musicResponsiveHeaderRenderer")?.jsonObject

                val title = runsText(detailHeader?.get("title")?.jsonObject)
                    ?: tracks.firstOrNull()?.album
                    ?: tracks.firstOrNull()?.artist
                    ?: browseId
                val subtitle = runsText(detailHeader?.get("subtitle")?.jsonObject)
                val desc = runsText(detailHeader?.get("description")?.jsonObject)
                val thumb = extractBestThumbnail(detailHeader?.get("thumbnail"))
                    ?: tracks.firstOrNull()?.artworkUrl

                Result.success(
                    DetailPage(
                        id = browseId,
                        type = type,
                        title = title,
                        subtitle = subtitle,
                        description = desc,
                        artworkUrl = thumb,
                        trackCount = tracks.size,
                        totalDurationMs = tracks.sumOf { it.durationMs },
                        tracks = tracks,
                        relatedAlbums = albums,
                        relatedPlaylists = playlists
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    /**
     * Fetches the live YouTube Music "Up Next" / Radio queue for [videoId].
     */
    suspend fun getNextRadioQueue(videoId: String): Result<List<Track>> = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || videoId.startsWith("local_") || videoId.startsWith("surf_demo_")) {
            return@withContext Result.success(emptyList())
        }
        try {
            val payload = buildJsonObject {
                put("context", browseClient.contextJson())
                put("videoId", videoId)
                put("enablePersistentPlaylistPanel", true)
                put("isAudioOnly", true)
            }.toString()

            val request = Request.Builder()
                .url("$YTM_API_BASE/next")
                .header("User-Agent", browseClient.userAgent)
                .header("Origin", YTM_ORIGIN)
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("InnerTube next HTTP ${response.code}"))
                }
                val body = response.body?.string().orEmpty()
                val root = json.parseToJsonElement(body).jsonObject
                val tracks = extractQueueTracks(root, excludeVideoId = videoId, limit = 25)
                Result.success(tracks)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun parsePlayerResponse(
        videoId: String,
        root: JsonObject,
        client: ClientSpec,
        preferVideo: Boolean,
        preferredQuality: VideoQuality
    ): StreamInfo? {
        val status = root["playabilityStatus"]?.jsonObject?.get("status")?.jsonPrimitive?.contentOrNull
        if (status != "OK") return null

        val streamingData = root["streamingData"]?.jsonObject ?: return null
        val expiresInSec = streamingData["expiresInSeconds"]?.jsonPrimitive?.longOrNull ?: 21600L
        val expiresAtMs = System.currentTimeMillis() + (expiresInSec - 60L).coerceAtLeast(60L) * 1000L
        val loudnessDb = root["playerConfig"]?.jsonObject
            ?.get("audioConfig")?.jsonObject
            ?.get("loudnessDb")?.jsonPrimitive?.floatOrNull

        val adaptive = (streamingData["adaptiveFormats"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val combined = (streamingData["formats"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val allFormats = adaptive + combined

        // Pick best direct audio URL (preferring Opus / AAC highest bitrate)
        val audioCandidates = adaptive.filter { fmt ->
            val mime = fmt["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val url = fmt["url"]?.jsonPrimitive?.contentOrNull
            mime.startsWith("audio/") && !url.isNullOrBlank()
        }.ifEmpty {
            combined.filter { !it["url"]?.jsonPrimitive?.contentOrNull.isNullOrBlank() }
        }

        val bestAudio = audioCandidates.maxByOrNull { fmt ->
            val mime = fmt["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val bitrate = fmt["averageBitrate"]?.jsonPrimitive?.intOrNull
                ?: fmt["bitrate"]?.jsonPrimitive?.intOrNull ?: 0
            val codecBonus = if (mime.contains("opus", ignoreCase = true)) 25_000 else 0
            bitrate + codecBonus
        } ?: return null

        val audioUrl = bestAudio["url"]?.jsonPrimitive?.contentOrNull ?: return null
        val audioMime = bestAudio["mimeType"]?.jsonPrimitive?.contentOrNull ?: "audio/webm"
        val bitrateBps = bestAudio["averageBitrate"]?.jsonPrimitive?.intOrNull
            ?: bestAudio["bitrate"]?.jsonPrimitive?.intOrNull ?: 160_000
        val sampleRate = bestAudio["audioSampleRate"]?.jsonPrimitive?.intOrNull ?: 48_000
        val codec = when {
            audioMime.contains("opus", ignoreCase = true) -> "OPUS"
            audioMime.contains("mp4a", ignoreCase = true) || audioMime.contains("aac", ignoreCase = true) -> "AAC"
            audioMime.contains("flac", ignoreCase = true) -> "FLAC"
            else -> "AUDIO"
        }

        // Collect direct video streams for 4K / dual video mode
        val videoStreams = allFormats.mapNotNull { fmt ->
            val mime = fmt["mimeType"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val url = fmt["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            if (!mime.startsWith("video/")) return@mapNotNull null
            val height = fmt["height"]?.jsonPrimitive?.intOrNull ?: 0
            val width = fmt["width"]?.jsonPrimitive?.intOrNull ?: 0
            val fps = fmt["fps"]?.jsonPrimitive?.intOrNull ?: 30
            val vBitrate = fmt["bitrate"]?.jsonPrimitive?.longOrNull ?: 0L
            val quality = when {
                height >= 2000 -> VideoQuality.P2160
                height >= 1300 -> VideoQuality.P1440
                height >= 900 -> VideoQuality.P1080
                height >= 600 -> VideoQuality.P720
                height >= 400 -> VideoQuality.P480
                else -> VideoQuality.P360
            }
            VideoStream(
                url = url,
                quality = quality,
                mimeType = mime.substringBefore(';'),
                width = width,
                height = height,
                fps = fps,
                bitrateBps = vBitrate,
                hasAudio = fmt.containsKey("audioQuality")
            )
        }.sortedByDescending { it.height }

        val chosenVideo = if (preferVideo) {
            val targetH = preferredQuality.height.takeIf { it > 0 } ?: 1080
            videoStreams.firstOrNull { it.hasAudio && it.height <= targetH }
                ?: videoStreams.firstOrNull { it.height <= targetH }
                ?: videoStreams.firstOrNull()
        } else {
            videoStreams.firstOrNull { it.hasAudio } ?: videoStreams.firstOrNull()
        }

        return StreamInfo(
            videoId = videoId,
            audioUrl = audioUrl,
            videoUrl = chosenVideo?.url,
            mimeType = audioMime,
            bitrateKbps = (bitrateBps / 1000).coerceAtLeast(32),
            sampleRateHz = sampleRate,
            codec = codec,
            loudnessDb = loudnessDb,
            expiresAtMs = expiresAtMs,
            clientUsed = client.clientName,
            headers = client.mediaHeaders(),
            videoStreams = videoStreams,
            videoHasAudio = chosenVideo?.hasAudio ?: false
        )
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
        val albums = extractAlbumsRecursively(root, limit = 12)
        val artists = extractArtistsRecursively(root, limit = 10)
        val playlists = extractPlaylistsRecursively(root, limit = 12)
        return SearchResult(
            query = query,
            tracks = tracks,
            videos = tracks.filter { it.hasVideo },
            albums = albums,
            artists = artists,
            playlists = playlists
        )
    }

    private fun extractQueueTracks(root: JsonObject, excludeVideoId: String, limit: Int): List<Track> {
        val out = LinkedHashMap<String, Track>()
        fun walk(el: JsonElement) {
            if (out.size >= limit) return
            when (el) {
                is JsonObject -> {
                    val renderer = el["playlistPanelVideoRenderer"] as? JsonObject
                    if (renderer != null) {
                        val videoId = renderer["videoId"]?.jsonPrimitive?.contentOrNull
                        val title = runsText(renderer["title"]?.jsonObject)
                        val artist = runsText(renderer["shortBylineText"]?.jsonObject) ?: "Unknown Artist"
                        val thumb = extractBestThumbnail(renderer["thumbnail"])
                        if (!videoId.isNullOrBlank() && videoId != excludeVideoId && !title.isNullOrBlank()) {
                            out.putIfAbsent(
                                videoId,
                                Track(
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
                            )
                        }
                    }
                    for ((_, v) in el) walk(v)
                }
                is JsonArray -> for (child in el) walk(child)
                else -> Unit
            }
        }
        walk(root)
        return out.values.toList()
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

    private fun extractAlbumsRecursively(element: JsonElement, limit: Int): List<Album> {
        val out = LinkedHashMap<String, Album>()
        fun walk(el: JsonElement) {
            if (out.size >= limit) return
            when (el) {
                is JsonObject -> {
                    val card = el["musicTwoRowItemRenderer"] as? JsonObject
                    if (card != null) {
                        val browseId = card["navigationEndpoint"]?.jsonObject?.get("browseEndpoint")
                            ?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
                        if (browseId != null && browseId.startsWith("MPREb_")) {
                            val title = runsText(card["title"]?.jsonObject) ?: "Album"
                            val subtitle = runsText(card["subtitle"]?.jsonObject) ?: ""
                            val thumb = extractBestThumbnail(card["thumbnailRenderer"])
                            out.putIfAbsent(
                                browseId,
                                Album(
                                    id = browseId,
                                    title = title,
                                    artist = subtitle.substringBefore(" • ").ifBlank { "Artist" },
                                    artworkUrl = thumb,
                                    source = TrackSource.YOUTUBE_MUSIC
                                )
                            )
                        }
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

    private fun extractPlaylistsRecursively(element: JsonElement, limit: Int): List<Playlist> {
        val out = LinkedHashMap<String, Playlist>()
        fun walk(el: JsonElement) {
            if (out.size >= limit) return
            when (el) {
                is JsonObject -> {
                    val card = el["musicTwoRowItemRenderer"] as? JsonObject
                    if (card != null) {
                        val browseId = card["navigationEndpoint"]?.jsonObject?.get("browseEndpoint")
                            ?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
                        if (browseId != null && (browseId.startsWith("VL") || browseId.startsWith("RDCLAK"))) {
                            val title = runsText(card["title"]?.jsonObject) ?: "Playlist"
                            val subtitle = runsText(card["subtitle"]?.jsonObject)
                            val thumb = extractBestThumbnail(card["thumbnailRenderer"])
                            out.putIfAbsent(
                                browseId,
                                Playlist(
                                    id = browseId,
                                    title = title,
                                    description = subtitle,
                                    artworkUrl = thumb,
                                    author = "YouTube Music",
                                    isEditable = false
                                )
                            )
                        }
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

    private fun extractArtistsRecursively(element: JsonElement, limit: Int): List<Artist> {
        val out = LinkedHashMap<String, Artist>()
        fun walk(el: JsonElement) {
            if (out.size >= limit) return
            when (el) {
                is JsonObject -> {
                    val renderer = el["musicResponsiveListItemRenderer"] as? JsonObject
                    val browseId = renderer?.get("navigationEndpoint")?.jsonObject
                        ?.get("browseEndpoint")?.jsonObject?.get("browseId")?.jsonPrimitive?.contentOrNull
                    if (renderer != null && browseId != null && browseId.startsWith("UC")) {
                        val flexColumns = renderer["flexColumns"] as? JsonArray
                        val name = flexColumns?.getOrNull(0)?.jsonObject
                            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
                            ?.get("text")?.jsonObject?.let(::runsText) ?: "Artist"
                        val thumb = extractBestThumbnail(renderer["thumbnail"])
                        out.putIfAbsent(
                            browseId,
                            Artist(id = browseId, name = name, imageUrl = thumb)
                        )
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
            ?.get("text")?.jsonObject?.let(::runsText)
            ?: return null

        val subtitleRuns = flexColumns.getOrNull(1)?.jsonObject
            ?.get("musicResponsiveListItemFlexColumnRenderer")?.jsonObject
            ?.get("text")?.jsonObject?.get("runs") as? JsonArray
        val artist = subtitleRuns
            ?.firstOrNull {
                val t = it.jsonObject["text"]?.jsonPrimitive?.contentOrNull
                !t.isNullOrBlank() && t != " • "
            }
            ?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull
            ?: "Unknown Artist"

        val thumb = extractBestThumbnail(renderer["thumbnail"])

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

    private fun runsText(obj: JsonObject?): String? {
        val runs = obj?.get("runs") as? JsonArray ?: return obj?.get("simpleText")?.jsonPrimitive?.contentOrNull
        return runs.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull.orEmpty() }
            .takeIf { it.isNotBlank() }
    }

    private fun extractBestThumbnail(element: JsonElement?): String? {
        val obj = element as? JsonObject ?: return null
        val thumbs = obj["musicThumbnailRenderer"]?.jsonObject
            ?.get("thumbnail")?.jsonObject?.get("thumbnails") as? JsonArray
            ?: obj["thumbnail"]?.jsonObject?.get("thumbnails") as? JsonArray
            ?: obj["thumbnails"] as? JsonArray
            ?: return null
        return thumbs.lastOrNull()?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull
    }

    companion object {
        private const val YTM_API_BASE = "https://music.youtube.com/youtubei/v1"
        private const val YT_API_BASE = "https://www.youtube.com/youtubei/v1"
        private const val YTM_ORIGIN = "https://music.youtube.com"
        private const val YT_ORIGIN = "https://www.youtube.com"
        private const val WEB_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }
}
