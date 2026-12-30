package com.surf.music.core.data

import android.content.Context
import com.surf.music.core.data.network.InnerTubeClient
import com.surf.music.core.model.DownloadItem
import com.surf.music.core.model.DownloadStatus
import com.surf.music.core.model.DownloadType
import com.surf.music.core.model.Track
import com.surf.music.core.model.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Performs real OkHttp background streaming downloads to `filesDir/downloads/`
 * using atomic `.part` temp files (renamed only on completion), cancellable OkHttp calls,
 * live byte progress updates, pause/cancel/delete, and offline file lookup.
 */
class SurfDownloadManager(
    context: Context,
    private val libraryRepository: LibraryRepository,
    private val innerTubeClient: InnerTubeClient
) {
    private val downloadsDir = File(context.applicationContext.filesDir, "downloads").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val downloads: Flow<List<DownloadItem>> = libraryRepository.downloads

    fun startDownload(
        track: Track,
        type: DownloadType = DownloadType.AUDIO,
        videoQuality: VideoQuality? = null
    ) {
        val id = "dl_${track.id}_${type.name}"
        activeCalls.remove(id)?.cancel()
        activeJobs[id]?.cancel()

        val job = scope.launch {
            val initialLabel = when {
                type == DownloadType.VIDEO_4K && videoQuality != null -> "${videoQuality.label} Video"
                type == DownloadType.VIDEO_4K -> "4K UHD Video"
                else -> "${track.codec} ${track.bitrateKbps}k"
            }

            var partFile: File? = null
            libraryRepository.upsertDownloadState(
                id = id,
                track = track,
                type = type,
                qualityLabel = initialLabel,
                videoQuality = videoQuality,
                status = DownloadStatus.DOWNLOADING,
                progress = 0f,
                bytesDownloaded = 0L,
                totalBytes = 0L
            )

            // Demo or local tracks complete locally without network
            if (track.id.startsWith("surf_demo_") || !track.localUri.isNullOrBlank()) {
                libraryRepository.upsertDownloadState(
                    id = id,
                    track = track,
                    type = type,
                    qualityLabel = initialLabel,
                    videoQuality = videoQuality,
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    bytesDownloaded = if (type == DownloadType.VIDEO_4K) 185_000_000L else 12_500_000L,
                    totalBytes = if (type == DownloadType.VIDEO_4K) 185_000_000L else 12_500_000L,
                    localPath = track.localUri
                )
                return@launch
            }

            try {
                val streamInfo = innerTubeClient.resolveStream(
                    videoId = track.id,
                    preferVideo = type == DownloadType.VIDEO_4K,
                    preferredQuality = videoQuality ?: VideoQuality.P1080
                ).getOrThrow()

                val targetUrl = if (type == DownloadType.VIDEO_4K) {
                    // Prefer a muxed video+audio stream for single-file downloads; fallback to best video or audio
                    streamInfo.videoStreams.firstOrNull { it.hasAudio }?.url
                        ?: streamInfo.videoUrl
                        ?: streamInfo.audioUrl
                } else {
                    streamInfo.audioUrl
                }
                val ext = when {
                    type == DownloadType.VIDEO_4K -> "mp4"
                    streamInfo.codec.equals("OPUS", ignoreCase = true) -> "webm"
                    else -> "m4a"
                }
                val safeId = track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val destFile = File(downloadsDir, "${safeId}_${type.name}.$ext")
                val tempFile = File(downloadsDir, "${safeId}_${type.name}.$ext.part")
                partFile = tempFile

                val requestBuilder = Request.Builder().url(targetUrl).get()
                streamInfo.headers.forEach { (k, v) -> requestBuilder.header(k, v) }

                val call = httpClient.newCall(requestBuilder.build())
                activeCalls[id] = call

                call.execute().use { response ->
                    if (!response.isSuccessful) error("Download HTTP ${response.code}")
                    val body = response.body ?: error("Empty response body")
                    val totalBytes = body.contentLength().coerceAtLeast(0L)
                    var downloaded = 0L
                    var lastReportMs = 0L
                    val buffer = ByteArray(16 * 1024)

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            while (true) {
                                ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs > 300L) {
                                    lastReportMs = now
                                    val progress = if (totalBytes > 0L) (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0.5f
                                    libraryRepository.upsertDownloadState(
                                        id = id,
                                        track = track,
                                        type = type,
                                        qualityLabel = initialLabel,
                                        videoQuality = videoQuality,
                                        status = DownloadStatus.DOWNLOADING,
                                        progress = progress,
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes
                                    )
                                }
                            }
                        }
                    }

                    // Atomic promotion only after full transfer succeeds
                    if (destFile.exists()) destFile.delete()
                    if (!tempFile.renameTo(destFile)) {
                        tempFile.copyTo(destFile, overwrite = true)
                        tempFile.delete()
                    }
                    partFile = null

                    libraryRepository.upsertDownloadState(
                        id = id,
                        track = track,
                        type = type,
                        qualityLabel = "${streamInfo.codec} ${streamInfo.bitrateKbps}k",
                        videoQuality = videoQuality,
                        status = DownloadStatus.COMPLETED,
                        progress = 1f,
                        bytesDownloaded = downloaded,
                        totalBytes = downloaded.coerceAtLeast(totalBytes),
                        localPath = destFile.absolutePath
                    )
                }
            } catch (ce: CancellationException) {
                libraryRepository.upsertDownloadState(
                    id = id,
                    track = track,
                    type = type,
                    qualityLabel = initialLabel,
                    videoQuality = videoQuality,
                    status = DownloadStatus.PAUSED,
                    progress = 0f,
                    bytesDownloaded = 0L,
                    totalBytes = 0L
                )
                throw ce
            } catch (t: Throwable) {
                partFile?.let { runCatching { it.delete() } }
                libraryRepository.upsertDownloadState(
                    id = id,
                    track = track,
                    type = type,
                    qualityLabel = initialLabel,
                    videoQuality = videoQuality,
                    status = DownloadStatus.FAILED,
                    progress = 0f,
                    bytesDownloaded = 0L,
                    totalBytes = 0L,
                    errorMessage = t.message ?: "Download failed"
                )
            } finally {
                activeCalls.remove(id)
                activeJobs.remove(id)
            }
        }
        job.invokeOnCompletion {
            activeCalls.remove(id)?.cancel()
        }
        activeJobs[id] = job
    }

    fun pauseDownload(item: DownloadItem) {
        activeCalls.remove(item.id)?.cancel()
        activeJobs.remove(item.id)?.cancel()
    }

    fun cancelAndDelete(item: DownloadItem) {
        activeCalls.remove(item.id)?.cancel()
        activeJobs.remove(item.id)?.cancel()
        val safeId = item.track.id.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        downloadsDir.listFiles { f ->
            f.isFile && f.name.startsWith("${safeId}_${item.type.name}") && f.name.endsWith(".part")
        }?.forEach { runCatching { it.delete() } }
        scope.launch {
            libraryRepository.removeDownload(item)
        }
    }

    fun getLocalFilePath(trackId: String): String? {
        val safeId = trackId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val candidates = downloadsDir.listFiles { f ->
            f.isFile &&
                f.name.startsWith("${safeId}_") &&
                !f.name.endsWith(".part") &&
                f.length() > 0L
        }
        return candidates?.firstOrNull()?.absolutePath
    }
}
