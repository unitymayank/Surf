package com.surf.music.core.rust

import com.surf.music.core.model.LyricsDocument
import com.surf.music.core.model.LyricsLine
import com.surf.music.core.model.LyricsSource
import com.surf.music.core.model.LyricsSyncType
import com.surf.music.core.model.LyricsWord
import kotlin.math.abs
import kotlin.math.max

/**
 * Pure Kotlin mirror of rust-core's unified lyrics parser & interpolator.
 * Supports plain text, standard LRC, enhanced word-synced LRC, and TTML syllable-synced lyrics.
 *
 * Offset convention: [LyricsDocument.offsetMs] is stored separately and NEVER baked into
 * line/word timestamps, so lookup helpers apply it once and stay 100% in sync when the user
 * adjusts timing offset.
 */
object LyricsEngine {

    private val LINE_TIMESTAMP_REGEX = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val WORD_TIMESTAMP_REGEX = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>([^<\r\n]*)""")
    private val OFFSET_REGEX = Regex("""\[offset:\s*(-?\d+)\s*]""", RegexOption.IGNORE_CASE)
    private val INSTRUMENTAL_REGEX = Regex("""^\s*\[?\s*(instrumental|music|♪+)\s*]?\s*$""", RegexOption.IGNORE_CASE)

    // Case-insensitive attribute matchers supporting both single and double quotes
    private val TTML_BEGIN_REGEX = Regex("""\bbegin\s*=\s*(?:"([^"]+)"|'([^']+)')""", RegexOption.IGNORE_CASE)
    private val TTML_END_REGEX = Regex("""\bend\s*=\s*(?:"([^"]+)"|'([^']+)')""", RegexOption.IGNORE_CASE)
    private val TTML_AGENT_REGEX = Regex("""\bttm:agent\s*=\s*(?:"([^"]+)"|'([^']+)')""", RegexOption.IGNORE_CASE)
    private val TTML_ROLE_BG_REGEX = Regex("""\bttm:role\s*=\s*(?:"x-bg"|'x-bg')""", RegexOption.IGNORE_CASE)
    private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
    private val NUMERIC_HEX_ENTITY_REGEX = Regex("""&#x([0-9a-fA-F]+);""")
    private val NUMERIC_DEC_ENTITY_REGEX = Regex("""&#(\d+);""")

    fun parseAuto(
        trackId: String,
        raw: String,
        source: LyricsSource = LyricsSource.LRCLIB,
        title: String = "",
        artist: String = "",
        translationRaw: String? = null
    ): LyricsDocument {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return LyricsDocument(trackId = trackId, title = title, artist = artist, source = source)
        }
        val lower = trimmed.lowercase()
        val doc = when {
            (lower.contains("<tt") && lower.contains("<p")) || lower.contains("<p begin=") ->
                parseTtml(trackId, trimmed, source, title, artist)
            WORD_TIMESTAMP_REGEX.containsMatchIn(trimmed) ->
                parseEnhancedLrc(trackId, trimmed, source, title, artist)
            LINE_TIMESTAMP_REGEX.containsMatchIn(trimmed) ->
                parseLrc(trackId, trimmed, source, title, artist)
            else ->
                parsePlain(trackId, trimmed, source, title, artist)
        }
        return if (!translationRaw.isNullOrBlank()) {
            alignTranslations(doc, translationRaw)
        } else {
            doc
        }
    }

    fun parsePlain(
        trackId: String,
        raw: String,
        source: LyricsSource = LyricsSource.FALLBACK,
        title: String = "",
        artist: String = ""
    ): LyricsDocument {
        val lines = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { text ->
                LyricsLine(
                    text = text,
                    startMs = 0L,
                    endMs = 0L,
                    isInstrumental = INSTRUMENTAL_REGEX.matches(text)
                )
            }
            .toList()
        val isInstrumental = lines.size == 1 && lines.first().isInstrumental
        return LyricsDocument(
            trackId = trackId,
            title = title,
            artist = artist,
            syncType = if (lines.isEmpty()) LyricsSyncType.NONE else LyricsSyncType.PLAIN,
            source = source,
            lines = lines,
            isInstrumental = isInstrumental
        )
    }

    fun parseLrc(
        trackId: String,
        raw: String,
        source: LyricsSource = LyricsSource.LRCLIB,
        title: String = "",
        artist: String = ""
    ): LyricsDocument {
        val offsetMs = OFFSET_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val parsed = mutableListOf<LyricsLine>()
        val terminators = mutableListOf<Long>()

        for (rawLine in raw.lineSequence()) {
            val matches = LINE_TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val content = LINE_TIMESTAMP_REGEX.replace(rawLine, "").trim()
            val isInst = INSTRUMENTAL_REGEX.matches(content)

            for (match in matches) {
                val timeMs = parseLrcTimestamp(match.groupValues[1], match.groupValues[2], match.groupValues.getOrNull(3))
                    ?: continue
                if (content.isEmpty()) {
                    // Bare timestamp terminates the preceding lyric line across instrumental breaks
                    terminators.add(timeMs)
                } else {
                    parsed.add(
                        LyricsLine(
                            text = content,
                            startMs = timeMs,
                            endMs = timeMs,
                            isInstrumental = isInst
                        )
                    )
                }
            }
        }

        val sorted = finalizeLineEndTimes(parsed, terminators)
        return LyricsDocument(
            trackId = trackId,
            title = title,
            artist = artist,
            syncType = if (sorted.isEmpty()) LyricsSyncType.NONE else LyricsSyncType.LINE_SYNCED,
            source = source,
            lines = sorted,
            offsetMs = offsetMs,
            isInstrumental = sorted.size == 1 && sorted.first().isInstrumental
        )
    }

    fun parseEnhancedLrc(
        trackId: String,
        raw: String,
        source: LyricsSource = LyricsSource.LRCLIB,
        title: String = "",
        artist: String = ""
    ): LyricsDocument {
        val offsetMs = OFFSET_REGEX.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val parsed = mutableListOf<LyricsLine>()
        val terminators = mutableListOf<Long>()

        for (rawLine in raw.lineSequence()) {
            val lineMatches = LINE_TIMESTAMP_REGEX.findAll(rawLine).toList()
            if (lineMatches.isEmpty()) continue

            // Strip all leading/repeated [mm:ss.xx] tags from the body
            val body = LINE_TIMESTAMP_REGEX.replace(rawLine, "").trim()
            if (body.isEmpty()) {
                for (lm in lineMatches) {
                    parseLrcTimestamp(lm.groupValues[1], lm.groupValues[2], lm.groupValues.getOrNull(3))
                        ?.let { terminators.add(it) }
                }
                continue
            }

            val wordMatches = WORD_TIMESTAMP_REGEX.findAll(body).toList()
            for (lm in lineMatches) {
                val lineStart = parseLrcTimestamp(lm.groupValues[1], lm.groupValues[2], lm.groupValues.getOrNull(3))
                    ?: continue

                if (wordMatches.isEmpty()) {
                    parsed.add(
                        LyricsLine(
                            text = body,
                            startMs = lineStart,
                            endMs = lineStart,
                            isInstrumental = INSTRUMENTAL_REGEX.matches(body)
                        )
                    )
                    continue
                }

                // If repeated chorus has multiple [mm:ss] tags, shift word timings relative to first tag
                val baseTagMs = parseLrcTimestamp(
                    lineMatches.first().groupValues[1],
                    lineMatches.first().groupValues[2],
                    lineMatches.first().groupValues.getOrNull(3)
                ) ?: lineStart
                val delta = lineStart - baseTagMs

                val words = mutableListOf<LyricsWord>()
                val lineTextBuilder = StringBuilder()
                for (i in wordMatches.indices) {
                    val wm = wordMatches[i]
                    val rawWStart = parseLrcTimestamp(wm.groupValues[1], wm.groupValues[2], wm.groupValues.getOrNull(3))
                        ?: continue
                    val wStart = (rawWStart + delta).coerceAtLeast(0L)
                    val rawToken = wm.groupValues[4]
                    if (rawToken.isEmpty()) continue
                    val nextStart = wordMatches.getOrNull(i + 1)?.let { nm ->
                        parseLrcTimestamp(nm.groupValues[1], nm.groupValues[2], nm.groupValues.getOrNull(3))
                            ?.plus(delta)
                            ?.coerceAtLeast(0L)
                    }
                    val wEnd = max(wStart + 100L, nextStart ?: (wStart + 450L))
                    // Preserve original inter-word/syllable spacing
                    lineTextBuilder.append(rawToken)
                    words.add(
                        LyricsWord(
                            text = rawToken,
                            startMs = wStart,
                            endMs = wEnd
                        )
                    )
                }

                val fullText = lineTextBuilder.toString().trim().ifBlank {
                    WORD_TIMESTAMP_REGEX.replace(body, "$4").trim()
                }
                if (fullText.isNotEmpty()) {
                    val endMs = words.lastOrNull()?.endMs ?: (lineStart + 2500L)
                    parsed.add(
                        LyricsLine(
                            text = fullText,
                            startMs = lineStart,
                            endMs = max(lineStart, endMs),
                            words = words
                        )
                    )
                }
            }
        }

        val sorted = finalizeLineEndTimes(parsed, terminators)
        val hasWords = sorted.any { it.words.isNotEmpty() }
        return LyricsDocument(
            trackId = trackId,
            title = title,
            artist = artist,
            syncType = when {
                sorted.isEmpty() -> LyricsSyncType.NONE
                hasWords -> LyricsSyncType.WORD_SYNCED
                else -> LyricsSyncType.LINE_SYNCED
            },
            source = source,
            lines = sorted,
            offsetMs = offsetMs
        )
    }

    fun parseTtml(
        trackId: String,
        raw: String,
        source: LyricsSource = LyricsSource.BETTER_LYRICS,
        title: String = "",
        artist: String = ""
    ): LyricsDocument {
        val parsed = mutableListOf<LyricsLine>()
        var hasSyllables = false

        var cursor = 0
        while (cursor < raw.length) {
            val openIdx = findTagOpen(raw, "p", cursor)
            if (openIdx < 0) break
            val openTagEnd = raw.indexOf('>', openIdx)
            if (openTagEnd < 0) break
            val attrs = raw.substring(openIdx + 2, openTagEnd)
            val isSelfClosing = attrs.trimEnd().endsWith("/")
            if (isSelfClosing) {
                cursor = openTagEnd + 1
                continue
            }
            val closeIdx = findTagClose(raw, "p", openTagEnd + 1)
            if (closeIdx < 0) break
            val inner = raw.substring(openTagEnd + 1, closeIdx)
            cursor = closeIdx + 4

            val beginMs = matchAttr(TTML_BEGIN_REGEX, attrs)?.let(::parseTtmlTimestamp) ?: continue
            val endMs = matchAttr(TTML_END_REGEX, attrs)?.let(::parseTtmlTimestamp) ?: (beginMs + 3000L)
            val agent = matchAttr(TTML_AGENT_REGEX, attrs)
            val isBgLine = TTML_ROLE_BG_REGEX.containsMatchIn(attrs)

            val words = mutableListOf<LyricsWord>()
            val textBuilder = StringBuilder()
            parseTtmlSpans(
                input = inner,
                inheritedBg = isBgLine,
                wordsOut = words,
                textOut = textBuilder
            )
            if (words.isNotEmpty()) hasSyllables = true

            val lineText = textBuilder.toString().replace(Regex("\\s+"), " ").trim()
            if (lineText.isNotEmpty()) {
                parsed.add(
                    LyricsLine(
                        text = lineText,
                        startMs = beginMs.coerceAtLeast(0L),
                        endMs = max(beginMs.coerceAtLeast(0L), endMs),
                        words = words,
                        isBackground = isBgLine,
                        agent = agent
                    )
                )
            }
        }

        val sorted = finalizeLineEndTimes(parsed, emptyList())
        return LyricsDocument(
            trackId = trackId,
            title = title,
            artist = artist,
            syncType = when {
                sorted.isEmpty() -> LyricsSyncType.NONE
                hasSyllables -> LyricsSyncType.SYLLABLE_SYNCED
                else -> LyricsSyncType.LINE_SYNCED
            },
            source = source,
            lines = sorted
        )
    }

    /**
     * Depth-tracked recursive TTML `<span>` parser so nested spans (e.g. Apple Music `x-bg`
     * containing timed child spans) never truncate prematurely, and inter-span whitespace is preserved.
     */
    private fun parseTtmlSpans(
        input: String,
        inheritedBg: Boolean,
        wordsOut: MutableList<LyricsWord>,
        textOut: StringBuilder
    ) {
        var pos = 0
        while (pos < input.length) {
            val openIdx = findTagOpen(input, "span", pos)
            if (openIdx < 0) {
                val tail = decodeXmlEntities(HTML_TAG_REGEX.replace(input.substring(pos), ""))
                textOut.append(tail)
                break
            }
            if (openIdx > pos) {
                val between = decodeXmlEntities(HTML_TAG_REGEX.replace(input.substring(pos, openIdx), ""))
                textOut.append(between)
            }
            val openTagEnd = input.indexOf('>', openIdx)
            if (openTagEnd < 0) break
            val attrs = input.substring(openIdx + 5, openTagEnd)
            val selfClosing = attrs.trimEnd().endsWith("/")
            if (selfClosing) {
                pos = openTagEnd + 1
                continue
            }
            val closeIdx = findMatchingClose(input, "span", openTagEnd + 1)
            if (closeIdx < 0) {
                pos = openTagEnd + 1
                continue
            }
            val inner = input.substring(openTagEnd + 1, closeIdx)
            val spanBg = inheritedBg || TTML_ROLE_BG_REGEX.containsMatchIn(attrs)
            val sBegin = matchAttr(TTML_BEGIN_REGEX, attrs)?.let(::parseTtmlTimestamp)
            val sEnd = matchAttr(TTML_END_REGEX, attrs)?.let(::parseTtmlTimestamp)

            val hasNestedSpan = findTagOpen(inner, "span", 0) >= 0
            if (hasNestedSpan) {
                parseTtmlSpans(inner, spanBg, wordsOut, textOut)
            } else {
                val rawSpanText = decodeXmlEntities(HTML_TAG_REGEX.replace(inner, ""))
                if (rawSpanText.isNotEmpty()) {
                    textOut.append(rawSpanText)
                    if (sBegin != null && sEnd != null && rawSpanText.isNotBlank()) {
                        wordsOut.add(
                            LyricsWord(
                                text = rawSpanText,
                                startMs = sBegin.coerceAtLeast(0L),
                                endMs = max(sBegin.coerceAtLeast(0L), sEnd),
                                isBackground = spanBg
                            )
                        )
                    }
                }
            }
            pos = closeIdx + 7 // length of "</span>"
        }
    }

    /**
     * Aligns a secondary LRC/plain translation document onto the primary document's lines.
     */
    fun alignTranslations(primary: LyricsDocument, translationRaw: String): LyricsDocument {
        if (primary.lines.isEmpty()) return primary
        val transDoc = if (LINE_TIMESTAMP_REGEX.containsMatchIn(translationRaw)) {
            parseLrc(primary.trackId, translationRaw, primary.source)
        } else {
            parsePlain(primary.trackId, translationRaw, primary.source)
        }
        if (transDoc.lines.isEmpty()) return primary

        val updated = primary.lines.mapIndexed { idx, line ->
            val matched = if (transDoc.isSynced) {
                transDoc.lines.minByOrNull { abs(it.startMs - line.startMs) }
                    ?.takeIf { abs(it.startMs - line.startMs) <= 1500L }
                    ?.text
            } else {
                transDoc.lines.getOrNull(idx)?.text
            }
            if (matched != null && matched != line.text) {
                line.copy(translation = matched)
            } else {
                line
            }
        }
        return primary.copy(lines = updated)
    }

    /**
     * Binary-search lookup for the active line index at [positionMs].
     * Applies [LyricsDocument.offsetMs] once.
     */
    fun findActiveLineIndex(document: LyricsDocument, positionMs: Long): Int {
        if (!document.isSynced || document.lines.isEmpty()) return -1
        val pos = (positionMs - document.offsetMs).coerceAtLeast(0L)
        val lines = document.lines
        if (pos < lines.first().startMs) return -1

        var low = 0
        var high = lines.lastIndex
        var result = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= pos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    /**
     * Binary-search lookup for the active word index within [line] at [positionMs],
     * applying optional [offsetMs] to stay synchronized with line lookup.
     */
    fun findActiveWordIndex(line: LyricsLine, positionMs: Long, offsetMs: Long = 0L): Int {
        val words = line.words
        if (words.isEmpty()) return -1
        val pos = (positionMs - offsetMs).coerceAtLeast(0L)
        if (pos < words.first().startMs) return -1

        var low = 0
        var high = words.lastIndex
        var result = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (words[mid].startMs <= pos) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    /**
     * Returns normalized [0f..1f] fill progress for a single word at [positionMs].
     */
    fun wordProgress(word: LyricsWord, positionMs: Long, offsetMs: Long = 0L): Float {
        val pos = (positionMs - offsetMs).coerceAtLeast(0L)
        if (pos <= word.startMs) return 0f
        if (pos >= word.endMs) return 1f
        val span = (word.endMs - word.startMs).coerceAtLeast(1L)
        return ((pos - word.startMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
    }

    private fun finalizeLineEndTimes(
        lines: List<LyricsLine>,
        terminators: List<Long>
    ): List<LyricsLine> {
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.sortedBy { it.startMs }
        val sortedTerms = terminators.sorted()
        return sorted.mapIndexed { idx, line ->
            val nextLineStart = sorted.getOrNull(idx + 1)?.startMs
            val nextTerminator = sortedTerms.firstOrNull { term ->
                term > line.startMs && (nextLineStart == null || term <= nextLineStart)
            }
            val computedEnd = when {
                nextTerminator != null -> max(line.startMs + 250L, nextTerminator)
                line.endMs > line.startMs -> line.endMs
                nextLineStart != null -> max(line.startMs + 250L, nextLineStart)
                else -> line.startMs + 4000L
            }
            line.copy(endMs = computedEnd)
        }
    }

    private fun matchAttr(regex: Regex, attrs: String): String? {
        val m = regex.find(attrs) ?: return null
        return m.groupValues[1].ifEmpty { m.groupValues.getOrNull(2).orEmpty() }.takeIf { it.isNotEmpty() }
    }

    private fun findTagOpen(input: String, tagName: String, fromIndex: Int): Int {
        val needle = "<$tagName"
        var idx = fromIndex
        while (idx < input.length) {
            val found = input.indexOf(needle, idx, ignoreCase = true)
            if (found < 0) return -1
            val after = found + needle.length
            if (after < input.length && isXmlNameDelim(input[after])) {
                return found
            }
            idx = after
        }
        return -1
    }

    private fun findTagClose(input: String, tagName: String, fromIndex: Int): Int {
        val needle = "</$tagName"
        var idx = fromIndex
        while (idx < input.length) {
            val found = input.indexOf(needle, idx, ignoreCase = true)
            if (found < 0) return -1
            val after = found + needle.length
            if (after < input.length && (input[after] == '>' || input[after].isWhitespace())) {
                return found
            }
            idx = after
        }
        return -1
    }

    private fun findMatchingClose(input: String, tagName: String, fromIndex: Int): Int {
        var depth = 1
        var cursor = fromIndex
        while (cursor < input.length) {
            val nextOpen = findTagOpen(input, tagName, cursor)
            val nextClose = findTagClose(input, tagName, cursor)
            if (nextClose < 0) return -1
            if (nextOpen in 0 until nextClose) {
                val tagEnd = input.indexOf('>', nextOpen)
                val isSelfClosing = tagEnd > nextOpen && input[tagEnd - 1] == '/'
                if (!isSelfClosing) depth++
                cursor = if (tagEnd >= 0) tagEnd + 1 else nextOpen + tagName.length + 1
            } else {
                depth--
                if (depth == 0) return nextClose
                cursor = nextClose + tagName.length + 3
            }
        }
        return -1
    }

    private fun isXmlNameDelim(ch: Char): Boolean =
        ch == '>' || ch == '/' || ch.isWhitespace()

    private fun parseLrcTimestamp(minStr: String, secStr: String, fracStr: String?): Long? {
        val min = minStr.toLongOrNull() ?: return null
        val sec = secStr.toLongOrNull() ?: return null
        if (sec >= 60L) return null
        val ms = when {
            fracStr.isNullOrEmpty() -> 0L
            fracStr.length == 1 -> (fracStr.toLongOrNull() ?: return null) * 100L
            fracStr.length == 2 -> (fracStr.toLongOrNull() ?: return null) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: return null
        }
        return (min * 60_000L) + (sec * 1_000L) + ms
    }

    private fun parseTtmlTimestamp(raw: String): Long? {
        val clean = raw.trim()
        if (clean.endsWith("ms")) {
            return clean.removeSuffix("ms").toDoubleOrNull()?.toLong()?.coerceAtLeast(0L)
        }
        if (clean.endsWith("s")) {
            return clean.removeSuffix("s").toDoubleOrNull()?.times(1000.0)?.toLong()?.coerceAtLeast(0L)
        }
        val parts = clean.split(':')
        return try {
            when (parts.size) {
                3 -> {
                    val h = parts[0].toLong()
                    val m = parts[1].toLong()
                    val s = parts[2].toDouble()
                    ((h * 3600L + m * 60L) * 1000L + (s * 1000.0).toLong()).coerceAtLeast(0L)
                }
                2 -> {
                    val m = parts[0].toLong()
                    val s = parts[1].toDouble()
                    (m * 60_000L + (s * 1000.0).toLong()).coerceAtLeast(0L)
                }
                1 -> (parts[0].toDouble() * 1000.0).toLong().coerceAtLeast(0L)
                else -> null
            }
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun decodeXmlEntities(text: String): String {
        var out = text
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&nbsp;", " ")
        out = NUMERIC_HEX_ENTITY_REGEX.replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull(16)
            when {
                code == 160 -> " "
                code != null && code in 1..0x10FFFF -> String(Character.toChars(code))
                else -> m.value
            }
        }
        out = NUMERIC_DEC_ENTITY_REGEX.replace(out) { m ->
            val code = m.groupValues[1].toIntOrNull()
            when {
                code == 160 -> " "
                code != null && code in 1..0x10FFFF -> String(Character.toChars(code))
                else -> m.value
            }
        }
        return out.replace("&amp;", "&")
    }
}
