package com.surf.music.core.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.surf.music.core.model.Track
import com.surf.music.core.model.TrackSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Scoped-storage safe local Hi-Res audio scanner (Android 10–15+).
 * Extracts codec, bitrate, sample rate, and bit depth heuristics from MediaStore & MediaExtractor.
 */
class LocalHiResScanner(private val context: Context) {

    fun hasAudioPermission(): Boolean {
        val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        return ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun scan(): List<Track> = withContext(Dispatchers.IO) {
        if (!hasAudioPermission()) return@withContext emptyList()
        val tracks = mutableListOf<Track>()
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.YEAR)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, mediaId)
                    val albumId = cursor.getLong(albumIdCol)
                    val artworkUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    val mime = cursor.getString(mimeCol).orEmpty()
                    val codec = codecFromMime(mime)
                    val reportedBitrateBps = if (bitrateCol >= 0) cursor.getInt(bitrateCol) else 0
                    val bitrateKbps = if (reportedBitrateBps > 0) reportedBitrateBps / 1000 else defaultBitrateForCodec(codec)

                    val (sampleRate, bitDepth, channels) = probeAudioFormat(contentUri, codec)

                    tracks.add(
                        Track(
                            id = "local_$mediaId",
                            title = cursor.getString(titleCol).orEmpty().ifBlank { "Unknown Track" },
                            artist = cursor.getString(artistCol).orEmpty().ifBlank { "Unknown Artist" },
                            album = cursor.getString(albumCol),
                            albumId = "local_album_$albumId",
                            durationMs = cursor.getLong(durationCol).coerceAtLeast(0L),
                            artworkUrl = artworkUri,
                            localUri = contentUri.toString(),
                            source = TrackSource.LOCAL_HIRES,
                            codec = codec,
                            bitrateKbps = bitrateKbps,
                            sampleRateHz = sampleRate,
                            bitDepth = bitDepth,
                            channels = channels,
                            year = cursor.getInt(yearCol).takeIf { it > 1900 }
                        )
                    )
                }
            }
        }
        tracks
    }

    private fun probeAudioFormat(uri: Uri, codec: String): Triple<Int, Int, Int> {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(context, uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    } else 44_100
                    val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    } else 2
                    val bitDepth = when {
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING) -> {
                            when (format.getInteger(MediaFormat.KEY_PCM_ENCODING)) {
                                android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                                android.media.AudioFormat.ENCODING_PCM_32BIT,
                                android.media.AudioFormat.ENCODING_PCM_FLOAT -> 32
                                else -> 16
                            }
                        }
                        codec == "FLAC" && sampleRate > 48_000 -> 24
                        else -> 16
                    }
                    return Triple(sampleRate, bitDepth, channels)
                }
            }
            Triple(44_100, if (codec == "FLAC") 24 else 16, 2)
        } catch (_: Exception) {
            Triple(44_100, if (codec == "FLAC") 24 else 16, 2)
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun codecFromMime(mime: String): String {
        val m = mime.lowercase()
        return when {
            m.contains("flac") -> "FLAC"
            m.contains("alac") -> "ALAC"
            m.contains("wav") || m.contains("x-wav") -> "WAV"
            m.contains("dsd") || m.contains("dsf") -> "DSD"
            m.contains("opus") -> "OPUS"
            m.contains("aac") || m.contains("mp4") -> "AAC"
            m.contains("ogg") || m.contains("vorbis") -> "VORBIS"
            m.contains("mpeg") || m.contains("mp3") -> "MP3"
            else -> "AUDIO"
        }
    }

    private fun defaultBitrateForCodec(codec: String): Int = when (codec) {
        "FLAC", "ALAC" -> 1411
        "WAV" -> 2304
        "DSD" -> 5644
        "OPUS" -> 160
        "AAC" -> 256
        "MP3" -> 320
        else -> 192
    }
}
