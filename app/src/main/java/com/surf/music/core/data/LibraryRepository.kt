package com.surf.music.core.data

import androidx.room.withTransaction
import com.surf.music.core.data.db.DownloadEntity
import com.surf.music.core.data.db.ListeningHistoryEntity
import com.surf.music.core.data.db.PlaylistEntity
import com.surf.music.core.data.db.PlaylistTrackEntity
import com.surf.music.core.data.db.QueueItemEntity
import com.surf.music.core.data.db.SurfDatabase
import com.surf.music.core.data.db.TrackEntity
import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.DownloadItem
import com.surf.music.core.model.DownloadStatus
import com.surf.music.core.model.DownloadType
import com.surf.music.core.model.ListeningEntry
import com.surf.music.core.model.ListeningStats
import com.surf.music.core.model.Playlist
import com.surf.music.core.model.TopArtistStat
import com.surf.music.core.model.TopTrackStat
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import com.surf.music.core.model.VideoQuality
import com.surf.music.core.rust.AudioFidelityEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

class LibraryRepository(
    private val db: SurfDatabase
) {
    val allTracks: Flow<List<Track>> = db.trackDao().observeAll().map { list -> list.map { it.toModel() } }
    val likedTracks: Flow<List<Track>> = db.trackDao().observeLiked().map { list -> list.map { it.toModel() } }
    val localTracks: Flow<List<Track>> = db.trackDao().observeLocal().map { list -> list.map { it.toModel() } }
    val recentlyPlayed: Flow<List<Track>> = db.trackDao().observeRecentlyPlayed(40).map { list -> list.map { it.toModel() } }

    // Reactive single-query JOIN (no N+1, auto-updates when playlist_tracks changes)
    val playlists: Flow<List<Playlist>> = db.playlistDao().observeAllWithCounts().map { list ->
        list.map { row ->
            val entity = row.playlist
            Playlist(
                id = entity.id,
                title = entity.title,
                description = entity.description,
                artworkUrl = entity.artworkUrl,
                author = entity.author,
                trackCount = row.trackCount,
                isEditable = entity.isEditable,
                isSyncedFromSpotify = entity.isSyncedFromSpotify,
                spotifyPlaylistId = entity.spotifyPlaylistId,
                updatedAt = entity.updatedAt
            )
        }
    }

    val history: Flow<List<ListeningEntry>> = db.historyDao().observeRecent(500).map { list ->
        list.map {
            ListeningEntry(
                id = it.id,
                trackId = it.trackId,
                title = it.title,
                artist = it.artist,
                artworkUrl = it.artworkUrl,
                durationPlayedMs = it.durationPlayedMs,
                playedAt = it.playedAt,
                source = runCatching { TrackSource.valueOf(it.source) }.getOrDefault(TrackSource.YOUTUBE_MUSIC),
                fidelityScore = it.fidelityScore,
                fidelityTier = runCatching { AudioQualityTier.valueOf(it.fidelityTier) }.getOrDefault(AudioQualityTier.HIGH)
            )
        }
    }

    val listeningStats: Flow<ListeningStats> = history.map { entries ->
        if (entries.isEmpty()) return@map ListeningStats()
        val totalTime = entries.sumOf { it.durationPlayedMs }
        val avgFidelity = (entries.sumOf { it.fidelityScore }.toDouble() / entries.size.toDouble()).roundToInt()
        val losslessCount = entries.count {
            it.fidelityTier == AudioQualityTier.LOSSLESS ||
                it.fidelityTier == AudioQualityTier.HI_RES ||
                it.fidelityTier == AudioQualityTier.BIT_PERFECT
        }
        val hiResCount = entries.count {
            it.fidelityTier == AudioQualityTier.HI_RES || it.fidelityTier == AudioQualityTier.BIT_PERFECT
        }

        // Case-insensitive artist grouping while preserving display name
        val topArtists = entries
            .groupBy { it.artist.trim().lowercase() }
            .map { (_, items) ->
                TopArtistStat(
                    artist = items.first().artist,
                    playCount = items.size,
                    totalTimeMs = items.sumOf { it.durationPlayedMs },
                    imageUrl = items.firstOrNull { !it.artworkUrl.isNullOrBlank() }?.artworkUrl
                )
            }
            .sortedByDescending { it.totalTimeMs }
            .take(10)

        val topTracks = entries
            .groupBy { it.trackId }
            .map { (trackId, items) ->
                val first = items.first()
                TopTrackStat(
                    trackId = trackId,
                    title = first.title,
                    artist = first.artist,
                    playCount = items.size,
                    totalTimeMs = items.sumOf { it.durationPlayedMs },
                    artworkUrl = first.artworkUrl
                )
            }
            .sortedByDescending { it.playCount }
            .take(10)

        val distribution = entries.groupingBy { it.fidelityTier.badgeText }.eachCount()

        ListeningStats(
            totalListeningTimeMs = totalTime,
            totalTracksPlayed = entries.size,
            averageFidelityScore = avgFidelity,
            hiResPercentage = (hiResCount.toFloat() / entries.size.toFloat()) * 100f,
            losslessTracksPlayed = losslessCount,
            topArtists = topArtists,
            topTracks = topTracks,
            fidelityDistribution = distribution,
            periodLabel = "All Time"
        )
    }

    val downloads: Flow<List<DownloadItem>> = combine(
        db.downloadDao().observeAll(),
        db.trackDao().observeAll()
    ) { downloadEntities, trackEntities ->
        val trackMap = trackEntities.associateBy { it.id }
        downloadEntities.mapNotNull { entity ->
            val track = trackMap[entity.trackId]?.toModel() ?: return@mapNotNull null
            DownloadItem(
                id = entity.id,
                track = track,
                type = runCatching { DownloadType.valueOf(entity.type) }.getOrDefault(DownloadType.AUDIO),
                qualityLabel = entity.qualityLabel,
                videoQuality = entity.videoQuality?.let { runCatching { VideoQuality.valueOf(it) }.getOrNull() },
                status = runCatching { DownloadStatus.valueOf(entity.status) }.getOrDefault(DownloadStatus.QUEUED),
                progress = entity.progress,
                bytesDownloaded = entity.bytesDownloaded,
                totalBytes = entity.totalBytes,
                localPath = entity.localPath,
                errorMessage = entity.errorMessage,
                addedAt = entity.addedAt
            )
        }
    }

    /**
     * Inserts or updates track metadata while preserving user state
     * (`isLiked`, `isDownloaded`, `playCount`, `lastPlayedAt`).
     */
    suspend fun upsertTrack(track: Track) {
        db.withTransaction {
            val merged = mergePreservingUserState(track, db.trackDao().getById(track.id))
            db.trackDao().upsert(merged)
        }
    }

    suspend fun upsertTracks(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        db.withTransaction {
            val existing = db.trackDao().getByIds(tracks.map { it.id }).associateBy { it.id }
            db.trackDao().upsertAll(tracks.map { mergePreservingUserState(it, existing[it.id]) })
        }
    }

    suspend fun toggleLike(track: Track): Boolean = db.withTransaction {
        val existing = db.trackDao().getById(track.id)
        val newLiked = !(existing?.isLiked ?: track.isLiked)
        if (existing == null) {
            db.trackDao().upsert(track.copy(isLiked = newLiked).toEntity())
        } else {
            db.trackDao().setLiked(track.id, newLiked)
        }
        newLiked
    }

    suspend fun recordPlay(track: Track, durationPlayedMs: Long, isUsbDac: Boolean = false, bitPerfect: Boolean = false) {
        db.withTransaction {
            val existing = db.trackDao().getById(track.id)
            if (existing == null) {
                db.trackDao().upsert(track.toEntity())
            }
            val now = System.currentTimeMillis()
            db.trackDao().recordPlay(track.id, now)
            val score = AudioFidelityEngine.score(track, isUsbDac, bitPerfect)
            db.historyDao().insert(
                ListeningHistoryEntity(
                    trackId = track.id,
                    title = track.title,
                    artist = track.artist,
                    artworkUrl = track.artworkUrl,
                    durationPlayedMs = durationPlayedMs.coerceAtLeast(1000L),
                    playedAt = now,
                    source = track.source.name,
                    fidelityScore = score.totalScore,
                    fidelityTier = score.tier.name
                )
            )
        }
    }

    suspend fun createPlaylist(title: String, description: String? = null, initialTracks: List<Track> = emptyList()): Playlist {
        val id = "pl_${UUID.randomUUID().toString().take(8)}"
        val now = System.currentTimeMillis()
        db.withTransaction {
            db.playlistDao().upsert(
                PlaylistEntity(
                    id = id,
                    title = title.trim().ifBlank { "New Playlist" },
                    description = description,
                    updatedAt = now
                )
            )
            if (initialTracks.isNotEmpty()) {
                val existing = db.trackDao().getByIds(initialTracks.map { it.id }).associateBy { it.id }
                db.trackDao().upsertAll(initialTracks.map { mergePreservingUserState(it, existing[it.id]) })
                initialTracks.forEachIndexed { idx, track ->
                    db.playlistDao().addTrackToPlaylist(PlaylistTrackEntity(id, track.id, idx, now))
                }
            }
        }
        return Playlist(
            id = id,
            title = title.trim().ifBlank { "New Playlist" },
            description = description,
            trackCount = initialTracks.size,
            updatedAt = now,
            tracks = initialTracks
        )
    }

    suspend fun addTrackToPlaylist(playlistId: String, track: Track) {
        db.withTransaction {
            val merged = mergePreservingUserState(track, db.trackDao().getById(track.id))
            db.trackDao().upsert(merged)
            val pos = db.playlistDao().countTracks(playlistId)
            db.playlistDao().addTrackToPlaylist(PlaylistTrackEntity(playlistId, track.id, pos))
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        db.playlistDao().removeTrackFromPlaylist(playlistId, trackId)
    }

    suspend fun deletePlaylist(playlistId: String) {
        db.withTransaction {
            db.playlistDao().clearPlaylistTracks(playlistId)
            db.playlistDao().deletePlaylist(playlistId)
        }
    }

    fun observePlaylistTracks(playlistId: String): Flow<List<Track>> =
        db.playlistDao().observeTracksForPlaylist(playlistId).map { list -> list.map { it.toModel() } }

    suspend fun enqueueDownload(
        track: Track,
        type: DownloadType = DownloadType.AUDIO,
        videoQuality: VideoQuality? = null
    ): DownloadItem {
        val id = "dl_${track.id}_${type.name}"
        val label = when {
            type == DownloadType.VIDEO_4K && videoQuality != null -> "${videoQuality.label} Video"
            type == DownloadType.VIDEO_4K -> "4K UHD Video"
            else -> "${track.codec} ${track.bitrateKbps}k"
        }
        val totalEst = if (type == DownloadType.VIDEO_4K) 185_000_000L else 12_500_000L
        val addedAt = System.currentTimeMillis()
        val entity = DownloadEntity(
            id = id,
            trackId = track.id,
            type = type.name,
            qualityLabel = label,
            videoQuality = videoQuality?.name,
            status = DownloadStatus.COMPLETED.name,
            progress = 1f,
            bytesDownloaded = totalEst,
            totalBytes = totalEst,
            addedAt = addedAt
        )
        db.withTransaction {
            val merged = mergePreservingUserState(track, db.trackDao().getById(track.id)).copy(isDownloaded = true)
            db.trackDao().upsert(merged)
            db.downloadDao().upsert(entity)
        }
        return DownloadItem(
            id = id,
            track = track.copy(isDownloaded = true),
            type = type,
            qualityLabel = label,
            videoQuality = videoQuality,
            status = DownloadStatus.COMPLETED,
            progress = 1f,
            bytesDownloaded = totalEst,
            totalBytes = totalEst,
            addedAt = addedAt
        )
    }

    suspend fun upsertDownloadState(
        id: String,
        track: Track,
        type: DownloadType,
        qualityLabel: String,
        videoQuality: VideoQuality?,
        status: DownloadStatus,
        progress: Float,
        bytesDownloaded: Long,
        totalBytes: Long,
        localPath: String? = null,
        errorMessage: String? = null
    ) {
        val entity = DownloadEntity(
            id = id,
            trackId = track.id,
            type = type.name,
            qualityLabel = qualityLabel,
            videoQuality = videoQuality?.name,
            status = status.name,
            progress = progress.coerceIn(0f, 1f),
            bytesDownloaded = bytesDownloaded.coerceAtLeast(0L),
            totalBytes = totalBytes.coerceAtLeast(0L),
            localPath = localPath,
            errorMessage = errorMessage,
            addedAt = System.currentTimeMillis()
        )
        db.withTransaction {
            val isDone = status == DownloadStatus.COMPLETED
            val merged = mergePreservingUserState(track, db.trackDao().getById(track.id))
                .let { if (isDone) it.copy(isDownloaded = true) else it }
            db.trackDao().upsert(merged)
            db.downloadDao().upsert(entity)
        }
    }

    suspend fun removeDownload(item: DownloadItem) {
        item.localPath?.let { path -> runCatching { File(path).delete() } }
        db.withTransaction {
            db.downloadDao().delete(item.id)
            db.trackDao().setDownloaded(item.track.id, false)
        }
    }

    suspend fun clearAllDownloads() {
        val paths = db.downloadDao().getAllLocalPaths()
        paths.forEach { path -> runCatching { File(path).delete() } }
        db.withTransaction {
            db.downloadDao().clearAll()
            db.trackDao().clearAllDownloadedFlags()
        }
    }

    suspend fun saveQueue(tracks: List<Track>) {
        db.withTransaction {
            db.queueDao().clear()
            if (tracks.isEmpty()) return@withTransaction
            val existing = db.trackDao().getByIds(tracks.map { it.id }).associateBy { it.id }
            db.trackDao().upsertAll(tracks.map { mergePreservingUserState(it, existing[it.id]) })
            db.queueDao().insertAll(tracks.mapIndexed { idx, t -> QueueItemEntity(idx, t.id) })
        }
    }

    suspend fun loadQueue(): List<Track> {
        val items = db.queueDao().getAll()
        if (items.isEmpty()) return emptyList()
        val trackMap = db.trackDao().getByIds(items.map { it.trackId }).associateBy { it.id }
        return items.mapNotNull { trackMap[it.trackId]?.toModel() }
    }

    suspend fun clearHistory() = db.historyDao().clear()

    private fun mergePreservingUserState(incoming: Track, existing: TrackEntity?): TrackEntity {
        val base = incoming.toEntity()
        if (existing == null) return base
        return base.copy(
            isLiked = existing.isLiked,
            isDownloaded = existing.isDownloaded,
            playCount = maxOf(existing.playCount, base.playCount),
            lastPlayedAt = maxOf(existing.lastPlayedAt, base.lastPlayedAt)
        )
    }

    private fun Track.toEntity() = TrackEntity(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        localUri = localUri,
        source = source.name,
        codec = codec,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        channels = channels,
        loudnessDb = loudnessDb,
        peakLevel = peakLevel,
        isExplicit = isExplicit,
        isLiked = isLiked,
        isDownloaded = isDownloaded,
        hasVideo = hasVideo,
        year = year,
        genre = genre,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt
    )

    private fun TrackEntity.toModel() = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        localUri = localUri,
        source = runCatching { TrackSource.valueOf(source) }.getOrDefault(TrackSource.YOUTUBE_MUSIC),
        codec = codec,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        channels = channels,
        loudnessDb = loudnessDb,
        peakLevel = peakLevel,
        isExplicit = isExplicit,
        isLiked = isLiked,
        isDownloaded = isDownloaded,
        hasVideo = hasVideo,
        year = year,
        genre = genre,
        playCount = playCount,
        lastPlayedAt = lastPlayedAt
    )
}
