//! Pure-Rust InnerTube JSON request builders and response parsers.
//!
//! Supports `WEB_REMIX`, `ANDROID_VR`, `IOS`, and `TVHTML5_SIMPLY_EMBEDDED_PLAYER`
//! client contexts, extracting tracks, videos, albums, artists, playlists, search
//! suggestions, Home/Explore sections, Next/Radio queue items, and selecting the best
//! adaptive audio/video streams (bitrate, codec, sample rate, loudnessDb).

use std::fmt;

use crate::json::{escape_json_str, parse_json, JsonError, JsonValue};

/// Supported InnerTube client profiles.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum InnerTubeClientType {
    WebRemix,
    AndroidVr,
    Ios,
    TvHtml5SimplyEmbeddedPlayer,
}

impl InnerTubeClientType {
    pub fn client_name(self) -> &'static str {
        match self {
            Self::WebRemix => "WEB_REMIX",
            Self::AndroidVr => "ANDROID_VR",
            Self::Ios => "IOS",
            Self::TvHtml5SimplyEmbeddedPlayer => "TVHTML5_SIMPLY_EMBEDDED_PLAYER",
        }
    }

    pub fn client_version(self) -> &'static str {
        match self {
            Self::WebRemix => "1.20241120.01.00",
            Self::AndroidVr => "1.60.19",
            Self::Ios => "19.45.4",
            Self::TvHtml5SimplyEmbeddedPlayer => "2.0",
        }
    }

    pub fn parse_client_name(raw: &str) -> Option<Self> {
        match raw.trim().to_ascii_uppercase().as_str() {
            "WEB_REMIX" | "WEB" => Some(Self::WebRemix),
            "ANDROID_VR" | "VR" => Some(Self::AndroidVr),
            "IOS" => Some(Self::Ios),
            "TVHTML5_SIMPLY_EMBEDDED_PLAYER" | "TV" | "TV_EMBED" => {
                Some(Self::TvHtml5SimplyEmbeddedPlayer)
            }
            _ => None,
        }
    }

    fn extra_client_fields(self) -> &'static str {
        match self {
            Self::WebRemix => "",
            Self::AndroidVr => r#","deviceMake":"Oculus","deviceModel":"Quest 3","osName":"Android","osVersion":"12","androidSdkVersion":32"#,
            Self::Ios => r#","deviceMake":"Apple","deviceModel":"iPhone16,2","osName":"iPhone","osVersion":"18.0.0.22A3354""#,
            Self::TvHtml5SimplyEmbeddedPlayer => r#","thirdParty":{"embedUrl":"https://www.youtube.com/"}"#,
        }
    }
}

/// Errors produced when parsing InnerTube responses.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum InnerTubeError {
    InvalidJson(JsonError),
    EmptyResponse,
    UnexpectedSchema(&'static str),
}

impl fmt::Display for InnerTubeError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::InvalidJson(e) => write!(f, "invalid InnerTube JSON: {e}"),
            Self::EmptyResponse => write!(f, "empty InnerTube response"),
            Self::UnexpectedSchema(msg) => write!(f, "unexpected InnerTube schema: {msg}"),
        }
    }
}

impl std::error::Error for InnerTubeError {}

/// Kind of catalog item extracted from InnerTube.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum InnerTubeItemKind {
    Track,
    Video,
    Album,
    Artist,
    Playlist,
}

/// Normalized media item parsed from InnerTube search/home/next responses.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct InnerTubeItem {
    pub id: String,
    pub kind: InnerTubeItemKind,
    pub title: String,
    pub subtitle: String,
    pub artist: String,
    pub album: Option<String>,
    pub duration_ms: Option<u64>,
    pub thumbnail_url: Option<String>,
}

/// A shelf/section from InnerTube Home or Explore browse responses.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct InnerTubeHomeSection {
    pub title: String,
    pub items: Vec<InnerTubeItem>,
}

/// A single adaptive stream entry from `streamingData.adaptiveFormats`.
#[derive(Debug, Clone, PartialEq)]
pub struct InnerTubeAdaptiveFormat {
    pub itag: u32,
    pub url: String,
    pub mime_type: String,
    pub codec: String,
    pub is_audio: bool,
    pub is_video: bool,
    pub bitrate_bps: u64,
    pub average_bitrate_bps: u64,
    pub sample_rate_hz: Option<u32>,
    pub audio_channels: Option<u8>,
    pub width: Option<u32>,
    pub height: Option<u32>,
    pub fps: Option<u32>,
    pub loudness_db: Option<f64>,
    pub content_length: Option<u64>,
}

/// Selected best adaptive audio and video streams for a player response.
#[derive(Debug, Clone, PartialEq)]
pub struct InnerTubeStreamSelection {
    pub video_id: Option<String>,
    pub title: Option<String>,
    pub author: Option<String>,
    pub length_ms: Option<u64>,
    pub best_audio: Option<InnerTubeAdaptiveFormat>,
    pub best_video: Option<InnerTubeAdaptiveFormat>,
    pub all_formats: Vec<InnerTubeAdaptiveFormat>,
}

fn build_context_json(client: InnerTubeClientType) -> String {
    match client {
        InnerTubeClientType::TvHtml5SimplyEmbeddedPlayer => format!(
            r#"{{"client":{{"clientName":{},"clientVersion":{},"hl":"en","gl":"US"}},"thirdParty":{{"embedUrl":"https://www.youtube.com/"}}}}"#,
            escape_json_str(client.client_name()),
            escape_json_str(client.client_version()),
        ),
        _ => format!(
            r#"{{"client":{{"clientName":{},"clientVersion":{},"hl":"en","gl":"US"{}}}}}"#,
            escape_json_str(client.client_name()),
            escape_json_str(client.client_version()),
            client.extra_client_fields(),
        ),
    }
}

/// Builds a JSON payload for `/youtubei/v1/search`.
pub fn build_search_request(
    client: InnerTubeClientType,
    query: &str,
    params: Option<&str>,
) -> String {
    let params_part = params
        .map(|p| format!(r#","params":{}"#, escape_json_str(p)))
        .unwrap_or_default();
    format!(
        r#"{{"context":{},"query":{}{}}}"#,
        build_context_json(client),
        escape_json_str(query),
        params_part
    )
}

/// Builds a JSON payload for `/youtubei/v1/music/get_search_suggestions`.
pub fn build_suggestions_request(client: InnerTubeClientType, input: &str) -> String {
    format!(
        r#"{{"context":{},"input":{}}}"#,
        build_context_json(client),
        escape_json_str(input)
    )
}

/// Builds a JSON payload for `/youtubei/v1/browse` (e.g. `"FEmusic_home"`, `"FEmusic_explore"`).
pub fn build_browse_request(client: InnerTubeClientType, browse_id: &str) -> String {
    format!(
        r#"{{"context":{},"browseId":{}}}"#,
        build_context_json(client),
        escape_json_str(browse_id)
    )
}

/// Builds a JSON payload for `/youtubei/v1/player`.
pub fn build_player_request(client: InnerTubeClientType, video_id: &str) -> String {
    format!(
        r#"{{"context":{},"videoId":{},"contentCheckOk":true,"racyCheckOk":true}}"#,
        build_context_json(client),
        escape_json_str(video_id)
    )
}

/// Builds a JSON payload for `/youtubei/v1/next` (Up Next / Radio queue).
pub fn build_next_request(
    client: InnerTubeClientType,
    video_id: &str,
    playlist_id: Option<&str>,
) -> String {
    let pl_part = playlist_id
        .map(|p| format!(r#","playlistId":{}"#, escape_json_str(p)))
        .unwrap_or_default();
    format!(
        r#"{{"context":{},"videoId":{}{},"isAudioOnly":true}}"#,
        build_context_json(client),
        escape_json_str(video_id),
        pl_part
    )
}

/// Extracts search suggestion strings from `/music/get_search_suggestions` JSON.
pub fn parse_search_suggestions(raw_json: &str) -> Result<Vec<String>, InnerTubeError> {
    if raw_json.trim().is_empty() {
        return Err(InnerTubeError::EmptyResponse);
    }
    let root = parse_json(raw_json).map_err(InnerTubeError::InvalidJson)?;
    let mut out = Vec::new();

    if let Some(contents) = root.get("contents").and_then(JsonValue::as_array) {
        for section in contents {
            let Some(items) = section
                .get_path(&["searchSuggestionsSectionRenderer", "contents"])
                .and_then(JsonValue::as_array)
            else {
                continue;
            };
            for item in items {
                let text = item
                    .get_path(&["searchSuggestionRenderer", "navigationEndpoint", "searchEndpoint", "query"])
                    .and_then(JsonValue::as_str)
                    .map(str::to_string)
                    .or_else(|| {
                        item.get_path(&["searchSuggestionRenderer", "suggestion"])
                            .and_then(extract_runs_text)
                    });
                if let Some(t) = text {
                    let trimmed = t.trim();
                    if !trimmed.is_empty() && !out.iter().any(|existing| existing == trimmed) {
                        out.push(trimmed.to_string());
                    }
                }
            }
        }
    }

    Ok(out)
}

/// Parses tracks, videos, albums, artists, and playlists from an InnerTube search response.
pub fn parse_search_response(raw_json: &str) -> Result<Vec<InnerTubeItem>, InnerTubeError> {
    if raw_json.trim().is_empty() {
        return Err(InnerTubeError::EmptyResponse);
    }
    let root = parse_json(raw_json).map_err(InnerTubeError::InvalidJson)?;
    let mut items = Vec::new();
    collect_renderers(&root, &mut items);
    Ok(items)
}

/// Parses titled shelf sections from InnerTube Home / Explore responses.
pub fn parse_home_sections(raw_json: &str) -> Result<Vec<InnerTubeHomeSection>, InnerTubeError> {
    if raw_json.trim().is_empty() {
        return Err(InnerTubeError::EmptyResponse);
    }
    let root = parse_json(raw_json).map_err(InnerTubeError::InvalidJson)?;
    let mut sections = Vec::new();
    collect_shelves(&root, &mut sections);
    Ok(sections)
}

/// Parses Up Next / Radio queue items from `/next` response JSON.
pub fn parse_next_queue(raw_json: &str) -> Result<Vec<InnerTubeItem>, InnerTubeError> {
    if raw_json.trim().is_empty() {
        return Err(InnerTubeError::EmptyResponse);
    }
    let root = parse_json(raw_json).map_err(InnerTubeError::InvalidJson)?;
    let mut items = Vec::new();
    collect_playlist_panel_items(&root, &mut items);
    if items.is_empty() {
        collect_renderers(&root, &mut items);
    }
    Ok(items)
}

/// Parses `/player` `streamingData.adaptiveFormats` and selects the best audio & video streams.
pub fn select_best_streams(
    raw_json: &str,
    prefer_high_bitrate: bool,
    max_video_height: Option<u32>,
) -> Result<InnerTubeStreamSelection, InnerTubeError> {
    if raw_json.trim().is_empty() {
        return Err(InnerTubeError::EmptyResponse);
    }
    let root = parse_json(raw_json).map_err(InnerTubeError::InvalidJson)?;

    let video_details = root.get("videoDetails");
    let video_id = video_details
        .and_then(|v| v.get("videoId"))
        .and_then(JsonValue::as_str)
        .map(str::to_string);
    let title = video_details
        .and_then(|v| v.get("title"))
        .and_then(JsonValue::as_str)
        .map(str::to_string);
    let author = video_details
        .and_then(|v| v.get("author"))
        .and_then(JsonValue::as_str)
        .map(str::to_string);
    let length_ms = video_details
        .and_then(|v| v.get("lengthSeconds"))
        .and_then(JsonValue::as_u64)
        .map(|s| s.saturating_mul(1000));

    let formats_arr = root
        .get_path(&["streamingData", "adaptiveFormats"])
        .and_then(JsonValue::as_array)
        .ok_or(InnerTubeError::UnexpectedSchema("missing streamingData.adaptiveFormats"))?;

    let mut all_formats = Vec::new();
    for entry in formats_arr {
        let Some(url) = entry.get("url").and_then(JsonValue::as_str) else {
            continue;
        };
        if url.trim().is_empty() {
            continue;
        }
        let mime_type = entry
            .get("mimeType")
            .and_then(JsonValue::as_str)
            .unwrap_or("")
            .to_string();
        let lower_mime = mime_type.to_ascii_lowercase();
        let is_audio = lower_mime.starts_with("audio/");
        let is_video = lower_mime.starts_with("video/");
        let codec = extract_codec_from_mime(&mime_type);
        let bitrate_bps = entry.get("bitrate").and_then(JsonValue::as_u64).unwrap_or(0);
        let average_bitrate_bps = entry
            .get("averageBitrate")
            .and_then(JsonValue::as_u64)
            .unwrap_or(bitrate_bps);
        let sample_rate_hz = entry
            .get("audioSampleRate")
            .and_then(JsonValue::as_u64)
            .and_then(|v| u32::try_from(v).ok());
        let audio_channels = entry
            .get("audioChannels")
            .and_then(JsonValue::as_u64)
            .and_then(|v| u8::try_from(v).ok());
        let width = entry
            .get("width")
            .and_then(JsonValue::as_u64)
            .and_then(|v| u32::try_from(v).ok());
        let height = entry
            .get("height")
            .and_then(JsonValue::as_u64)
            .and_then(|v| u32::try_from(v).ok());
        let fps = entry
            .get("fps")
            .and_then(JsonValue::as_u64)
            .and_then(|v| u32::try_from(v).ok());
        let loudness_db = entry
            .get("loudnessDb")
            .and_then(JsonValue::as_f64)
            .filter(|v| v.is_finite());
        let content_length = entry.get("contentLength").and_then(JsonValue::as_u64);
        let itag = entry
            .get("itag")
            .and_then(JsonValue::as_u64)
            .and_then(|v| u32::try_from(v).ok())
            .unwrap_or(0);

        all_formats.push(InnerTubeAdaptiveFormat {
            itag,
            url: url.to_string(),
            mime_type,
            codec,
            is_audio,
            is_video,
            bitrate_bps,
            average_bitrate_bps,
            sample_rate_hz,
            audio_channels,
            width,
            height,
            fps,
            loudness_db,
            content_length,
        });
    }

    let best_audio = all_formats
        .iter()
        .filter(|f| f.is_audio)
        .max_by_key(|f| {
            let codec_bonus = match f.codec.to_ascii_lowercase().as_str() {
                c if c.contains("flac") => 400_000,
                c if c.contains("opus") => 25_000,
                c if c.contains("mp4a") || c.contains("aac") => 15_000,
                _ => 0,
            };
            let sr_bonus = f.sample_rate_hz.unwrap_or(0) as u64;
            let eff_bitrate = if prefer_high_bitrate {
                f.average_bitrate_bps
            } else {
                // Favor moderate efficient bitrate when bandwidth-constrained.
                160_000_u64.saturating_sub(f.average_bitrate_bps.abs_diff(128_000))
            };
            (eff_bitrate.saturating_add(codec_bonus), sr_bonus, f.itag)
        })
        .cloned();

    let best_video = all_formats
        .iter()
        .filter(|f| f.is_video)
        .filter(|f| match (max_video_height, f.height) {
            (Some(max_h), Some(h)) => h <= max_h,
            _ => true,
        })
        .max_by_key(|f| (f.height.unwrap_or(0), f.fps.unwrap_or(0), f.bitrate_bps, f.itag))
        .cloned();

    Ok(InnerTubeStreamSelection {
        video_id,
        title,
        author,
        length_ms,
        best_audio,
        best_video,
        all_formats,
    })
}

fn extract_codec_from_mime(mime: &str) -> String {
    let lower = mime.to_ascii_lowercase();
    if let Some(pos) = lower.find("codecs=") {
        let rest = &mime[pos + 7..];
        let trimmed = rest.trim_start_matches(['"', '\'']);
        let end = trimmed
            .find(['"', '\'', ';', ','])
            .unwrap_or(trimmed.len());
        let val = trimmed[..end].trim();
        if !val.is_empty() {
            return val.to_string();
        }
    }
    if lower.contains("webm") {
        "opus".to_string()
    } else if lower.contains("mp4") {
        "mp4a".to_string()
    } else {
        "unknown".to_string()
    }
}

fn extract_runs_text(val: &JsonValue) -> Option<String> {
    if let Some(simple) = val.get("simpleText").and_then(JsonValue::as_str) {
        let s = simple.trim();
        if !s.is_empty() {
            return Some(s.to_string());
        }
    }
    let runs = val.get("runs")?.as_array()?;
    let mut out = String::new();
    for r in runs {
        if let Some(t) = r.get("text").and_then(JsonValue::as_str) {
            out.push_str(t);
        }
    }
    let trimmed = out.trim();
    if trimmed.is_empty() {
        None
    } else {
        Some(trimmed.to_string())
    }
}

fn extract_thumbnail_url(val: &JsonValue) -> Option<String> {
    let thumbs = val
        .get_path(&["thumbnail", "musicThumbnailRenderer", "thumbnail", "thumbnails"])
        .or_else(|| val.get_path(&["thumbnail", "thumbnails"]))
        .and_then(JsonValue::as_array)?;
    thumbs
        .last()
        .and_then(|t| t.get("url"))
        .and_then(JsonValue::as_str)
        .map(str::to_string)
}

fn parse_duration_text(raw: &str) -> Option<u64> {
    let s = raw.trim();
    if !s.contains(':') {
        return None;
    }
    let parts: Vec<&str> = s.split(':').collect();
    match parts.as_slice() {
        [mm, ss] => {
            let m: u64 = mm.trim().parse().ok()?;
            let sec: u64 = ss.trim().parse().ok()?;
            Some((m.checked_mul(60)?.checked_add(sec)?).checked_mul(1000)?)
        }
        [hh, mm, ss] => {
            let h: u64 = hh.trim().parse().ok()?;
            let m: u64 = mm.trim().parse().ok()?;
            let sec: u64 = ss.trim().parse().ok()?;
            Some((h.checked_mul(3600)?.checked_add(m.checked_mul(60)?)?.checked_add(sec)?).checked_mul(1000)?)
        }
        _ => None,
    }
}

fn parse_list_item(obj: &JsonValue) -> Option<InnerTubeItem> {
    let video_id = obj
        .get_path(&["playlistItemData", "videoId"])
        .or_else(|| obj.get_path(&["overlay", "musicItemThumbnailOverlayRenderer", "content", "musicPlayButtonRenderer", "playNavigationEndpoint", "watchEndpoint", "videoId"]))
        .and_then(JsonValue::as_str);

    let browse_id = obj
        .get_path(&["navigationEndpoint", "browseEndpoint", "browseId"])
        .and_then(JsonValue::as_str);

    let id = video_id.or(browse_id)?.to_string();
    let flex_cols = obj.get("flexColumns").and_then(JsonValue::as_array)?;
    let title = flex_cols
        .first()
        .and_then(|c| c.get_path(&["musicResponsiveListItemFlexColumnRenderer", "text"]))
        .and_then(extract_runs_text)?;

    let subtitle = flex_cols
        .get(1)
        .and_then(|c| c.get_path(&["musicResponsiveListItemFlexColumnRenderer", "text"]))
        .and_then(extract_runs_text)
        .unwrap_or_default();

    let parts: Vec<&str> = subtitle.split('•').map(str::trim).collect();
    let lower_sub = subtitle.to_ascii_lowercase();
    let kind = if browse_id.is_some() && video_id.is_none() {
        if id.starts_with("UC") || lower_sub.starts_with("artist") {
            InnerTubeItemKind::Artist
        } else if id.starts_with("MPREb_") || lower_sub.starts_with("album") || lower_sub.starts_with("single") || lower_sub.starts_with("ep") {
            InnerTubeItemKind::Album
        } else {
            InnerTubeItemKind::Playlist
        }
    } else if lower_sub.starts_with("video") {
        InnerTubeItemKind::Video
    } else {
        InnerTubeItemKind::Track
    };

    let duration_ms = parts.iter().rev().find_map(|p| parse_duration_text(p));
    let artist = parts
        .iter()
        .find(|p| {
            let l = p.to_ascii_lowercase();
            !l.is_empty()
                && !matches!(l.as_str(), "song" | "video" | "album" | "single" | "ep" | "playlist" | "artist")
                && parse_duration_text(p).is_none()
        })
        .map(|s| (*s).to_string())
        .unwrap_or_else(|| "Unknown Artist".to_string());
    let album = parts.get(2).and_then(|p| {
        if parse_duration_text(p).is_none() && !p.is_empty() {
            Some((*p).to_string())
        } else {
            None
        }
    });

    Some(InnerTubeItem {
        id,
        kind,
        title,
        subtitle,
        artist,
        album,
        duration_ms,
        thumbnail_url: extract_thumbnail_url(obj),
    })
}

fn parse_two_row_item(obj: &JsonValue) -> Option<InnerTubeItem> {
    let title = obj.get("title").and_then(extract_runs_text)?;
    let subtitle = obj.get("subtitle").and_then(extract_runs_text).unwrap_or_default();
    let watch_id = obj
        .get_path(&["navigationEndpoint", "watchEndpoint", "videoId"])
        .and_then(JsonValue::as_str);
    let browse_id = obj
        .get_path(&["navigationEndpoint", "browseEndpoint", "browseId"])
        .and_then(JsonValue::as_str);
    let id = watch_id.or(browse_id)?.to_string();

    let kind = if watch_id.is_some() {
        InnerTubeItemKind::Track
    } else if id.starts_with("UC") {
        InnerTubeItemKind::Artist
    } else if id.starts_with("MPREb_") {
        InnerTubeItemKind::Album
    } else {
        InnerTubeItemKind::Playlist
    };

    let artist = subtitle
        .split('•')
        .next()
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .unwrap_or("Surf")
        .to_string();

    Some(InnerTubeItem {
        id,
        kind,
        title,
        subtitle,
        artist,
        album: None,
        duration_ms: None,
        thumbnail_url: extract_thumbnail_url(obj),
    })
}

fn collect_renderers(val: &JsonValue, out: &mut Vec<InnerTubeItem>) {
    match val {
        JsonValue::Object(entries) => {
            for (k, v) in entries {
                if k == "musicResponsiveListItemRenderer" {
                    if let Some(item) = parse_list_item(v) {
                        out.push(item);
                    }
                } else if k == "musicTwoRowItemRenderer" {
                    if let Some(item) = parse_two_row_item(v) {
                        out.push(item);
                    }
                } else {
                    collect_renderers(v, out);
                }
            }
        }
        JsonValue::Array(arr) => {
            for item in arr {
                collect_renderers(item, out);
            }
        }
        _ => {}
    }
}

fn collect_shelves(val: &JsonValue, sections: &mut Vec<InnerTubeHomeSection>) {
    match val {
        JsonValue::Object(entries) => {
            for (k, v) in entries {
                if k == "musicCarouselShelfRenderer" || k == "musicShelfRenderer" {
                    let title = v
                        .get_path(&["header", "musicCarouselShelfBasicHeaderRenderer", "title"])
                        .or_else(|| v.get("title"))
                        .and_then(extract_runs_text)
                        .unwrap_or_else(|| "Recommended".to_string());
                    let mut items = Vec::new();
                    if let Some(contents) = v.get("contents") {
                        collect_renderers(contents, &mut items);
                    }
                    if !items.is_empty() {
                        sections.push(InnerTubeHomeSection { title, items });
                    }
                } else {
                    collect_shelves(v, sections);
                }
            }
        }
        JsonValue::Array(arr) => {
            for item in arr {
                collect_shelves(item, sections);
            }
        }
        _ => {}
    }
}

fn collect_playlist_panel_items(val: &JsonValue, out: &mut Vec<InnerTubeItem>) {
    match val {
        JsonValue::Object(entries) => {
            for (k, v) in entries {
                if k == "playlistPanelVideoRenderer" {
                    let Some(id) = v.get("videoId").and_then(JsonValue::as_str) else {
                        continue;
                    };
                    let Some(title) = v.get("title").and_then(extract_runs_text) else {
                        continue;
                    };
                    let subtitle = v
                        .get("shortBylineText")
                        .or_else(|| v.get("longBylineText"))
                        .and_then(extract_runs_text)
                        .unwrap_or_default();
                    let duration_ms = v
                        .get("lengthText")
                        .and_then(extract_runs_text)
                        .and_then(|s| parse_duration_text(&s));
                    out.push(InnerTubeItem {
                        id: id.to_string(),
                        kind: InnerTubeItemKind::Track,
                        title,
                        subtitle: subtitle.clone(),
                        artist: if subtitle.is_empty() {
                            "Unknown Artist".to_string()
                        } else {
                            subtitle
                        },
                        album: None,
                        duration_ms,
                        thumbnail_url: extract_thumbnail_url(v),
                    });
                } else {
                    collect_playlist_panel_items(v, out);
                }
            }
        }
        JsonValue::Array(arr) => {
            for item in arr {
                collect_playlist_panel_items(item, out);
            }
        }
        _ => {}
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn builds_requests_for_all_four_clients() {
        for client in [
            InnerTubeClientType::WebRemix,
            InnerTubeClientType::AndroidVr,
            InnerTubeClientType::Ios,
            InnerTubeClientType::TvHtml5SimplyEmbeddedPlayer,
        ] {
            let body = build_player_request(client, "dQw4w9WgXcQ");
            let parsed = parse_json(&body).unwrap();
            assert_eq!(
                parsed
                    .get_path(&["context", "client", "clientName"])
                    .and_then(JsonValue::as_str),
                Some(client.client_name())
            );
            assert_eq!(
                parsed.get("videoId").and_then(JsonValue::as_str),
                Some("dQw4w9WgXcQ")
            );
        }
        let s = build_search_request(InnerTubeClientType::WebRemix, "ocean eyes", Some("EgWKAQIIAWoMEA4QChADEAQQCRAF"));
        assert!(parse_json(&s).is_ok());
        let n = build_next_request(InnerTubeClientType::AndroidVr, "abc", Some("RDAMVMabc"));
        assert!(parse_json(&n).is_ok());
    }

    #[test]
    fn parses_suggestions_search_home_and_next() {
        let sug = r#"{"contents":[{"searchSuggestionsSectionRenderer":{"contents":[{"searchSuggestionRenderer":{"suggestion":{"runs":[{"text":"ocean eyes"}]},"navigationEndpoint":{"searchEndpoint":{"query":"ocean eyes"}}}}]}}]}"#;
        assert_eq!(parse_search_suggestions(sug).unwrap(), vec!["ocean eyes"]);

        let home = r#"{"contents":{"sectionListRenderer":{"contents":[{"musicCarouselShelfRenderer":{"header":{"musicCarouselShelfBasicHeaderRenderer":{"title":{"runs":[{"text":"Quick Picks"}]}}},"contents":[{"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"vid1"},"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Sunset"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song • Wave • Album X • 3:42"}]}}}]}}]}}]}}}"#;
        let sections = parse_home_sections(home).unwrap();
        assert_eq!(sections.len(), 1);
        assert_eq!(sections[0].title, "Quick Picks");
        assert_eq!(sections[0].items[0].id, "vid1");
        assert_eq!(sections[0].items[0].duration_ms, Some(222_000));

        let next = r#"{"contents":{"playlistPanelRenderer":{"contents":[{"playlistPanelVideoRenderer":{"videoId":"q1","title":{"runs":[{"text":"Next Song"}]},"shortBylineText":{"runs":[{"text":"DJ Surf"}]},"lengthText":{"runs":[{"text":"2:15"}]}}}]}}}"#;
        let queue = parse_next_queue(next).unwrap();
        assert_eq!(queue.len(), 1);
        assert_eq!(queue[0].id, "q1");
        assert_eq!(queue[0].duration_ms, Some(135_000));
    }

    #[test]
    fn selects_best_audio_and_video_streams() {
        let player_json = r#"{
            "videoDetails": {"videoId":"vid99","title":"Hi-Res Wave","author":"Surf","lengthSeconds":"210"},
            "streamingData": {
                "adaptiveFormats": [
                    {"itag":140,"url":"https://example.com/aac128","mimeType":"audio/mp4; codecs=\"mp4a.40.2\"","bitrate":129000,"averageBitrate":128000,"audioSampleRate":"44100","audioChannels":2,"loudnessDb":-1.5},
                    {"itag":251,"url":"https://example.com/opus160","mimeType":"audio/webm; codecs=\"opus\"","bitrate":165000,"averageBitrate":158000,"audioSampleRate":"48000","audioChannels":2,"loudnessDb":-2.1},
                    {"itag":248,"url":"https://example.com/vp9_1080","mimeType":"video/webm; codecs=\"vp9\"","bitrate":2400000,"width":1920,"height":1080,"fps":30},
                    {"itag":313,"url":"https://example.com/vp9_4k","mimeType":"video/webm; codecs=\"vp9\"","bitrate":12000000,"width":3840,"height":2160,"fps":60}
                ]
            }
        }"#;
        let sel = select_best_streams(player_json, true, Some(1080)).unwrap();
        assert_eq!(sel.best_audio.as_ref().map(|a| a.itag), Some(251));
        assert_eq!(sel.best_audio.as_ref().and_then(|a| a.loudness_db), Some(-2.1));
        assert_eq!(sel.best_video.as_ref().map(|v| v.itag), Some(248));

        let sel_4k = select_best_streams(player_json, true, Some(2160)).unwrap();
        assert_eq!(sel_4k.best_video.as_ref().map(|v| v.itag), Some(313));
    }
}
