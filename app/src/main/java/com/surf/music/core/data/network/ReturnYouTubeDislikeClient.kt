package com.surf.music.core.data.network

import com.surf.music.core.model.ReturnYouTubeDislikeInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Fetches community like/dislike estimates from ReturnYouTubeDislike API.
 */
class ReturnYouTubeDislikeClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getVotes(videoId: String): Result<ReturnYouTubeDislikeInfo> = withContext(Dispatchers.IO) {
        if (videoId.isBlank() || videoId.startsWith("local_") || videoId.startsWith("surf_demo_")) {
            return@withContext Result.success(
                ReturnYouTubeDislikeInfo(videoId = videoId, likes = 0, dislikes = 0, viewCount = 0, rating = 0f)
            )
        }
        try {
            val url = "https://returnyoutubedislikeapi.com/votes".toHttpUrl().newBuilder()
                .addQueryParameter("videoId", videoId)
                .build()
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "SurfMusic/1.0")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext Result.failure(IllegalStateException("RYD HTTP ${response.code}"))
                val body = response.body?.string().orEmpty()
                val obj = json.parseToJsonElement(body).jsonObject
                Result.success(
                    ReturnYouTubeDislikeInfo(
                        videoId = videoId,
                        likes = obj["likes"]?.jsonPrimitive?.longOrNull ?: 0L,
                        dislikes = obj["dislikes"]?.jsonPrimitive?.longOrNull ?: 0L,
                        viewCount = obj["viewCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                        rating = obj["rating"]?.jsonPrimitive?.floatOrNull ?: 0f
                    )
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
