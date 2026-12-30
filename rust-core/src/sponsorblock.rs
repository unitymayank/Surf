//! SponsorBlock overlapping segment merger and loop-safe skip resolver.

/// SponsorBlock segment categories.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum SponsorCategory {
    Sponsor,
    SelfPromo,
    Interaction,
    Intro,
    Outro,
    Preview,
    MusicOfftopic,
    Filler,
    Unknown,
}

impl SponsorCategory {
    /// Parses a SponsorBlock API category string.
    pub fn from_api_str(raw: &str) -> Self {
        match raw.trim().to_ascii_lowercase().as_str() {
            "sponsor" => Self::Sponsor,
            "selfpromo" => Self::SelfPromo,
            "interaction" => Self::Interaction,
            "intro" => Self::Intro,
            "outro" => Self::Outro,
            "preview" => Self::Preview,
            "music_offtopic" => Self::MusicOfftopic,
            "filler" => Self::Filler,
            _ => Self::Unknown,
        }
    }
}

/// A single SponsorBlock skip interval in milliseconds.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SponsorSegment {
    pub start_ms: u64,
    pub end_ms: u64,
    pub category: SponsorCategory,
    pub uuid: String,
}

/// Output of resolving a skip at the current playback position.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct SkipDecision {
    pub target_ms: u64,
    pub source_start_ms: u64,
    pub source_end_ms: u64,
}

/// Filters invalid intervals (`start_ms >= end_ms`), sorts by `start_ms`, and merges
/// overlapping or adjacent segments so skip resolution never chains infinitely.
pub fn merge_segments(segments: &[SponsorSegment]) -> Vec<SponsorSegment> {
    let mut valid: Vec<SponsorSegment> = segments
        .iter()
        .filter(|s| s.start_ms < s.end_ms)
        .cloned()
        .collect();

    if valid.len() <= 1 {
        return valid;
    }

    valid.sort_by_key(|s| (s.start_ms, s.end_ms));

    let mut merged: Vec<SponsorSegment> = Vec::with_capacity(valid.len());
    for seg in valid {
        if let Some(last) = merged.last_mut() {
            if seg.start_ms <= last.end_ms {
                if seg.end_ms > last.end_ms {
                    last.end_ms = seg.end_ms;
                }
                continue;
            }
        }
        merged.push(seg);
    }

    merged
}

/// Resolves whether playback at `position_ms` should skip over a merged segment.
///
/// Uses `last_skipped_end_ms` and `epsilon_ms` to prevent re-triggering the same skip
/// boundary (infinite skip loop protection). Expects `merged` to be sorted and disjoint
/// (as returned by [`merge_segments`]).
pub fn resolve_skip(
    merged: &[SponsorSegment],
    position_ms: u64,
    last_skipped_end_ms: Option<u64>,
    epsilon_ms: u64,
) -> Option<SkipDecision> {
    if merged.is_empty() {
        return None;
    }

    let idx = merged.partition_point(|s| s.start_ms <= position_ms);
    if idx == 0 {
        return None;
    }

    let seg = &merged[idx - 1];
    // Already at or past segment end (within epsilon guard).
    if position_ms >= seg.end_ms.saturating_sub(epsilon_ms) {
        return None;
    }

    // Prevent infinite skip loop if player seek landed slightly behind last skipped end.
    if let Some(last_end) = last_skipped_end_ms {
        if last_end == seg.end_ms {
            return None;
        }
    }

    Some(SkipDecision {
        target_ms: seg.end_ms,
        source_start_ms: seg.start_ms,
        source_end_ms: seg.end_ms,
    })
}

/// Total duration covered by merged segments using saturating arithmetic.
pub fn total_skipped_ms(merged: &[SponsorSegment]) -> u64 {
    merged.iter().fold(0u64, |acc, s| {
        acc.saturating_add(s.end_ms.saturating_sub(s.start_ms))
    })
}

/// Effective track duration after removing merged SponsorBlock segments.
pub fn effective_duration_ms(total_duration_ms: u64, merged: &[SponsorSegment]) -> u64 {
    total_duration_ms.saturating_sub(total_skipped_ms(merged))
}

#[cfg(test)]
mod tests {
    use super::*;

    fn seg(start_ms: u64, end_ms: u64, cat: SponsorCategory) -> SponsorSegment {
        SponsorSegment {
            start_ms,
            end_ms,
            category: cat,
            uuid: format!("{start_ms}-{end_ms}"),
        }
    }

    #[test]
    fn merges_overlapping_touching_and_filters_invalid() {
        let input = vec![
            seg(10_000, 10_000, SponsorCategory::Sponsor), // invalid zero-len
            seg(20_000, 15_000, SponsorCategory::Intro),   // invalid reversed
            seg(5_000, 12_000, SponsorCategory::Sponsor),
            seg(10_000, 18_000, SponsorCategory::SelfPromo), // overlaps
            seg(18_000, 22_000, SponsorCategory::Outro),     // touches
            seg(30_000, 35_000, SponsorCategory::MusicOfftopic),
        ];

        let merged = merge_segments(&input);
        assert_eq!(merged.len(), 2);
        assert_eq!(merged[0].start_ms, 5_000);
        assert_eq!(merged[0].end_ms, 22_000);
        assert_eq!(merged[1].start_ms, 30_000);
        assert_eq!(merged[1].end_ms, 35_000);
        assert_eq!(total_skipped_ms(&merged), 22_000);
        assert_eq!(effective_duration_ms(100_000, &merged), 78_000);
    }

    #[test]
    fn resolves_skip_and_prevents_infinite_loop() {
        let merged = merge_segments(&[seg(10_000, 20_000, SponsorCategory::Sponsor)]);

        assert_eq!(resolve_skip(&merged, 9_999, None, 100), None);
        let d = resolve_skip(&merged, 12_000, None, 100).unwrap();
        assert_eq!(d.target_ms, 20_000);

        // Same endpoint already skipped -> never re-trigger.
        assert_eq!(resolve_skip(&merged, 19_500, Some(20_000), 100), None);

        // Inside end epsilon guard -> no jitter skip.
        assert_eq!(resolve_skip(&merged, 19_950, None, 100), None);
    }
}
