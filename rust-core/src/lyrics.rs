//! Unified lyrics parser & interpolator.
//!
//! Supports standard LRC, enhanced word-synced LRC (`<mm:ss.xx>word`),
//! TTML syllable-synced XML (`<p>` / `<span>`), plain text lyrics,
//! translation alignment, and O(log n) binary-search active line/word lookup.

/// Detected source format of parsed lyrics.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum LyricsFormat {
    Plain,
    Lrc,
    EnhancedLrc,
    Ttml,
    Unknown,
}

/// A timed word or syllable within a lyric line.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LyricWord {
    pub text: String,
    pub start_ms: u64,
    pub end_ms: u64,
}

/// A single lyric line with optional word timings and aligned translation.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LyricLine {
    pub start_ms: u64,
    pub end_ms: u64,
    pub text: String,
    pub words: Vec<LyricWord>,
    pub translation: Option<String>,
}

/// Metadata extracted from LRC header tags or TTML containers.
#[derive(Debug, Clone, Default, PartialEq, Eq)]
pub struct LyricsMetadata {
    pub title: Option<String>,
    pub artist: Option<String>,
    pub album: Option<String>,
    pub author: Option<String>,
    pub offset_ms: i64,
    pub length_ms: Option<u64>,
}

/// Result of parsing lyrics input in any supported format.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParsedLyrics {
    pub format: LyricsFormat,
    pub metadata: LyricsMetadata,
    pub lines: Vec<LyricLine>,
    pub is_synced: bool,
    pub is_word_synced: bool,
}

/// Interpolated playback state for a given timestamp.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct ActiveLyricState {
    pub line_index: Option<usize>,
    pub word_index: Option<usize>,
    pub line_progress: f32,
    pub word_progress: f32,
}

impl Default for ParsedLyrics {
    fn default() -> Self {
        Self {
            format: LyricsFormat::Unknown,
            metadata: LyricsMetadata::default(),
            lines: Vec::new(),
            is_synced: false,
            is_word_synced: false,
        }
    }
}

impl ParsedLyrics {
    /// Returns the index of the active line at `position_ms` using binary search.
    ///
    /// For unsynced or empty lyrics, returns `None`.
    pub fn find_active_line(&self, position_ms: u64) -> Option<usize> {
        if !self.is_synced || self.lines.is_empty() {
            return None;
        }
        let idx = self.lines.partition_point(|line| line.start_ms <= position_ms);
        if idx == 0 {
            None
        } else {
            Some(idx - 1)
        }
    }

    /// Returns the index of the active word inside `line_index` at `position_ms` using binary search.
    pub fn find_active_word(&self, line_index: usize, position_ms: u64) -> Option<usize> {
        let line = self.lines.get(line_index)?;
        if line.words.is_empty() {
            return None;
        }
        let idx = line.words.partition_point(|word| word.start_ms <= position_ms);
        if idx == 0 {
            None
        } else {
            Some(idx - 1)
        }
    }

    /// Returns normalized progress `[0.0, 1.0]` within `line_index` at `position_ms`.
    pub fn line_progress(&self, line_index: usize, position_ms: u64) -> f32 {
        let Some(line) = self.lines.get(line_index) else {
            return 0.0;
        };
        compute_progress(line.start_ms, line.end_ms, position_ms)
    }

    /// Returns normalized progress `[0.0, 1.0]` within `word_index` of `line_index` at `position_ms`.
    pub fn word_progress(&self, line_index: usize, word_index: usize, position_ms: u64) -> f32 {
        let Some(word) = self.lines.get(line_index).and_then(|l| l.words.get(word_index)) else {
            return 0.0;
        };
        compute_progress(word.start_ms, word.end_ms, position_ms)
    }

    /// Computes active line, active word, and interpolation progress at `position_ms`.
    pub fn lookup(&self, position_ms: u64) -> ActiveLyricState {
        let line_index = self.find_active_line(position_ms);
        let Some(li) = line_index else {
            return ActiveLyricState {
                line_index: None,
                word_index: None,
                line_progress: 0.0,
                word_progress: 0.0,
            };
        };
        let word_index = self.find_active_word(li, position_ms);
        let line_progress = self.line_progress(li, position_ms);
        let word_progress = word_index
            .map(|wi| self.word_progress(li, wi, position_ms))
            .unwrap_or(0.0);
        ActiveLyricState {
            line_index: Some(li),
            word_index,
            line_progress,
            word_progress,
        }
    }
}

fn compute_progress(start_ms: u64, end_ms: u64, position_ms: u64) -> f32 {
    if position_ms <= start_ms {
        return 0.0;
    }
    if end_ms <= start_ms {
        return 1.0;
    }
    if position_ms >= end_ms {
        return 1.0;
    }
    let elapsed = (position_ms - start_ms) as f64;
    let duration = (end_ms - start_ms) as f64;
    (elapsed / duration).clamp(0.0, 1.0) as f32
}

/// Auto-detects format and parses lyrics text into [`ParsedLyrics`].
pub fn parse_lyrics(input: &str) -> ParsedLyrics {
    let trimmed = input.trim_start_matches('\u{feff}').trim();
    if trimmed.is_empty() {
        return ParsedLyrics::default();
    }

    let lower = trimmed.to_ascii_lowercase();
    if lower.contains("<tt") && lower.contains("<p") {
        let ttml = parse_ttml(trimmed);
        if !ttml.lines.is_empty() {
            return ttml;
        }
    }

    if looks_like_lrc(trimmed) {
        let lrc = parse_lrc(trimmed);
        if lrc.is_synced {
            return lrc;
        }
    }

    parse_plain(trimmed)
}

fn looks_like_lrc(input: &str) -> bool {
    for line in input.lines().take(64) {
        let t = line.trim();
        if let Some(rest) = t.strip_prefix('[') {
            if let Some(end) = rest.find(']') {
                let tag = &rest[..end];
                if parse_lrc_timestamp(tag).is_some() {
                    return true;
                }
            }
        }
    }
    false
}

/// Parses plain, unsynced lyrics.
pub fn parse_plain(input: &str) -> ParsedLyrics {
    let cleaned = input.trim_start_matches('\u{feff}');
    let mut lines = Vec::new();
    for raw in cleaned.lines() {
        let text = raw.trim();
        if !text.is_empty() {
            lines.push(LyricLine {
                start_ms: 0,
                end_ms: 0,
                text: text.to_string(),
                words: Vec::new(),
                translation: None,
            });
        }
    }

    if lines.is_empty() {
        return ParsedLyrics::default();
    }

    ParsedLyrics {
        format: LyricsFormat::Plain,
        metadata: LyricsMetadata::default(),
        lines,
        is_synced: false,
        is_word_synced: false,
    }
}

/// Parses standard LRC and enhanced word-synced LRC (`<mm:ss.xx>word`).
///
/// Malformed timestamps are ignored safely without panicking. Multiple timestamps
/// on a single line expand into separate sorted entries.
pub fn parse_lrc(input: &str) -> ParsedLyrics {
    let cleaned = input.trim_start_matches('\u{feff}');
    let mut metadata = LyricsMetadata::default();
    let mut raw_entries: Vec<(u64, String, Vec<LyricWord>)> = Vec::new();
    let mut any_word_sync = false;

    for raw_line in cleaned.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }

        let mut cursor = line;
        let mut timestamps: Vec<u64> = Vec::new();
        let mut consumed_meta = false;

        while let Some(after_open) = cursor.strip_prefix('[') {
            let Some(close_idx) = after_open.find(']') else {
                break;
            };
            let tag = &after_open[..close_idx];
            if let Some(ms) = parse_lrc_timestamp(tag) {
                timestamps.push(ms);
                cursor = &after_open[close_idx + 1..];
            } else if timestamps.is_empty() && parse_metadata_tag(tag, &mut metadata) {
                consumed_meta = true;
                cursor = &after_open[close_idx + 1..];
            } else {
                // Unknown or malformed bracket tag; skip gracefully if nothing follows
                // timestamps, otherwise treat remaining text as lyric content.
                break;
            }
        }

        if timestamps.is_empty() {
            let _ = consumed_meta;
            continue;
        }

        let content = cursor.trim();
        let (plain_text, words) = parse_enhanced_lrc_words(content);
        if !words.is_empty() {
            any_word_sync = true;
        }

        for ts in timestamps {
            raw_entries.push((ts, plain_text.clone(), words.clone()));
        }
    }

    if raw_entries.is_empty() {
        return ParsedLyrics {
            format: LyricsFormat::Unknown,
            metadata,
            lines: Vec::new(),
            is_synced: false,
            is_word_synced: false,
        };
    }

    let offset = metadata.offset_ms;
    let mut lines: Vec<LyricLine> = raw_entries
        .into_iter()
        .map(|(ts, text, mut words)| {
            let adjusted_start = apply_offset(ts, offset);
            for w in &mut words {
                w.start_ms = apply_offset(w.start_ms, offset);
                w.end_ms = apply_offset(w.end_ms, offset).max(w.start_ms);
            }
            LyricLine {
                start_ms: adjusted_start,
                end_ms: adjusted_start,
                text,
                words,
                translation: None,
            }
        })
        .collect();

    lines.sort_by_key(|l| l.start_ms);
    fill_line_and_word_ends(&mut lines, metadata.length_ms);

    let format = if any_word_sync {
        LyricsFormat::EnhancedLrc
    } else {
        LyricsFormat::Lrc
    };

    ParsedLyrics {
        format,
        metadata,
        lines,
        is_synced: true,
        is_word_synced: any_word_sync,
    }
}

fn apply_offset(ms: u64, offset_ms: i64) -> u64 {
    let v = (ms as i128).saturating_add(offset_ms as i128);
    if v <= 0 {
        0
    } else if v > u64::MAX as i128 {
        u64::MAX
    } else {
        v as u64
    }
}

fn parse_metadata_tag(tag: &str, meta: &mut LyricsMetadata) -> bool {
    let Some((key, val)) = tag.split_once(':') else {
        return false;
    };
    let value = val.trim();
    match key.trim().to_ascii_lowercase().as_str() {
        "ti" => {
            if !value.is_empty() {
                meta.title = Some(value.to_string());
            }
            true
        }
        "ar" => {
            if !value.is_empty() {
                meta.artist = Some(value.to_string());
            }
            true
        }
        "al" => {
            if !value.is_empty() {
                meta.album = Some(value.to_string());
            }
            true
        }
        "by" | "au" => {
            if !value.is_empty() {
                meta.author = Some(value.to_string());
            }
            true
        }
        "offset" => {
            if let Ok(parsed) = value.parse::<i64>() {
                meta.offset_ms = parsed;
            }
            true
        }
        "length" => {
            if let Some(ms) = parse_lrc_timestamp(value) {
                meta.length_ms = Some(ms);
            }
            true
        }
        _ => false,
    }
}

/// Parses LRC timestamp strings such as `01:23.45`, `01:23.456`, `01:23`, or `01:02:03.456`.
fn parse_lrc_timestamp(raw: &str) -> Option<u64> {
    let s = raw.trim();
    if s.is_empty() || s.starts_with('-') {
        return None;
    }

    let (time_part, frac_ms) = match s.split_once('.') {
        Some((t, f)) => {
            if f.is_empty() || !f.bytes().all(|b| b.is_ascii_digit()) {
                return None;
            }
            let ms = parse_fractional_ms(f)?;
            (t, ms)
        }
        None => match s.split_once(':') {
            Some(_) => (s, 0),
            None => return None,
        },
    };

    let parts: Vec<&str> = time_part.split(':').collect();
    match parts.as_slice() {
        [mm, ss] => {
            if mm.is_empty()
                || ss.is_empty()
                || !mm.bytes().all(|b| b.is_ascii_digit())
                || !ss.bytes().all(|b| b.is_ascii_digit())
            {
                return None;
            }
            let minutes: u64 = mm.parse().ok()?;
            let seconds: u64 = ss.parse().ok()?;
            if seconds >= 60 {
                return None;
            }
            minutes
                .checked_mul(60)?
                .checked_add(seconds)?
                .checked_mul(1000)?
                .checked_add(frac_ms)
        }
        [hh, mm, ss] => {
            if hh.is_empty()
                || mm.is_empty()
                || ss.is_empty()
                || !hh.bytes().all(|b| b.is_ascii_digit())
                || !mm.bytes().all(|b| b.is_ascii_digit())
                || !ss.bytes().all(|b| b.is_ascii_digit())
            {
                return None;
            }
            let hours: u64 = hh.parse().ok()?;
            let minutes: u64 = mm.parse().ok()?;
            let seconds: u64 = ss.parse().ok()?;
            if minutes >= 60 || seconds >= 60 {
                return None;
            }
            hours
                .checked_mul(3600)?
                .checked_add(minutes.checked_mul(60)?)?
                .checked_add(seconds)?
                .checked_mul(1000)?
                .checked_add(frac_ms)
        }
        _ => None,
    }
}

fn parse_fractional_ms(frac: &str) -> Option<u64> {
    if frac.is_empty() || !frac.bytes().all(|b| b.is_ascii_digit()) {
        return None;
    }
    let bytes = frac.as_bytes();
    let d0 = (bytes[0] - b'0') as u64;
    let d1 = bytes.get(1).map_or(0, |b| (b - b'0') as u64);
    let d2 = bytes.get(2).map_or(0, |b| (b - b'0') as u64);
    Some(d0 * 100 + d1 * 10 + d2)
}

fn parse_enhanced_lrc_words(content: &str) -> (String, Vec<LyricWord>) {
    if !content.contains('<') || !content.contains('>') {
        return (content.to_string(), Vec::new());
    }

    let mut words: Vec<LyricWord> = Vec::new();
    let mut reconstructed = String::new();
    let mut cursor = content;
    let mut current_start: Option<u64> = None;
    let mut found_any_tag = false;

    while let Some(lt_idx) = cursor.find('<') {
        let before = &cursor[..lt_idx];
        if !before.is_empty() {
            if let Some(start_ms) = current_start {
                let text = before.to_string();
                reconstructed.push_str(&text);
                if !text.trim().is_empty() {
                    words.push(LyricWord {
                        text,
                        start_ms,
                        end_ms: start_ms,
                    });
                }
            } else {
                reconstructed.push_str(before);
            }
        }

        let after_lt = &cursor[lt_idx + 1..];
        let Some(gt_idx) = after_lt.find('>') else {
            // Unclosed '<', append literally and finish.
            reconstructed.push_str(&cursor[lt_idx..]);
            cursor = "";
            break;
        };

        let tag = &after_lt[..gt_idx];
        if let Some(ts) = parse_lrc_timestamp(tag) {
            found_any_tag = true;
            current_start = Some(ts);
            cursor = &after_lt[gt_idx + 1..];
        } else {
            // Not a word timestamp; preserve literally.
            let literal = &cursor[lt_idx..lt_idx + 1 + gt_idx + 1];
            reconstructed.push_str(literal);
            if let Some(start_ms) = current_start {
                if !literal.trim().is_empty() {
                    words.push(LyricWord {
                        text: literal.to_string(),
                        start_ms,
                        end_ms: start_ms,
                    });
                }
            }
            cursor = &after_lt[gt_idx + 1..];
        }
    }

    if !cursor.is_empty() {
        reconstructed.push_str(cursor);
        if let Some(start_ms) = current_start {
            if !cursor.trim().is_empty() {
                words.push(LyricWord {
                    text: cursor.to_string(),
                    start_ms,
                    end_ms: start_ms,
                });
            }
        }
    }

    if !found_any_tag {
        return (content.to_string(), Vec::new());
    }

    words.sort_by_key(|w| w.start_ms);
    (reconstructed.trim().to_string(), words)
}

fn is_xml_name_delim(b: u8) -> bool {
    matches!(b, b' ' | b'>' | b'/' | b'\t' | b'\n' | b'\r')
}

/// Finds the next occurrence of an ASCII tag prefix (case-insensitive) in `haystack`
/// starting at `from`. Safe for arbitrary UTF-8 because all searched prefixes are ASCII.
fn find_ascii_ci(haystack: &str, from: usize, needle_lower: &[u8]) -> Option<usize> {
    let bytes = haystack.as_bytes();
    if needle_lower.is_empty() || from + needle_lower.len() > bytes.len() {
        return None;
    }
    let last = bytes.len() - needle_lower.len();
    for i in from..=last {
        if bytes[i..i + needle_lower.len()].eq_ignore_ascii_case(needle_lower) {
            return Some(i);
        }
    }
    None
}

/// Finds the closing `>` of the opening/closing tag starting at `tag_start`.
fn find_matching_span_close(body: &str, inner_start: usize) -> Option<(usize, usize)> {
    let bytes = body.as_bytes();
    let mut pos = inner_start;
    let mut depth = 1usize;

    while pos < bytes.len() {
        let rel_lt = body[pos..].find('<')?;
        let lt = pos + rel_lt;
        let after_lt = lt + 1;
        if after_lt >= bytes.len() {
            return None;
        }

        if bytes[after_lt..].len() >= 5
            && bytes[after_lt..after_lt + 5].eq_ignore_ascii_case(b"/span")
        {
            let after_name = after_lt + 5;
            let next_b = bytes.get(after_name).copied().unwrap_or(0);
            if matches!(next_b, b'>' | b' ' | b'\t' | b'\n' | b'\r') {
                let rel_gt = body[after_name..].find('>')?;
                let close_end = after_name + rel_gt + 1;
                depth -= 1;
                if depth == 0 {
                    return Some((lt, close_end));
                }
                pos = close_end;
                continue;
            }
        } else if bytes[after_lt..].len() >= 4
            && bytes[after_lt..after_lt + 4].eq_ignore_ascii_case(b"span")
        {
            let after_name = after_lt + 4;
            let next_b = bytes.get(after_name).copied().unwrap_or(0);
            if is_xml_name_delim(next_b) {
                let rel_gt = body[after_name..].find('>')?;
                let gt = after_name + rel_gt;
                let attrs = &body[after_name..gt];
                if !attrs.trim_end().ends_with('/') {
                    depth += 1;
                }
                pos = gt + 1;
                continue;
            }
        }

        pos = after_lt;
    }

    None
}

/// Parses TTML syllable/word-synced lyrics XML without external dependencies.
///
/// Handles `<p begin="..." end="...">` elements (case-insensitive) and nested
/// `<span begin="..." end="...">syllable</span>` elements.
pub fn parse_ttml(input: &str) -> ParsedLyrics {
    let cleaned = input.trim_start_matches('\u{feff}');
    let mut lines: Vec<LyricLine> = Vec::new();
    let mut any_word_sync = false;

    let mut pos = 0usize;
    let bytes = cleaned.as_bytes();
    while pos < bytes.len() {
        let Some(open_start) = find_ascii_ci(cleaned, pos, b"<p") else {
            break;
        };
        let after_p = open_start + 2;
        if after_p >= bytes.len() {
            break;
        }
        let next_ch = bytes[after_p];
        if !is_xml_name_delim(next_ch) {
            pos = after_p;
            continue;
        }

        let Some(rel_gt) = cleaned[after_p..].find('>') else {
            break;
        };
        let attrs_end = after_p + rel_gt;
        let attrs = &cleaned[after_p..attrs_end];

        // Self-closing <p ... /> has no body.
        if attrs.trim_end().ends_with('/') {
            pos = attrs_end + 1;
            continue;
        }

        let body_start = attrs_end + 1;
        let mut search_from = body_start;
        let close_match = loop {
            let Some(close_start) = find_ascii_ci(cleaned, search_from, b"</p") else {
                break None;
            };
            let after_name = close_start + 3;
            let next_b = bytes.get(after_name).copied().unwrap_or(0);
            if matches!(next_b, b'>' | b' ' | b'\t' | b'\n' | b'\r') {
                let Some(rel_close_gt) = cleaned[after_name..].find('>') else {
                    break None;
                };
                break Some((close_start, after_name + rel_close_gt + 1));
            }
            search_from = after_name;
        };
        let Some((body_end, next_pos)) = close_match else {
            break;
        };
        let body = &cleaned[body_start..body_end];
        pos = next_pos;

        let p_begin = extract_xml_attr(attrs, "begin").and_then(parse_ttml_time);
        let p_end = extract_xml_attr(attrs, "end").and_then(parse_ttml_time);
        let p_dur = extract_xml_attr(attrs, "dur").and_then(parse_ttml_time);

        let (text, words) = parse_ttml_spans(body);
        let trimmed_text = collapse_whitespace(&text);

        let start_ms = p_begin
            .or_else(|| words.first().map(|w| w.start_ms))
            .unwrap_or(u64::MAX);
        if start_ms == u64::MAX {
            // Malformed or untimed <p>; skip safely.
            continue;
        }

        let end_ms = p_end
            .or_else(|| p_dur.map(|d| start_ms.saturating_add(d)))
            .or_else(|| words.last().map(|w| w.end_ms))
            .unwrap_or(start_ms)
            .max(start_ms);

        if trimmed_text.is_empty() && words.is_empty() {
            continue;
        }

        if !words.is_empty() {
            any_word_sync = true;
        }

        lines.push(LyricLine {
            start_ms,
            end_ms,
            text: trimmed_text,
            words,
            translation: None,
        });
    }

    if lines.is_empty() {
        return ParsedLyrics::default();
    }

    lines.sort_by_key(|l| l.start_ms);
    fill_line_and_word_ends(&mut lines, None);

    ParsedLyrics {
        format: LyricsFormat::Ttml,
        metadata: LyricsMetadata::default(),
        lines,
        is_synced: true,
        is_word_synced: any_word_sync,
    }
}

fn parse_ttml_spans(body: &str) -> (String, Vec<LyricWord>) {
    let mut full_text = String::new();
    let mut words: Vec<LyricWord> = Vec::new();
    let mut pos = 0usize;
    let bytes = body.as_bytes();

    while pos < body.len() {
        let Some(rel_lt) = body[pos..].find('<') else {
            full_text.push_str(&decode_xml_entities(&body[pos..]));
            break;
        };
        let lt = pos + rel_lt;
        if lt > pos {
            full_text.push_str(&decode_xml_entities(&body[pos..lt]));
        }

        let after_lt_bytes = &bytes[lt..];
        if after_lt_bytes.len() >= 5 && after_lt_bytes[..5].eq_ignore_ascii_case(b"<span") {
            let after_name = lt + 5;
            let next_byte = bytes.get(after_name).copied().unwrap_or(0);
            if is_xml_name_delim(next_byte) {
                let Some(rel_gt) = body[after_name..].find('>') else {
                    break;
                };
                let gt = after_name + rel_gt;
                let attrs = &body[after_name..gt];
                if attrs.trim_end().ends_with('/') {
                    pos = gt + 1;
                    continue;
                }
                let inner_start = gt + 1;
                let Some((inner_end, after_close)) = find_matching_span_close(body, inner_start)
                else {
                    break;
                };
                let raw_inner = &body[inner_start..inner_end];

                let begin = extract_xml_attr(attrs, "begin").and_then(parse_ttml_time);
                let end = extract_xml_attr(attrs, "end").and_then(parse_ttml_time);
                let dur = extract_xml_attr(attrs, "dur").and_then(parse_ttml_time);

                // Recursively parse nested spans (e.g. ttm:role="x-bg" wrapping timed syllables).
                let has_nested_span = find_ascii_ci(raw_inner, 0, b"<span").is_some();
                if has_nested_span {
                    let (nested_text, mut nested_words) = parse_ttml_spans(raw_inner);
                    if !nested_text.is_empty() {
                        full_text.push_str(&nested_text);
                    }
                    if !nested_words.is_empty() {
                        words.append(&mut nested_words);
                    } else if let Some(start_ms) = begin {
                        let end_ms = end
                            .or_else(|| dur.map(|d| start_ms.saturating_add(d)))
                            .unwrap_or(start_ms)
                            .max(start_ms);
                        let cleaned = collapse_whitespace(&nested_text);
                        if !cleaned.is_empty() {
                            words.push(LyricWord {
                                text: cleaned,
                                start_ms,
                                end_ms,
                            });
                        }
                    }
                } else {
                    let decoded = decode_xml_entities(&strip_xml_tags(raw_inner));
                    if !decoded.is_empty() {
                        full_text.push_str(&decoded);
                    }
                    if let Some(start_ms) = begin {
                        let end_ms = end
                            .or_else(|| dur.map(|d| start_ms.saturating_add(d)))
                            .unwrap_or(start_ms)
                            .max(start_ms);
                        if !decoded.trim().is_empty() {
                            words.push(LyricWord {
                                text: decoded,
                                start_ms,
                                end_ms,
                            });
                        }
                    }
                }
                pos = after_close;
                continue;
            }
        } else if after_lt_bytes.len() >= 3 && after_lt_bytes[..3].eq_ignore_ascii_case(b"<br") {
            let next_byte = bytes.get(lt + 3).copied().unwrap_or(0);
            if is_xml_name_delim(next_byte) {
                if let Some(rel_gt) = body[lt..].find('>') {
                    full_text.push(' ');
                    pos = lt + rel_gt + 1;
                    continue;
                }
            }
        }

        // Any other inline XML tag: skip tag itself.
        let Some(rel_gt) = body[lt..].find('>') else {
            break;
        };
        pos = lt + rel_gt + 1;
    }

    words.sort_by_key(|w| w.start_ms);
    (full_text, words)
}

fn extract_xml_attr<'a>(attrs: &'a str, name: &str) -> Option<&'a str> {
    let mut cursor = attrs;
    while !cursor.is_empty() {
        cursor = cursor.trim_start();
        if cursor.is_empty() || cursor == "/" {
            break;
        }
        let eq = cursor.find('=')?;
        let attr_name = cursor[..eq].trim();
        let after_eq = cursor[eq + 1..].trim_start();
        let quote = after_eq.chars().next()?;
        if quote != '"' && quote != '\'' {
            return None;
        }
        let val_start = 1;
        let val_end = after_eq[val_start..].find(quote)?;
        let val = &after_eq[val_start..val_start + val_end];
        if attr_name.eq_ignore_ascii_case(name) {
            return Some(val);
        }
        cursor = &after_eq[val_start + val_end + 1..];
    }
    None
}

fn parse_ttml_time(raw: &str) -> Option<u64> {
    let s = raw.trim();
    if s.is_empty() || s.starts_with('-') {
        return None;
    }

    // Offset-time syntax with unit suffix.
    if let Some(v) = s.strip_suffix("ms") {
        let num: f64 = v.trim().parse().ok()?;
        if !num.is_finite() || num < 0.0 {
            return None;
        }
        return Some(num.round().min(u64::MAX as f64) as u64);
    }
    if let Some(v) = s.strip_suffix('s') {
        let num: f64 = v.trim().parse().ok()?;
        if !num.is_finite() || num < 0.0 {
            return None;
        }
        return Some((num * 1000.0).round().min(u64::MAX as f64) as u64);
    }
    if let Some(v) = s.strip_suffix('m') {
        let num: f64 = v.trim().parse().ok()?;
        if !num.is_finite() || num < 0.0 {
            return None;
        }
        return Some((num * 60_000.0).round().min(u64::MAX as f64) as u64);
    }
    if let Some(v) = s.strip_suffix('h') {
        let num: f64 = v.trim().parse().ok()?;
        if !num.is_finite() || num < 0.0 {
            return None;
        }
        return Some((num * 3_600_000.0).round().min(u64::MAX as f64) as u64);
    }

    // Clock-time syntax: HH:MM:SS(.fff), MM:SS(.fff), or SS(.fff).
    if s.contains(':') {
        return parse_lrc_timestamp(s);
    }

    // Bare numeric seconds fallback (strictly finite & non-negative).
    let num: f64 = s.parse().ok()?;
    if !num.is_finite() || num < 0.0 {
        return None;
    }
    Some((num * 1000.0).round().min(u64::MAX as f64) as u64)
}

fn strip_xml_tags(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    let mut in_tag = false;
    for ch in s.chars() {
        match ch {
            '<' => in_tag = true,
            '>' => in_tag = false,
            _ if !in_tag => out.push(ch),
            _ => {}
        }
    }
    out
}

fn collapse_whitespace(s: &str) -> String {
    let mut out = String::with_capacity(s.len());
    let mut prev_ws = true;
    for ch in s.chars() {
        if ch.is_whitespace() {
            if !prev_ws {
                out.push(' ');
                prev_ws = true;
            }
        } else {
            out.push(ch);
            prev_ws = false;
        }
    }
    if out.ends_with(' ') {
        out.pop();
    }
    out
}

fn decode_xml_entities(s: &str) -> String {
    if !s.contains('&') {
        return s.to_string();
    }
    let mut out = String::with_capacity(s.len());
    let mut rest = s;
    while let Some(amp) = rest.find('&') {
        out.push_str(&rest[..amp]);
        let after_amp = &rest[amp + 1..];
        let Some(semi) = after_amp.find(';') else {
            out.push('&');
            rest = after_amp;
            continue;
        };
        let entity = &after_amp[..semi];
        match entity {
            "amp" => out.push('&'),
            "lt" => out.push('<'),
            "gt" => out.push('>'),
            "quot" => out.push('"'),
            "apos" => out.push('\''),
            _ if entity.starts_with("#x") || entity.starts_with("#X") => {
                if let Ok(code) = u32::from_str_radix(&entity[2..], 16) {
                    if let Some(ch) = char::from_u32(code) {
                        out.push(ch);
                    }
                }
            }
            _ if entity.starts_with('#') => {
                if let Ok(code) = entity[1..].parse::<u32>() {
                    if let Some(ch) = char::from_u32(code) {
                        out.push(ch);
                    }
                }
            }
            _ => {
                out.push('&');
                out.push_str(entity);
                out.push(';');
            }
        }
        rest = &after_amp[semi + 1..];
    }
    out.push_str(rest);
    out
}

fn fill_line_and_word_ends(lines: &mut [LyricLine], track_length_ms: Option<u64>) {
    let len = lines.len();
    for i in 0..len {
        let next_start = if i + 1 < len {
            Some(lines[i + 1].start_ms)
        } else {
            track_length_ms
        };

        let line = &mut lines[i];
        if line.end_ms <= line.start_ms {
            if let Some(ns) = next_start {
                if ns > line.start_ms {
                    line.end_ms = ns;
                }
            }
        }

        let line_end = line.end_ms;
        let wlen = line.words.len();
        for w in 0..wlen {
            let w_next = if w + 1 < wlen {
                line.words[w + 1].start_ms
            } else {
                line_end
            };
            let word = &mut line.words[w];
            if word.end_ms <= word.start_ms && w_next > word.start_ms {
                word.end_ms = w_next;
            }
        }
    }
}

/// Aligns translation lines onto `primary` in place.
///
/// When both sources are synced, matches each primary line to the nearest translation line
/// within `tolerance_ms` using binary search. Otherwise falls back to index alignment
/// when line counts match.
pub fn align_translations(
    primary: &mut ParsedLyrics,
    translation: &ParsedLyrics,
    tolerance_ms: u64,
) {
    if primary.lines.is_empty() || translation.lines.is_empty() {
        return;
    }

    if primary.is_synced && translation.is_synced {
        for line in &mut primary.lines {
            let t_lines = &translation.lines;
            let idx = t_lines.partition_point(|tl| tl.start_ms <= line.start_ms);

            let mut best: Option<(usize, u64)> = None;
            if idx < t_lines.len() {
                let d = t_lines[idx].start_ms.abs_diff(line.start_ms);
                best = Some((idx, d));
            }
            if idx > 0 {
                let prev = idx - 1;
                let d = t_lines[prev].start_ms.abs_diff(line.start_ms);
                if best.is_none_or(|(_, bd)| d <= bd) {
                    best = Some((prev, d));
                }
            }

            if let Some((best_idx, diff)) = best {
                if diff <= tolerance_ms {
                    let txt = t_lines[best_idx].text.trim();
                    if !txt.is_empty() {
                        line.translation = Some(txt.to_string());
                    }
                }
            }
        }
    } else if primary.lines.len() == translation.lines.len() {
        for (line, t_line) in primary.lines.iter_mut().zip(translation.lines.iter()) {
            let txt = t_line.text.trim();
            if !txt.is_empty() {
                line.translation = Some(txt.to_string());
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_standard_lrc_with_metadata_and_multi_timestamps() {
        let input = "\
[ti:Ocean Eyes]
[ar:Surf Artist]
[al:Waves]
[offset:500]
[00:10.00]First line
[00:15.50][00:30.00]Chorus line
[bad:timestamp]ignored
[00:20.00]Middle line
";
        let parsed = parse_lyrics(input);
        assert_eq!(parsed.format, LyricsFormat::Lrc);
        assert!(parsed.is_synced);
        assert!(!parsed.is_word_synced);
        assert_eq!(parsed.metadata.title.as_deref(), Some("Ocean Eyes"));
        assert_eq!(parsed.metadata.artist.as_deref(), Some("Surf Artist"));
        assert_eq!(parsed.metadata.offset_ms, 500);
        assert_eq!(parsed.lines.len(), 4);
        assert_eq!(parsed.lines[0].start_ms, 10_500);
        assert_eq!(parsed.lines[1].start_ms, 16_000);
        assert_eq!(parsed.lines[2].start_ms, 20_500);
        assert_eq!(parsed.lines[3].start_ms, 30_500);

        let state = parsed.lookup(18_000);
        assert_eq!(state.line_index, Some(1));
        assert!(state.line_progress > 0.0 && state.line_progress < 1.0);
    }

    #[test]
    fn parses_enhanced_word_synced_lrc() {
        let input = "[00:01.00]<00:01.00>Hello <00:01.50>world <00:02.00>surf\n[00:03.00]Next";
        let parsed = parse_lyrics(input);
        assert_eq!(parsed.format, LyricsFormat::EnhancedLrc);
        assert!(parsed.is_word_synced);
        assert_eq!(parsed.lines[0].words.len(), 3);
        assert_eq!(parsed.find_active_word(0, 1_600), Some(1));
        assert_eq!(parsed.lines[0].text, "Hello world surf");
        let st = parsed.lookup(1_750);
        assert_eq!(st.line_index, Some(0));
        assert_eq!(st.word_index, Some(1));
        assert!((st.word_progress - 0.5).abs() < 0.01);
    }

    #[test]
    fn parses_ttml_syllable_synced_with_entities() {
        let ttml = r#"
<tt xmlns="http://www.w3.org/ns/ttml">
  <body>
    <div>
      <p begin="00:00:01.000" end="00:00:04.000">
        <span begin="1.0s" end="2.0s">Rock </span>
        <span begin="2000ms" end="3000ms">&amp; </span>
        <span begin="00:00:03.000" end="00:00:04.000">Roll</span>
      </p>
      <p begin="bad_time" end="also_bad">Should skip</p>
    </div>
  </body>
</tt>"#;
        let parsed = parse_lyrics(ttml);
        assert_eq!(parsed.format, LyricsFormat::Ttml);
        assert!(parsed.is_synced);
        assert!(parsed.is_word_synced);
        assert_eq!(parsed.lines.len(), 1);
        assert_eq!(parsed.lines[0].words.len(), 3);
        assert_eq!(parsed.lines[0].text, "Rock & Roll");
        assert_eq!(parsed.find_active_line(500), None);
        assert_eq!(parsed.find_active_line(2_500), Some(0));
        assert_eq!(parsed.find_active_word(0, 2_500), Some(1));
    }

    #[test]
    fn handles_empty_and_malformed_inputs_safely() {
        assert_eq!(parse_lyrics("").format, LyricsFormat::Unknown);
        assert_eq!(parse_lyrics("   \n\t  ").lines.len(), 0);
        assert_eq!(parse_lyrics("Just line one\nLine two").format, LyricsFormat::Plain);
        assert_eq!(parse_lrc("[99:99.99]Bad\n[-00:01.00]Neg\n[00:01.abc]Bad").lines.len(), 0);
        assert_eq!(parse_ttml("<tt><p begin='-1s'>neg</p></tt>").lines.len(), 0);
    }

    #[test]
    fn aligns_synced_and_plain_translations() {
        let mut primary = parse_lrc("[00:10.00]Hola\n[00:20.00]Mundo");
        let trans = parse_lrc("[00:10.12]Hello\n[00:25.00]Far");
        align_translations(&mut primary, &trans, 500);
        assert_eq!(primary.lines[0].translation.as_deref(), Some("Hello"));
        assert_eq!(primary.lines[1].translation, None);

        let mut p_plain = parse_plain("One\nTwo");
        let t_plain = parse_plain("Uno\nDos");
        align_translations(&mut p_plain, &t_plain, 0);
        assert_eq!(p_plain.lines[0].translation.as_deref(), Some("Uno"));
        assert_eq!(p_plain.lines[1].translation.as_deref(), Some("Dos"));
    }

    #[test]
    fn negative_offset_clamps_to_zero() {
        let parsed = parse_lrc("[offset:-5000]\n[00:02.00]Early");
        assert_eq!(parsed.lines[0].start_ms, 0);
    }

    #[test]
    fn parses_uppercase_and_mixed_case_ttml_with_utf8() {
        let ttml = r#"
<TT xmlns="http://www.w3.org/ns/ttml">
  <BODY>
    <P BEGIN="1s" END="3s">
      <SPAN BEGIN="1s" END="2s">Café </SPAN>
      <Span Begin="2s" End="3s">naïve</Span>
    </P>
  </BODY>
</TT>"#;
        let parsed = parse_lyrics(ttml);
        assert_eq!(parsed.format, LyricsFormat::Ttml);
        assert!(parsed.is_synced);
        assert!(parsed.is_word_synced);
        assert_eq!(parsed.lines.len(), 1);
        assert_eq!(parsed.lines[0].text, "Café naïve");
        assert_eq!(parsed.lines[0].words.len(), 2);
        assert_eq!(parsed.lines[0].words[0].start_ms, 1_000);
        assert_eq!(parsed.lines[0].words[1].start_ms, 2_000);
    }

    #[test]
    fn parses_nested_ttml_spans() {
        let ttml = r#"
<tt>
  <body>
    <p begin="0s" end="5s">
      <span begin="0s" end="1s">Sing </span>
      <span ttm:role="x-bg"><span begin="1s" end="2s">ooh </span><span begin="2s" end="3s">aah</span></span>
      <span begin="3s" end="4s"> yeah</span>
    </p>
  </body>
</tt>"#;
        let parsed = parse_lyrics(ttml);
        assert_eq!(parsed.format, LyricsFormat::Ttml);
        assert!(parsed.is_word_synced);
        assert_eq!(parsed.lines.len(), 1);
        assert_eq!(parsed.lines[0].text, "Sing ooh aah yeah");
        assert_eq!(parsed.lines[0].words.len(), 4);
        assert_eq!(parsed.lines[0].words[1].text.trim(), "ooh");
        assert_eq!(parsed.lines[0].words[1].start_ms, 1_000);
        assert_eq!(parsed.lines[0].words[2].text.trim(), "aah");
        assert_eq!(parsed.lines[0].words[2].start_ms, 2_000);
        assert_eq!(parsed.lines[0].words[3].text.trim(), "yeah");
        assert_eq!(parsed.lines[0].words[3].start_ms, 3_000);
    }
}
