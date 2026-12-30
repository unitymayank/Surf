package com.surf.music.core

import com.surf.music.core.model.AudioQualityTier
import com.surf.music.core.model.LyricsSyncType
import com.surf.music.core.model.SponsorBlockCategory
import com.surf.music.core.model.SponsorBlockSegment
import com.surf.music.core.model.Track
import com.surf.music.core.rust.AudioFidelityEngine
import com.surf.music.core.rust.DspMathEngine
import com.surf.music.core.rust.FuzzySearchEngine
import com.surf.music.core.rust.LyricsEngine
import com.surf.music.core.rust.SponsorBlockEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfCoreEngineTest {

    @Test
    fun parseEnhancedLrc_andLookupWord() {
        val raw = """
            [offset:0]
            [00:01.00]<00:01.00>Drifting <00:01.50>through <00:02.00>glass
            [00:04.00]<00:04.00>Neon <00:04.60>waves
        """.trimIndent()
        val doc = LyricsEngine.parseAuto("t1", raw)
        assertEquals(LyricsSyncType.WORD_SYNCED, doc.syncType)
        assertEquals(2, doc.lines.size)
        assertEquals(0, LyricsEngine.findActiveLineIndex(doc, 2100L))
        assertEquals(2, LyricsEngine.findActiveWordIndex(doc.lines[0], 2100L))
        assertEquals(1, LyricsEngine.findActiveLineIndex(doc, 4200L))
    }

    @Test
    fun parseTtml_syllableSynced() {
        val ttml = """
            <tt><body><div>
            <p begin="00:00:01.000" end="00:00:03.500">
                <span begin="00:00:01.000" end="00:00:01.800">Hello</span>
                <span begin="00:00:01.900" end="00:00:03.000">world</span>
            </p>
            </div></body></tt>
        """.trimIndent()
        val doc = LyricsEngine.parseAuto("t2", ttml)
        assertEquals(LyricsSyncType.SYLLABLE_SYNCED, doc.syncType)
        assertEquals(1, doc.lines.size)
        assertEquals(2, doc.lines.first().words.size)
    }

    @Test
    fun parseLrc_handlesMalformedAndEmpty() {
        assertTrue(LyricsEngine.parseAuto("e", "   ").isEmpty)
        val doc = LyricsEngine.parseLrc("m", "[99:99.00]bad\n[00:05.50]good line")
        assertEquals(1, doc.lines.size)
        assertEquals("good line", doc.lines.first().text)
    }

    @Test
    fun audioFidelity_hiResAndBitPerfect() {
        val hiRes = AudioFidelityEngine.score("FLAC", 2112, 96_000, 24, 2, true, true)
        assertEquals(AudioQualityTier.BIT_PERFECT, hiRes.tier)
        assertTrue(hiRes.totalScore >= 90)

        val opus = AudioFidelityEngine.score("OPUS", 160, 48_000, 16, 2, false, false)
        assertTrue(opus.totalScore in 50..85)
    }

    @Test
    fun dspMath_guardsNaNAndClipping() {
        val g = DspMathEngine.replayGainToLinear(Float.NaN, Float.POSITIVE_INFINITY, 0f)
        assertTrue(g.isFinite() && g > 0f)

        val clipped = DspMathEngine.replayGainToLinear(12f, 6f, 0.9f, preventClipping = true)
        assertTrue(clipped * 0.9f <= 1.001f)

        val (outV, inV) = DspMathEngine.equalPowerCrossfade(0.5f)
        val power = outV * outV + inV * inV
        assertEquals(1.0f, power, 0.01f)

        val biquad = DspMathEngine.peakingEqCoefficients(48_000.0, 1000.0, 6.0)
        assertTrue(biquad.b0.isFinite() && biquad.a1.isFinite())
    }

    @Test
    fun sponsorBlock_mergesOverlappingSegments() {
        val merged = SponsorBlockEngine.mergeSegments(
            listOf(
                SponsorBlockSegment("a", SponsorBlockCategory.SPONSOR, 1000, 5000),
                SponsorBlockSegment("b", SponsorBlockCategory.SELF_PROMO, 4500, 9000),
                SponsorBlockSegment("c", SponsorBlockCategory.OUTRO, 30000, 40000)
            )
        )
        assertEquals(2, merged.size)
        assertEquals(1000L, merged[0].startMs)
        assertEquals(9000L, merged[0].endMs)

        val hit = SponsorBlockEngine.findSkipTarget(merged, 3000L, 60000L)
        assertNotNull(hit)
        assertEquals(9000L, hit?.endMs)
        assertNull(SponsorBlockEngine.findSkipTarget(merged, 15000L, 60000L))
    }

    @Test
    fun fuzzySearch_ranksBestMatchFirst() {
        val tracks = listOf(
            Track(id = "1", title = "Ocean Waves", artist = "Sky"),
            Track(id = "2", title = "Midnight Glass", artist = "Aether Drift", playCount = 20),
            Track(id = "3", title = "Desert Sun", artist = "Sand")
        )
        val ranked = FuzzySearchEngine.rankTracks("midnigt glas", tracks)
        assertEquals("2", ranked.firstOrNull()?.id)
    }

    @Test
    fun lyricsOffset_appliedOnceForLineAndWord() {
        val raw = "[offset:500]\n[00:01.00]<00:01.00>One <00:01.50>Two"
        val doc = LyricsEngine.parseAuto("off", raw)
        assertEquals(500L, doc.offsetMs)
        assertEquals(1000L, doc.lines[0].startMs)
        // At 1400ms with +500ms offset, effective position is 900ms (before first line)
        assertEquals(-1, LyricsEngine.findActiveLineIndex(doc, 1400L))
        // At 1600ms with +500ms offset, effective position is 1100ms (line 0, word 0)
        assertEquals(0, LyricsEngine.findActiveLineIndex(doc, 1600L))
        assertEquals(0, LyricsEngine.findActiveWordIndex(doc.lines[0], 1600L, doc.offsetMs))
    }

    @Test
    fun ttml_nestedBgSpansAndCaseInsensitiveEntities() {
        val ttml = """
            <TT><BODY><DIV>
            <P begin='00:00:01.000' end='00:00:04.000'>
                <SPAN begin='1s' end='1.5s'>It&#x27;s</SPAN> <span ttm:role='x-bg'><span begin='1.6s' end='2.5s'>ooh</span></span>
            </P>
            </DIV></BODY></TT>
        """.trimIndent()
        val doc = LyricsEngine.parseAuto("nested", ttml)
        assertEquals(LyricsSyncType.SYLLABLE_SYNCED, doc.syncType)
        assertEquals(1, doc.lines.size)
        assertTrue(doc.lines[0].text.contains("It's"))
        assertTrue(doc.lines[0].text.contains("ooh"))
        assertTrue(doc.lines[0].words.any { it.isBackground && it.text == "ooh" })
    }

    @Test
    fun lrc_bareTimestampTerminatesPreviousLine() {
        val raw = "[00:01.00]First line\n[00:04.00]\n[00:15.00]After solo"
        val doc = LyricsEngine.parseLrc("bare", raw)
        assertEquals(2, doc.lines.size)
        assertEquals(4000L, doc.lines[0].endMs)
        assertEquals(15000L, doc.lines[1].startMs)
    }

    @Test
    fun enhancedLrc_multiTimestampAndSyllableSpacing() {
        val raw = "[00:10.00][01:10.00]<00:10.00>beau<00:10.20>ti<00:10.40>ful"
        val doc = LyricsEngine.parseEnhancedLrc("syl", raw)
        assertEquals(2, doc.lines.size)
        assertEquals("beautiful", doc.lines[0].text)
        assertEquals(10_000L, doc.lines[0].startMs)
        assertEquals(70_000L, doc.lines[1].startMs)
    }
}
