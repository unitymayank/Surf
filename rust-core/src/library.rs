//! Pure-Rust Library, Playlist CRUD, M3U/M3U8 parser & exporter, Spotify CSV importer,
//! Play History, and ListeningStats / Wrapped aggregator.

use std::collections::BTreeMap;
use std::fmt;

use crate::fidelity::{score_audio_fidelity, AudioCodec, AudioFormatInput, FidelityTier};

/// Errors produced by library/CSV import operations.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum LibraryError {
    InvalidCsv(&'static str),
    PlaylistNotFound(String),
    TrackNotFound(String),
}

impl fmt::Display for LibraryError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::InvalidCsv(msg) => write!(f, "invalid Spotify CSV: {msg}"),
            Self::PlaylistNotFound(id) => write!(f, "playlist not found: {id}"),
            Self::TrackNotFound(id) => write!(f, "track not found: {id}"),
        }
    }
}

impl std::error::Error for LibraryError {}

/// A track stored in the Surf Rust library.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct LibraryTrack {
    pub id: String,
    pub title: String,
    pub artist: String,
    pub album: String,
    pub duration_ms: u64,
    pub uri: String,
    pub codec: String,
    pub bitrate_kbps: u32,
    pub sample_rate_hz: u32,
    pub bit_depth: u8,
    pub channels: u8,
    pub liked: bool,
    pub play_count: u64,
    pub last_played_ms: u64,
}

impl LibraryTrack {
    /// Computes the Audio Fidelity score (0..=100) and tier for this track.
    pub fn fidelity(&self, usb_dac_bit_perfect: bool) -> (u8, FidelityTier) {
        let report = score_audio_fidelity(&AudioFormatInput {
            codec: AudioCodec::from_str_lossy(&self.codec),
            bitrate_kbps: self.bitrate_kbps,
            sample_rate_hz: self.sample_rate_hz,
            bit_depth: self.bit_depth,
            channels: self.channels,
            usb_dac_bit_perfect,
            direct_output: usb_dac_bit_perfect,
        });
        (report.score, report.tier)
    }
}

/// A user or imported playlist.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Playlist {
    pub id: String,
    pub title: String,
    pub description: String,
    pub track_ids: Vec<String>,
}

/// A listening history event.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct HistoryEntry {
    pub track_id: String,
    pub played_at_ms: u64,
    pub duration_played_ms: u64,
}

/// Parsed row from a Spotify CSV export.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct SpotifyCsvRow {
    pub title: String,
    pub artist: String,
    pub album: String,
    pub duration_ms: Option<u64>,
}

/// Top artist stat entry (case-insensitively aggregated).
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TopArtistStat {
    pub artist: String,
    pub play_count: u64,
    pub total_ms: u64,
}

/// Top track stat entry.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TopTrackStat {
    pub track_id: String,
    pub title: String,
    pub artist: String,
    pub play_count: u64,
    pub total_ms: u64,
}

/// Count of plays by Audio Fidelity tier badge.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct TierCount {
    pub badge: &'static str,
    pub plays: u64,
}

/// Aggregated ListeningStats / Wrapped summary.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ListeningStats {
    pub total_plays: u64,
    pub total_minutes: u64,
    pub avg_fidelity_score: u8,
    pub top_artists: Vec<TopArtistStat>,
    pub top_tracks: Vec<TopTrackStat>,
    pub tier_breakdown: Vec<TierCount>,
}

/// In-memory Surf library supporting CRUD, playlists, history, and stats.
#[derive(Debug, Clone, Default)]
pub struct Library {
    pub tracks: BTreeMap<String, LibraryTrack>,
    pub playlists: BTreeMap<String, Playlist>,
    pub history: Vec<HistoryEntry>,
}

impl Library {
    pub fn new() -> Self {
        Self::default()
    }

    pub fn add_track(&mut self, track: LibraryTrack) {
        self.tracks.insert(track.id.clone(), track);
    }

    pub fn remove_track(&mut self, track_id: &str) -> Option<LibraryTrack> {
        for pl in self.playlists.values_mut() {
            pl.track_ids.retain(|id| id != track_id);
        }
        self.tracks.remove(track_id)
    }

    pub fn toggle_like(&mut self, track_id: &str) -> Result<bool, LibraryError> {
        let track = self
            .tracks
            .get_mut(track_id)
            .ok_or_else(|| LibraryError::TrackNotFound(track_id.to_string()))?;
        track.liked = !track.liked;
        Ok(track.liked)
    }

    pub fn create_playlist(&mut self, id: &str, title: &str, description: &str) -> &Playlist {
        self.playlists.insert(
            id.to_string(),
            Playlist {
                id: id.to_string(),
                title: title.to_string(),
                description: description.to_string(),
                track_ids: Vec::new(),
            },
        );
        self.playlists.get(id).expect("just inserted")
    }

    pub fn delete_playlist(&mut self, playlist_id: &str) -> Option<Playlist> {
        self.playlists.remove(playlist_id)
    }

    pub fn add_to_playlist(
        &mut self,
        playlist_id: &str,
        track_id: &str,
    ) -> Result<(), LibraryError> {
        if !self.tracks.contains_key(track_id) {
            return Err(LibraryError::TrackNotFound(track_id.to_string()));
        }
        let pl = self
            .playlists
            .get_mut(playlist_id)
            .ok_or_else(|| LibraryError::PlaylistNotFound(playlist_id.to_string()))?;
        if !pl.track_ids.iter().any(|id| id == track_id) {
            pl.track_ids.push(track_id.to_string());
        }
        Ok(())
    }

    pub fn remove_from_playlist(
        &mut self,
        playlist_id: &str,
        track_id: &str,
    ) -> Result<(), LibraryError> {
        let pl = self
            .playlists
            .get_mut(playlist_id)
            .ok_or_else(|| LibraryError::PlaylistNotFound(playlist_id.to_string()))?;
        pl.track_ids.retain(|id| id != track_id);
        Ok(())
    }

    pub fn record_play(
        &mut self,
        track_id: &str,
        played_at_ms: u64,
        duration_played_ms: u64,
    ) -> Result<(), LibraryError> {
        let track = self
            .tracks
            .get_mut(track_id)
            .ok_or_else(|| LibraryError::TrackNotFound(track_id.to_string()))?;
        track.play_count = track.play_count.saturating_add(1);
        track.last_played_ms = track.last_played_ms.max(played_at_ms);
        self.history.push(HistoryEntry {
            track_id: track_id.to_string(),
            played_at_ms,
            duration_played_ms,
        });
        Ok(())
    }

    /// Computes Wrapped / ListeningStats across all recorded history.
    pub fn listening_stats(&self) -> ListeningStats {
        let tracks_vec: Vec<LibraryTrack> = self.tracks.values().cloned().collect();
        compute_listening_stats(&self.history, &tracks_vec)
    }
}

/// Parses an M3U or M3U8 playlist into [`LibraryTrack`] entries.
pub fn parse_m3u(input: &str) -> Vec<LibraryTrack> {
    let cleaned = input.strip_prefix('\u{feff}').unwrap_or(input);
    let mut tracks = Vec::new();
    let mut pending_duration_ms: u64 = 0;
    let mut pending_artist = "Unknown Artist".to_string();
    let mut pending_title: Option<String> = None;

    for raw_line in cleaned.lines() {
        let line = raw_line.trim();
        if line.is_empty() || line.starts_with("#EXTM3U") {
            continue;
        }
        if let Some(extinf) = line.strip_prefix("#EXTINF:") {
            let (dur_part, label_part) = extinf.split_once(',').unwrap_or((extinf, ""));
            if let Ok(sec) = dur_part.trim().parse::<i64>() {
                pending_duration_ms = if sec > 0 {
                    (sec as u64).saturating_mul(1000)
                } else {
                    0
                };
            }
            let label = label_part.trim();
            if let Some((artist, title)) = label.split_once(" - ") {
                pending_artist = artist.trim().to_string();
                pending_title = Some(title.trim().to_string());
            } else if !label.is_empty() {
                pending_artist = "Unknown Artist".to_string();
                pending_title = Some(label.to_string());
            }
            continue;
        }
        if line.starts_with('#') {
            continue;
        }

        let title = pending_title.take().unwrap_or_else(|| {
            line.rsplit(['/', '\\'])
                .next()
                .unwrap_or(line)
                .to_string()
        });
        let idx = tracks.len() + 1;
        tracks.push(LibraryTrack {
            id: format!("m3u_{idx}"),
            title,
            artist: pending_artist.clone(),
            album: String::new(),
            duration_ms: pending_duration_ms,
            uri: line.to_string(),
            codec: guess_codec_from_uri(line).to_string(),
            bitrate_kbps: 0,
            sample_rate_hz: 0,
            bit_depth: 0,
            channels: 2,
            liked: false,
            play_count: 0,
            last_played_ms: 0,
        });
        pending_duration_ms = 0;
        pending_artist = "Unknown Artist".to_string();
    }

    tracks
}

/// Exports a playlist as standard UTF-8 M3U8 text.
pub fn export_m3u(playlist_title: &str, tracks: &[LibraryTrack]) -> String {
    let mut out = String::new();
    out.push_str("#EXTM3U\n");
    if !playlist_title.trim().is_empty() {
        out.push_str(&format!("#PLAYLIST:{}\n", playlist_title.trim()));
    }
    for t in tracks {
        let secs = t.duration_ms / 1000;
        out.push_str(&format!("#EXTINF:{},{} - {}\n", secs, t.artist, t.title));
        let uri = if t.uri.trim().is_empty() {
            &t.id
        } else {
            &t.uri
        };
        out.push_str(uri);
        out.push('\n');
    }
    out
}

fn guess_codec_from_uri(uri: &str) -> &'static str {
    let lower = uri.to_ascii_lowercase();
    if lower.ends_with(".flac") {
        "FLAC"
    } else if lower.ends_with(".alac") || lower.ends_with(".m4a") {
        "ALAC"
    } else if lower.ends_with(".wav") {
        "WAV"
    } else if lower.ends_with(".dsf") || lower.ends_with(".dff") {
        "DSD"
    } else if lower.ends_with(".opus") {
        "OPUS"
    } else if lower.ends_with(".mp3") {
        "MP3"
    } else {
        "OPUS"
    }
}

/// Parses a Spotify CSV export with UTF-8 BOM stripping, RFC 4180 `""` quote escaping,
/// and header-based column mapping (matching `SpotifySyncManager.kt`).
pub fn parse_spotify_csv(input: &str) -> Result<Vec<SpotifyCsvRow>, LibraryError> {
    let cleaned = input.strip_prefix('\u{feff}').unwrap_or(input);
    let lines: Vec<&str> = cleaned
        .lines()
        .map(str::trim)
        .filter(|l| !l.is_empty())
        .collect();
    if lines.len() < 2 {
        return Err(LibraryError::InvalidCsv(
            "CSV must contain a header and at least one track row",
        ));
    }

    let headers: Vec<String> = parse_csv_line(lines[0])
        .into_iter()
        .map(|h| h.trim().to_ascii_lowercase())
        .collect();

    let title_idx = headers
        .iter()
        .position(|h| h.contains("track name") || h == "title" || h == "track")
        .unwrap_or(0);
    let artist_idx = headers
        .iter()
        .position(|h| h.contains("artist"))
        .unwrap_or(1);
    let album_idx = headers
        .iter()
        .position(|h| h.contains("album"))
        .unwrap_or(2);
    let duration_idx = headers
        .iter()
        .position(|h| h.contains("duration (ms)") || h == "duration_ms" || h == "duration");

    let mut rows = Vec::new();
    for line in &lines[1..] {
        let cols = parse_csv_line(line);
        let title = cols
            .get(title_idx)
            .map(|s| s.trim())
            .unwrap_or("")
            .to_string();
        if title.is_empty() {
            continue;
        }
        let artist = cols
            .get(artist_idx)
            .map(|s| s.trim())
            .filter(|s| !s.is_empty())
            .unwrap_or("Unknown Artist")
            .to_string();
        let album = cols
            .get(album_idx)
            .map(|s| s.trim())
            .unwrap_or("")
            .to_string();
        let duration_ms = duration_idx
            .and_then(|idx| cols.get(idx))
            .and_then(|s| s.trim().parse::<u64>().ok());

        rows.push(SpotifyCsvRow {
            title,
            artist,
            album,
            duration_ms,
        });
    }

    Ok(rows)
}

fn parse_csv_line(line: &str) -> Vec<String> {
    let mut result = Vec::new();
    let mut current = String::new();
    let mut in_quotes = false;
    let mut chars = line.chars().peekable();

    while let Some(ch) = chars.next() {
        match ch {
            '"' if in_quotes && chars.peek() == Some(&'"') => {
                current.push('"');
                chars.next();
            }
            '"' => in_quotes = !in_quotes,
            ',' if !in_quotes => {
                result.push(std::mem::take(&mut current));
            }
            other => current.push(other),
        }
    }
    result.push(current);
    result
}

/// Aggregates ListeningStats / Wrapped metrics from history entries and catalog tracks.
///
/// - Artists are grouped case-insensitively (preserving first-seen display casing).
/// - Average Audio Fidelity score is rounded to the nearest integer `0..=100`.
pub fn compute_listening_stats(
    history: &[HistoryEntry],
    tracks: &[LibraryTrack],
) -> ListeningStats {
    if history.is_empty() {
        return ListeningStats {
            total_plays: 0,
            total_minutes: 0,
            avg_fidelity_score: 0,
            top_artists: Vec::new(),
            top_tracks: Vec::new(),
            tier_breakdown: Vec::new(),
        };
    }

    let track_map: BTreeMap<&str, &LibraryTrack> =
        tracks.iter().map(|t| (t.id.as_str(), t)).collect();

    let mut total_plays = 0u64;
    let mut total_ms = 0u64;
    let mut fidelity_sum = 0u128;
    let mut fidelity_count = 0u128;

    let mut artist_agg: BTreeMap<String, TopArtistStat> = BTreeMap::new();
    let mut track_agg: BTreeMap<String, TopTrackStat> = BTreeMap::new();
    let mut tier_agg: BTreeMap<&'static str, u64> = BTreeMap::new();

    for entry in history {
        total_plays = total_plays.saturating_add(1);
        total_ms = total_ms.saturating_add(entry.duration_played_ms);

        let Some(&track) = track_map.get(entry.track_id.as_str()) else {
            continue;
        };

        let (score, tier) = track.fidelity(false);
        fidelity_sum = fidelity_sum.saturating_add(score as u128);
        fidelity_count = fidelity_count.saturating_add(1);
        *tier_agg.entry(tier.badge()).or_insert(0) += 1;

        let artist_key = track.artist.trim().to_lowercase();
        let a_stat = artist_agg.entry(artist_key).or_insert_with(|| TopArtistStat {
            artist: track.artist.trim().to_string(),
            play_count: 0,
            total_ms: 0,
        });
        a_stat.play_count = a_stat.play_count.saturating_add(1);
        a_stat.total_ms = a_stat.total_ms.saturating_add(entry.duration_played_ms);

        let t_stat = track_agg
            .entry(track.id.clone())
            .or_insert_with(|| TopTrackStat {
                track_id: track.id.clone(),
                title: track.title.clone(),
                artist: track.artist.clone(),
                play_count: 0,
                total_ms: 0,
            });
        t_stat.play_count = t_stat.play_count.saturating_add(1);
        t_stat.total_ms = t_stat.total_ms.saturating_add(entry.duration_played_ms);
    }

    let avg_fidelity_score = fidelity_sum
        .saturating_add(fidelity_count / 2)
        .checked_div(fidelity_count)
        .map_or(0, |v| v.min(100) as u8);

    let mut top_artists: Vec<TopArtistStat> = artist_agg.into_values().collect();
    top_artists.sort_by(|a, b| {
        b.play_count
            .cmp(&a.play_count)
            .then_with(|| b.total_ms.cmp(&a.total_ms))
            .then_with(|| a.artist.cmp(&b.artist))
    });

    let mut top_tracks: Vec<TopTrackStat> = track_agg.into_values().collect();
    top_tracks.sort_by(|a, b| {
        b.play_count
            .cmp(&a.play_count)
            .then_with(|| b.total_ms.cmp(&a.total_ms))
            .then_with(|| a.track_id.cmp(&b.track_id))
    });

    let mut tier_breakdown: Vec<TierCount> = tier_agg
        .into_iter()
        .map(|(badge, plays)| TierCount { badge, plays })
        .collect();
    tier_breakdown.sort_by(|a, b| b.plays.cmp(&a.plays).then_with(|| a.badge.cmp(b.badge)));

    ListeningStats {
        total_plays,
        total_minutes: total_ms / 60_000,
        avg_fidelity_score,
        top_artists,
        top_tracks,
        tier_breakdown,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn sample_track(id: &str, artist: &str, codec: &str, sr: u32, bits: u8, br: u32) -> LibraryTrack {
        LibraryTrack {
            id: id.to_string(),
            title: format!("Track {id}"),
            artist: artist.to_string(),
            album: "Surf Waves".to_string(),
            duration_ms: 180_000,
            uri: format!("file:///music/{id}.flac"),
            codec: codec.to_string(),
            bitrate_kbps: br,
            sample_rate_hz: sr,
            bit_depth: bits,
            channels: 2,
            liked: false,
            play_count: 0,
            last_played_ms: 0,
        }
    }

    #[test]
    fn library_crud_and_stats_aggregate_case_insensitively() {
        let mut lib = Library::new();
        lib.add_track(sample_track("t1", "Daft Punk", "FLAC", 96_000, 24, 3200));
        lib.add_track(sample_track("t2", "daft punk", "OPUS", 48_000, 16, 256));
        lib.add_track(sample_track("t3", "Wave", "MP3", 44_100, 16, 128));

        lib.create_playlist("pl1", "Favorites", "Top tracks");
        lib.add_to_playlist("pl1", "t1").unwrap();
        assert!(lib.toggle_like("t1").unwrap());

        lib.record_play("t1", 1000, 180_000).unwrap();
        lib.record_play("t2", 2000, 120_000).unwrap();
        lib.record_play("t1", 3000, 180_000).unwrap();

        let stats = lib.listening_stats();
        assert_eq!(stats.total_plays, 3);
        assert_eq!(stats.total_minutes, 8);
        assert_eq!(stats.top_artists.len(), 1);
        assert_eq!(stats.top_artists[0].play_count, 3);
        assert_eq!(stats.top_tracks[0].track_id, "t1");
        assert!(stats.avg_fidelity_score >= 70);
        assert!(!stats.tier_breakdown.is_empty());
    }

    #[test]
    fn m3u_roundtrip_and_spotify_csv_rfc4180() {
        let tracks = vec![sample_track("t1", "Billie", "FLAC", 44_100, 16, 1000)];
        let exported = export_m3u("Hi-Res Favs", &tracks);
        let parsed = parse_m3u(&exported);
        assert_eq!(parsed.len(), 1);
        assert_eq!(parsed[0].artist, "Billie");
        assert_eq!(parsed[0].duration_ms, 180_000);
        assert_eq!(parsed[0].codec, "FLAC");

        let csv = "\u{feff}Track Name,Artist Name(s),Album Name,Duration (ms)\n\"Ocean, \"\"Eyes\"\"\",Billie Eilish,\"Don't Smile\",200000\n";
        let rows = parse_spotify_csv(csv).unwrap();
        assert_eq!(rows.len(), 1);
        assert_eq!(rows[0].title, "Ocean, \"Eyes\"");
        assert_eq!(rows[0].artist, "Billie Eilish");
        assert_eq!(rows[0].duration_ms, Some(200_000));
    }
}
