package com.surf.music.core.rust

import com.surf.music.core.model.SponsorBlockSegment
import kotlin.math.max

/**
 * Merges overlapping SponsorBlock segments and resolves safe skip targets without infinite loops.
 */
object SponsorBlockEngine {

    /**
     * Sorts and merges overlapping or adjacent segments (within [mergeGapMs]).
     */
    fun mergeSegments(
        segments: List<SponsorBlockSegment>,
        mergeGapMs: Long = 250L
    ): List<SponsorBlockSegment> {
        val valid = segments
            .filter { it.endMs > it.startMs && it.startMs >= 0L }
            .sortedBy { it.startMs }
        if (valid.isEmpty()) return emptyList()

        val merged = mutableListOf(valid.first())
        for (i in 1 until valid.size) {
            val current = valid[i]
            val last = merged.last()
            if (current.startMs <= last.endMs + mergeGapMs) {
                merged[merged.lastIndex] = last.copy(
                    endMs = max(last.endMs, current.endMs)
                )
            } else {
                merged.add(current)
            }
        }
        return merged
    }

    /**
     * Returns the segment to skip if [positionMs] falls strictly inside a non-skipped segment.
     * Tracks [alreadySkippedUuids] / [cooldownMs] in caller to prevent skip loops.
     */
    fun findSkipTarget(
        mergedSegments: List<SponsorBlockSegment>,
        positionMs: Long,
        durationMs: Long,
        toleranceMs: Long = 150L
    ): SponsorBlockSegment? {
        if (mergedSegments.isEmpty() || positionMs < 0L) return null
        val safeEnd = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        for (seg in mergedSegments) {
            val clampedEnd = seg.endMs.coerceAtMost(safeEnd)
            if (positionMs >= seg.startMs && positionMs < clampedEnd - toleranceMs) {
                return seg.copy(endMs = clampedEnd)
            }
        }
        return null
    }
}
