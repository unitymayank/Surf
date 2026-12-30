package com.surf.music.core.data.network

import com.surf.music.core.model.SponsorBlockCategory
import com.surf.music.core.model.SponsorBlockSegment
import com.surf.music.core.rust.SponsorBlockEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Fetches SponsorBlock skip segments and merges overlapping intervals via SponsorBlockEngine.
 */
class SponsorBlockClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getSegments(
        videoId: String,
        categories: Set<SponsorBlockCategory>
    ): Result<List<SponsorBlockSegment>> = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || videoId.startsWith("local_") || videoId.startsWith("surf_demo_") || categories.isEmpty()) {
            return@withContext Result.success(emptyList())
        }
        try {
            val catArray = categories.joinToString(",", prefix = "[", postfix = "]") { "\"${it.apiKey}\"" }
            val url = "https://sponsor.ajay.app/api/skipSegments".toHttpUrl().newBuilder()
                .addQueryParameter("videoID", videoId)
                .addQueryParameter("categories", catArray)
                .build()

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SurfMusic/1.0")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (response.code == 404) return@withContext Result.success(emptyList())
                if (!response.isSuccessful) return@withContext Result.failure(IllegalStateException("SponsorBlock HTTP ${response.code}"))
                val body = response.body?.string().orEmpty()
                val array = json.parseToJsonElement(body).jsonArray
                val parsed = array.mapNotNull { elem ->
                    val obj = elem.jsonObject
                    val catKey = obj["category"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val category = SponsorBlockCategory.entries.find { it.apiKey == catKey } ?: return@mapNotNull null
                    val range = obj["segment"]?.jsonArray ?: return@mapNotNull null
                    val startSec = range.getOrNull(0)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                    val endSec = range.getOrNull(1)?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
                    if (!startSec.isFinite() || !endSec.isFinite() || startSec < 0.0 || endSec <= startSec) {
                        return@mapNotNull null
                    }
                    val durationSec = obj["videoDuration"]?.jsonPrimitive?.doubleOrNull
                        ?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                    SponsorBlockSegment(
                        uuid = obj["UUID"]?.jsonPrimitive?.content.orEmpty(),
                        category = category,
                        startMs = (startSec * 1000.0).toLong().coerceAtLeast(0L),
                        endMs = (endSec * 1000.0).toLong().coerceAtLeast(0L),
                        videoDurationMs = (durationSec * 1000.0).toLong().coerceAtLeast(0L)
                    )
                }
                Result.success(SponsorBlockEngine.mergeSegments(parsed))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
