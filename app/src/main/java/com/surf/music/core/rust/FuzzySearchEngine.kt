package com.surf.music.core.rust

import com.surf.music.core.model.Track
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Fuzzy search & ranking engine using Jaro-Winkler similarity + subsequence boost + recency/play-count boost.
 */
object FuzzySearchEngine {

    fun rankTracks(
        query: String,
        tracks: List<Track>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 50
    ): List<Track> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return tracks.take(limit)

        return tracks
            .mapNotNull { track ->
                val titleSim = scoreField(q, track.title)
                val artistSim = scoreField(q, track.artist) * 0.85
                val albumSim = track.album?.let { scoreField(q, it) * 0.55 } ?: 0.0
                val baseScore = maxOf(titleSim, artistSim, albumSim)
                if (baseScore < 0.35) return@mapNotNull null

                val playBoost = if (track.playCount > 0) ln((track.playCount + 1).toDouble()) * 0.04 else 0.0
                val ageDays = if (track.lastPlayedAt > 0L) ((nowMs - track.lastPlayedAt).coerceAtLeast(0L) / 86_400_000.0) else 365.0
                val recencyBoost = (1.0 / (1.0 + ageDays / 14.0)) * 0.06
                track to (baseScore + playBoost + recencyBoost)
            }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
    }

    fun scoreField(queryLower: String, candidate: String): Double {
        val c = candidate.trim().lowercase()
        if (c.isEmpty() || queryLower.isEmpty()) return 0.0
        if (c == queryLower) return 1.0
        if (c.startsWith(queryLower)) return 0.96
        if (c.contains(queryLower)) return 0.88
        if (isSubsequence(queryLower, c)) return 0.72 + (queryLower.length.toDouble() / c.length) * 0.12
        return jaroWinkler(queryLower, c)
    }

    fun isSubsequence(needle: String, haystack: String): Boolean {
        var i = 0
        var j = 0
        while (i < needle.length && j < haystack.length) {
            if (needle[i] == haystack[j]) i++
            j++
        }
        return i == needle.length
    }

    fun jaroWinkler(s1: String, s2: String): Double {
        val jaro = jaro(s1, s2)
        if (jaro < 0.7) return jaro
        var prefix = 0
        val maxPrefix = min(4, min(s1.length, s2.length))
        while (prefix < maxPrefix && s1[prefix] == s2[prefix]) {
            prefix++
        }
        return jaro + prefix * 0.1 * (1.0 - jaro)
    }

    private fun jaro(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0

        val matchDistance = max(0, max(s1.length, s2.length) / 2 - 1)
        val s1Matches = BooleanArray(s1.length)
        val s2Matches = BooleanArray(s2.length)
        var matches = 0

        for (i in s1.indices) {
            val start = max(0, i - matchDistance)
            val end = min(i + matchDistance + 1, s2.length)
            for (j in start until end) {
                if (s2Matches[j] || s1[i] != s2[j]) continue
                s1Matches[i] = true
                s2Matches[j] = true
                matches++
                break
            }
        }
        if (matches == 0) return 0.0

        var transpositions = 0
        var k = 0
        for (i in s1.indices) {
            if (!s1Matches[i]) continue
            while (!s2Matches[k]) k++
            if (s1[i] != s2[k]) transpositions++
            k++
        }

        val m = matches.toDouble()
        return (m / s1.length + m / s2.length + (m - transpositions / 2.0) / m) / 3.0
    }
}
