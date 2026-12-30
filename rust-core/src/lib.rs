//! `surf-core`: Zero-dependency pure-Rust engine for the Surf music player.
//!
//! Modules:
//! - [`lyrics`]: Unified LRC / Enhanced LRC / TTML / Plain parser, translation alignment, and binary-search lookup.
//! - [`fidelity`]: Auris/ReChord-style audio fidelity scoring and Hi-Res/Lossless tier classification.
//! - [`dsp`]: 10-band & 12-band biquad peaking EQ, 22 presets, mid-side vocal cut, bs2b crossfeed,
//!   soft-knee night compressor, ReplayGain with clipping guard, equal-power crossfade, and FFT visualizer math.
//! - [`sponsorblock`]: Overlapping segment merger and loop-safe skip resolver.
//! - [`search`]: Jaro-Winkler / subsequence fuzzy matching with recency and play-count boosting.
//! - [`innertube`]: InnerTube request builders (`WEB_REMIX`, `ANDROID_VR`, `IOS`, `TVHTML5_SIMPLY_EMBEDDED_PLAYER`),
//!   response parsers, and adaptive audio/video stream selector.
//! - [`library`]: Library, Playlist CRUD, M3U/M3U8 parser & exporter, Spotify CSV importer, and ListeningStats / Wrapped aggregator.
//! - [`backup`]: Surf settings/backup JSON validator & sanitizer matching `SettingsRepository.kt`.
//! - [`json`]: Minimal zero-dependency safe JSON parser & serializer.

pub mod backup;
pub mod dsp;
pub mod fidelity;
pub mod innertube;
pub mod json;
pub mod library;
pub mod lyrics;
pub mod search;
pub mod sponsorblock;

pub use backup::{
    serialize_backup_json, validate_and_sanitize_backup, BackupError, SanitizedBackupSettings,
    SanitizedEqualizerSettings, MAX_BACKUP_JSON_BYTES,
};
pub use dsp::{
    apply_hann_window, apply_mid_side_vocal_cut, compute_10band_eq, compute_12band_eq,
    compute_band_energies, compute_peaking_eq, equal_power_crossfade, fft_radix2, find_eq_preset,
    replay_gain_linear, smooth_visualizer_bands, BiquadCoeffs, BiquadState, Bs2bCrossfeedState,
    EqPreset, NightCompressorState, EQ_BAND_FREQUENCIES_12_HZ, EQ_BAND_FREQUENCIES_HZ, EQ_PRESETS,
};
pub use fidelity::{
    score_audio_fidelity, AudioCodec, AudioFormatInput, FidelityBreakdown, FidelityReport,
    FidelityTier,
};
pub use innertube::{
    build_browse_request, build_next_request, build_player_request, build_search_request,
    build_suggestions_request, parse_home_sections, parse_next_queue, parse_search_response,
    parse_search_suggestions, select_best_streams, InnerTubeAdaptiveFormat, InnerTubeClientType,
    InnerTubeError, InnerTubeHomeSection, InnerTubeItem, InnerTubeItemKind,
    InnerTubeStreamSelection,
};
pub use json::{escape_json_str, parse_json, JsonError, JsonValue};
pub use library::{
    compute_listening_stats, export_m3u, parse_m3u, parse_spotify_csv, HistoryEntry, Library,
    LibraryError, LibraryTrack, ListeningStats, Playlist, SpotifyCsvRow, TierCount, TopArtistStat,
    TopTrackStat,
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
