//! Fuzzy search & ranking engine.
//!
//! Combines Jaro-Winkler similarity, order-preserving subsequence matching
//! (rewarding contiguous runs and word boundaries), exact/prefix bonuses,
//! and recency + logarithmic play-count boosts with deterministic tie-breaking.

/// A searchable media item (track, album, or artist entry).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SearchCandidate {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub play_count: u64,
    pub last_played_ms: u64,
}

/// Ranked search result with score breakdown.
#[derive(Debug, Clone, PartialEq)]
pub struct ScoredResult {
    pub id: String,
    pub score: f64,
    pub text_score: f64,
    pub boost_score: f64,
}

/// Computes Jaro similarity in `[0.0, 1.0]` over Unicode scalar values.
pub fn jaro_similarity(a: &str, b: &str) -> f64 {
    let a_chars: Vec<char> = a.chars().collect();
    let b_chars: Vec<char> = b.chars().collect();

    if a_chars.is_empty() && b_chars.is_empty() {
        return 1.0;
    }
    if a_chars.is_empty() || b_chars.is_empty() {
        return 0.0;
    }

    let match_distance = (a_chars.len().max(b_chars.len()) / 2).saturating_sub(1);
    let mut a_matched = vec![false; a_chars.len()];
    let mut b_matched = vec![false; b_chars.len()];

    let mut matches = 0usize;
    for (i, &ac) in a_chars.iter().enumerate() {
        let start = i.saturating_sub(match_distance);
        let end = (i + match_distance + 1).min(b_chars.len());
        for j in start..end {
            if !b_matched[j] && ac == b_chars[j] {
                a_matched[i] = true;
                b_matched[j] = true;
                matches += 1;
                break;
            }
        }
    }

    if matches == 0 {
        return 0.0;
    }

    let mut transpositions = 0usize;
    let mut k = 0usize;
    for (i, &is_match) in a_matched.iter().enumerate() {
        if !is_match {
            continue;
        }
        while !b_matched[k] {
            k += 1;
        }
        if a_chars[i] != b_chars[k] {
            transpositions += 1;
        }
        k += 1;
    }

    let m = matches as f64;
    let t = (transpositions / 2) as f64;
    ((m / a_chars.len() as f64) + (m / b_chars.len() as f64) + ((m - t) / m)) / 3.0
}

/// Computes Jaro-Winkler similarity in `[0.0, 1.0]` with standard prefix scaling `p = 0.1`.
pub fn jaro_winkler(a: &str, b: &str) -> f64 {
    let jaro = jaro_similarity(a, b);
    if jaro == 0.0 {
        return 0.0;
    }

    let prefix = a
        .chars()
        .zip(b.chars())
        .take(4)
        .take_while(|(ca, cb)| ca == cb)
        .count() as f64;

    (jaro + prefix * 0.1 * (1.0 - jaro)).clamp(0.0, 1.0)
}

/// Computes an order-preserving subsequence match score in `[0.0, 1.0]`.
///
/// Rewards contiguous character runs and matches starting at word boundaries.
pub fn subsequence_score(query: &str, candidate: &str) -> f64 {
    let q: Vec<char> = query.chars().collect();
    let c: Vec<char> = candidate.chars().collect();
    if q.is_empty() {
        return 0.0;
    }
    if c.is_empty() || q.len() > c.len() {
        return 0.0;
    }

    let mut qi = 0usize;
    let mut prev_match_idx: Option<usize> = None;
    let mut score_sum = 0.0_f64;

    for (ci, &ch) in c.iter().enumerate() {
        if qi < q.len() && ch == q[qi] {
            let mut bonus = 1.0;
            if let Some(prev) = prev_match_idx {
                if ci == prev + 1 {
                    bonus += 0.5;
                }
            }
            if ci == 0 || matches!(c[ci - 1], ' ' | '-' | '_' | '/' | '(' | '[') {
                bonus += 0.4;
            }
            score_sum += bonus;
            prev_match_idx = Some(ci);
            qi += 1;
        }
    }

    if qi < q.len() {
        return 0.0;
    }

    let max_possible = q.len() as f64 * 1.9;
    let density = q.len() as f64 / c.len() as f64;
    ((score_sum / max_possible) * 0.8 + density * 0.2).clamp(0.0, 1.0)
}

fn field_text_score(query_lower: &str, field_raw: &str) -> f64 {
    if query_lower.is_empty() || field_raw.trim().is_empty() {
        return 0.0;
    }
    let field_lower = field_raw.trim().to_lowercase();
    if field_lower == query_lower {
        return 1.0;
    }
    if field_lower.starts_with(query_lower) {
        return 0.94;
    }
    if field_lower.contains(query_lower) {
        return 0.86;
    }

    let jw = jaro_winkler(query_lower, &field_lower);
    let subseq = subsequence_score(query_lower, &field_lower);

    // Also check best individual word match for multi-word titles/artists.
    let mut best_word_jw = 0.0_f64;
    for token in field_lower.split(|ch: char| !ch.is_alphanumeric()) {
        if !token.is_empty() {
            let w = jaro_winkler(query_lower, token);
            if w > best_word_jw {
                best_word_jw = w;
            }
        }
    }

    jw.max(subseq * 0.92).max(best_word_jw * 0.90)
}

/// Computes recency decay + logarithmic play-count boost in `[0.0, 0.25]`.
fn compute_boost(play_count: u64, last_played_ms: u64, now_ms: u64) -> f64 {
    let play_boost = ((1.0 + play_count as f64).ln() / 6.0).min(0.15);

    let recency_boost = if last_played_ms == 0 || now_ms == 0 {
        0.0
    } else {
        let age_days = now_ms.saturating_sub(last_played_ms) as f64 / 86_400_000.0;
        // Exponential half-life of ~14 days.
        0.10 * (-age_days / 20.0).exp()
    };

    (play_boost + recency_boost).clamp(0.0, 0.25)
}

/// Ranks candidates against `query` using fuzzy matching + recency/play-count boosting.
///
/// Sorting is deterministic: descending by `score`, then descending by `text_score`,
/// then ascending by `id`.
pub fn rank_candidates(
    query: &str,
    candidates: &[SearchCandidate],
    now_ms: u64,
) -> Vec<ScoredResult> {
    let q_lower = query.trim().to_lowercase();
    let is_empty_query = q_lower.is_empty();

    let mut results: Vec<ScoredResult> = candidates
        .iter()
        .filter_map(|c| {
            let boost_score = compute_boost(c.play_count, c.last_played_ms, now_ms);
            if is_empty_query {
                return Some(ScoredResult {
                    id: c.id.clone(),
                    score: boost_score,
                    text_score: 0.0,
                    boost_score,
                });
            }

            let title_s = field_text_score(&q_lower, &c.title);
            let artist_s = field_text_score(&q_lower, &c.artist) * 0.90;
            let album_s = field_text_score(&q_lower, &c.album) * 0.72;
            let text_score = title_s.max(artist_s).max(album_s);

            if text_score < 0.55 {
                return None;
            }

            let score = text_score + boost_score;
            Some(ScoredResult {
                id: c.id.clone(),
                score,
                text_score,
                boost_score,
            })
        })
        .collect();

    results.sort_by(|a, b| {
        b.score
            .total_cmp(&a.score)
            .then_with(|| b.text_score.total_cmp(&a.text_score))
            .then_with(|| a.id.cmp(&b.id))
    });

    results
}

#[cfg(test)]
mod tests {
    use super::*;

    fn cand(id: &str, title: &str, artist: &str, plays: u64, last_played_ms: u64) -> SearchCandidate {
        SearchCandidate {
            id: id.to_string(),
            title: title.to_string(),
            artist: artist.to_string(),
            album: String::new(),
            play_count: plays,
            last_played_ms,
        }
    }

    #[test]
    fn jaro_winkler_and_subsequence_behave_accurately() {
        assert!((jaro_winkler("surf", "surf") - 1.0).abs() < 1e-6);
        assert!(jaro_winkler("martha", "marhta") > 0.95);
        assert_eq!(jaro_winkler("", "abc"), 0.0);
        assert_eq!(jaro_winkler("", ""), 1.0);
        assert!(subsequence_score("oe", "ocean eyes") > 0.5);
        assert_eq!(subsequence_score("zzz", "ocean eyes"), 0.0);
    }

    #[test]
    fn rank_candidates_prefers_exact_and_applies_boost_deterministically() {
        let now = 1_700_000_000_000u64;
        let items = vec![
            cand("b", "Ocean Eyes", "Billie", 2, now - 86_400_000 * 30),
            cand("a", "Ocean Eyes", "Billie", 2, now - 86_400_000 * 30),
            cand("c", "Ocean Eyes", "Billie", 200, now - 3_600_000),
            cand("d", "Sunset Drive", "Wave", 500, now - 1_000),
        ];

        let ranked = rank_candidates("ocean ey", &items, now);
        assert_eq!(ranked.len(), 3);
        assert_eq!(ranked[0].id, "c"); // highest play count + recency
        // Deterministic tie break on equal score: "a" before "b".
        assert_eq!(ranked[1].id, "a");
        assert_eq!(ranked[2].id, "b");
    }

    #[test]
    fn empty_query_ranks_by_boost_only() {
        let now = 1_700_000_000_000u64;
        let items = vec![
            cand("cold", "Old", "Artist", 1, now - 86_400_000 * 90),
            cand("hot", "New", "Artist", 50, now - 1_000),
        ];
        let ranked = rank_candidates("", &items, now);
        assert_eq!(ranked[0].id, "hot");
        assert_eq!(ranked[1].id, "cold");
    }
}
