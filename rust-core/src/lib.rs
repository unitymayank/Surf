//! `surf-core`: Zero-dependency core algorithms for the Surf music player.
//!
//! Modules:
//! - [`lyrics`]: Unified LRC / Enhanced LRC / TTML / Plain parser, translation alignment, and binary-search lookup.
//! - [`fidelity`]: Auris/ReChord-style audio fidelity scoring and Hi-Res/Lossless tier classification.
//! - [`dsp`]: 10-band biquad peaking EQ, ReplayGain with clipping guard, equal-power crossfade, and FFT visualizer math.
//! - [`sponsorblock`]: Overlapping segment merger and loop-safe skip resolver.
//! - [`search`]: Jaro-Winkler / subsequence fuzzy matching with recency and play-count boosting.

pub mod dsp;
pub mod fidelity;
pub mod lyrics;
pub mod search;
pub mod sponsorblock;

pub use dsp::{
    apply_hann_window, compute_10band_eq, compute_band_energies, compute_peaking_eq,
    equal_power_crossfade, fft_radix2, replay_gain_linear, smooth_visualizer_bands, BiquadCoeffs,
    BiquadState, EQ_BAND_FREQUENCIES_HZ,
};
pub use fidelity::{
    score_audio_fidelity, AudioCodec, AudioFormatInput, FidelityBreakdown, FidelityReport,
    FidelityTier,
};
pub use lyrics::{
    align_translations, parse_lrc, parse_lyrics, parse_plain, parse_ttml, ActiveLyricState,
    LyricLine, LyricWord, LyricsFormat, LyricsMetadata, ParsedLyrics,
};
pub use search::{
    jaro_similarity, jaro_winkler, rank_candidates, subsequence_score, ScoredResult,
    SearchCandidate,
};
pub use sponsorblock::{
    effective_duration_ms, merge_segments, resolve_skip, total_skipped_ms, SkipDecision,
    SponsorCategory, SponsorSegment,
};
