//! Surf settings & backup JSON validator and sanitizer.
//!
//! Mirrors the exact bounds and safety rules of `SettingsRepository.kt`:
//! - Rejects payloads exceeding [`MAX_BACKUP_JSON_BYTES`] (256 KB).
//! - Rejects malformed JSON or non-object root values.
//! - Sanitizes non-finite (`NaN`/`Inf`) and out-of-range numeric fields,
//!   recording human-readable warnings for every clamped/recovered field.

use std::fmt;

use crate::json::{escape_json_str, parse_json, JsonError, JsonValue};

/// Maximum permitted backup JSON size in bytes (matching `SettingsRepository.kt`).
pub const MAX_BACKUP_JSON_BYTES: usize = 256_000;

/// Errors returned when validating a Surf backup JSON payload.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum BackupError {
    TooLarge { bytes: usize, max: usize },
    Empty,
    InvalidJson(JsonError),
    RootNotObject,
}

impl fmt::Display for BackupError {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        match self {
            Self::TooLarge { bytes, max } => {
                write!(f, "backup JSON exceeds max size ({bytes} > {max} bytes)")
            }
            Self::Empty => write!(f, "backup JSON is empty"),
            Self::InvalidJson(e) => write!(f, "invalid backup JSON: {e}"),
            Self::RootNotObject => write!(f, "backup JSON root must be an object"),
        }
    }
}

impl std::error::Error for BackupError {}

/// Validated and clamped Surf equalizer settings.
#[derive(Debug, Clone, PartialEq)]
pub struct SanitizedEqualizerSettings {
    pub enabled: bool,
    pub preset_name: String,
    pub preamp_db: f32,
    pub bass_boost_strength: f32,
    pub virtualizer_strength: f32,
    pub balance: f32,
    pub band_gains_db: Vec<f32>,
}

impl Default for SanitizedEqualizerSettings {
    fn default() -> Self {
        Self {
            enabled: false,
            preset_name: "Flat".to_string(),
            preamp_db: 0.0,
            bass_boost_strength: 0.0,
            virtualizer_strength: 0.0,
            balance: 0.0,
            band_gains_db: vec![0.0; 10],
        }
    }
}

/// Validated and clamped Surf application settings backup.
#[derive(Debug, Clone, PartialEq)]
pub struct SanitizedBackupSettings {
    pub theme_mode: String,
    pub skin_type: String,
    pub lyrics_style: String,
    pub visualizer_style: String,
    pub crossfade_seconds: f32,
    pub replay_gain_preamp_db: f32,
    pub cache_size_mb: u32,
    pub sponsor_block_enabled: bool,
    pub equalizer: SanitizedEqualizerSettings,
    pub warnings: Vec<String>,
}

impl Default for SanitizedBackupSettings {
    fn default() -> Self {
        Self {
            theme_mode: "DARK".to_string(),
            skin_type: "LIQUID_GLASS".to_string(),
            lyrics_style: "APPLE_GLOW".to_string(),
            visualizer_style: "BARS".to_string(),
            crossfade_seconds: 0.0,
            replay_gain_preamp_db: 0.0,
            cache_size_mb: 512,
            sponsor_block_enabled: true,
            equalizer: SanitizedEqualizerSettings::default(),
            warnings: Vec::new(),
        }
    }
}

fn sanitize_f32(
    field: &str,
    val: Option<&JsonValue>,
    min: f32,
    max: f32,
    fallback: f32,
    warnings: &mut Vec<String>,
) -> f32 {
    let Some(v) = val else {
        return fallback;
    };
    match v {
        JsonValue::Number(n) => {
            if !n.is_finite() {
                warnings.push(format!("{field}: non-finite number replaced with {fallback}"));
                return fallback;
            }
            let f = *n as f32;
            if !f.is_finite() {
                warnings.push(format!("{field}: overflow float replaced with {fallback}"));
                return fallback;
            }
            let clamped = f.clamp(min, max);
            if (clamped - f).abs() > f32::EPSILON {
                warnings.push(format!(
                    "{field}: clamped {f} to range [{min}, {max}] -> {clamped}"
                ));
            }
            clamped
        }
        JsonValue::String(s) => {
            let trimmed = s.trim();
            if let Ok(parsed) = trimmed.parse::<f32>() {
                if !parsed.is_finite() {
                    warnings.push(format!(
                        "{field}: non-finite string '{trimmed}' replaced with {fallback}"
                    ));
                    return fallback;
                }
                let clamped = parsed.clamp(min, max);
                if (clamped - parsed).abs() > f32::EPSILON {
                    warnings.push(format!(
                        "{field}: clamped {parsed} to range [{min}, {max}] -> {clamped}"
                    ));
                }
                clamped
            } else {
                warnings.push(format!(
                    "{field}: invalid numeric string '{trimmed}' replaced with {fallback}"
                ));
                fallback
            }
        }
        _ => {
            warnings.push(format!("{field}: unexpected type replaced with {fallback}"));
            fallback
        }
    }
}

fn sanitize_cache_mb(val: Option<&JsonValue>, warnings: &mut Vec<String>) -> u32 {
    let Some(v) = val else {
        return 512;
    };
    match v.as_f64() {
        Some(n) if n.is_finite() => {
            let clamped = n.round().clamp(64.0, 4096.0) as u32;
            if (n - clamped as f64).abs() > 0.5 {
                warnings.push(format!(
                    "cacheSizeMb: clamped {n} to range [64, 4096] -> {clamped}"
                ));
            }
            clamped
        }
        _ => {
            warnings.push("cacheSizeMb: invalid value replaced with 512".to_string());
            512
        }
    }
}

/// Validates and sanitizes a raw Surf backup JSON payload.
pub fn validate_and_sanitize_backup(raw_json: &str) -> Result<SanitizedBackupSettings, BackupError> {
    if raw_json.len() > MAX_BACKUP_JSON_BYTES {
        return Err(BackupError::TooLarge {
            bytes: raw_json.len(),
            max: MAX_BACKUP_JSON_BYTES,
        });
    }
    if raw_json.trim().is_empty() {
        return Err(BackupError::Empty);
    }

    let root = parse_json(raw_json).map_err(BackupError::InvalidJson)?;
    if root.as_object().is_none() {
        return Err(BackupError::RootNotObject);
    }

    let mut warnings = Vec::new();
    let mut out = SanitizedBackupSettings::default();

    if let Some(s) = root.get("themeMode").and_then(JsonValue::as_str) {
        out.theme_mode = s.to_string();
    }
    if let Some(s) = root.get("skinType").and_then(JsonValue::as_str) {
        out.skin_type = s.to_string();
    }
    if let Some(s) = root.get("lyricsStyle").and_then(JsonValue::as_str) {
        out.lyrics_style = s.to_string();
    }
    if let Some(s) = root.get("visualizerStyle").and_then(JsonValue::as_str) {
        out.visualizer_style = s.to_string();
    }
    if let Some(b) = root.get("sponsorBlockEnabled").and_then(JsonValue::as_bool) {
        out.sponsor_block_enabled = b;
    }

    out.crossfade_seconds = sanitize_f32(
        "crossfadeSeconds",
        root.get("crossfadeSeconds"),
        0.0,
        12.0,
        0.0,
        &mut warnings,
    );
    out.replay_gain_preamp_db = sanitize_f32(
        "replayGainPreampDb",
        root.get("replayGainPreampDb"),
        -12.0,
        12.0,
        0.0,
        &mut warnings,
    );
    out.cache_size_mb = sanitize_cache_mb(root.get("cacheSizeMb"), &mut warnings);

    if let Some(eq_val) = root.get("equalizer") {
        if let Some(b) = eq_val.get("enabled").and_then(JsonValue::as_bool) {
            out.equalizer.enabled = b;
        }
        if let Some(s) = eq_val.get("presetName").and_then(JsonValue::as_str) {
            out.equalizer.preset_name = s.to_string();
        }
        out.equalizer.preamp_db = sanitize_f32(
            "equalizer.preampDb",
            eq_val.get("preampDb"),
            -12.0,
            12.0,
            0.0,
            &mut warnings,
        );
        out.equalizer.bass_boost_strength = sanitize_f32(
            "equalizer.bassBoostStrength",
            eq_val.get("bassBoostStrength"),
            0.0,
            1.0,
            0.0,
            &mut warnings,
        );
        out.equalizer.virtualizer_strength = sanitize_f32(
            "equalizer.virtualizerStrength",
            eq_val.get("virtualizerStrength"),
            0.0,
            1.0,
            0.0,
            &mut warnings,
        );
        out.equalizer.balance = sanitize_f32(
            "equalizer.balance",
            eq_val.get("balance"),
            -1.0,
            1.0,
            0.0,
            &mut warnings,
        );
        if let Some(bands) = eq_val.get("bands").and_then(JsonValue::as_array) {
            out.equalizer.band_gains_db = bands
                .iter()
                .enumerate()
                .map(|(idx, band)| {
                    let gain_val = band.get("gainDb").or(Some(band));
                    sanitize_f32(
                        &format!("equalizer.bands[{idx}].gainDb"),
                        gain_val,
                        -12.0,
                        12.0,
                        0.0,
                        &mut warnings,
                    )
                })
                .collect();
        }
    }

    out.warnings = warnings;
    Ok(out)
}

/// Serializes sanitized settings back to canonical Surf backup JSON.
pub fn serialize_backup_json(s: &SanitizedBackupSettings) -> String {
    let bands_json = s
        .equalizer
        .band_gains_db
        .iter()
        .enumerate()
        .map(|(i, g)| format!("{{\"index\":{i},\"gainDb\":{g:.2}}}"))
        .collect::<Vec<_>>()
        .join(",");

    format!(
        concat!(
            "{{\n",
            "  \"themeMode\": {},\n",
            "  \"skinType\": {},\n",
            "  \"lyricsStyle\": {},\n",
            "  \"visualizerStyle\": {},\n",
            "  \"crossfadeSeconds\": {:.2},\n",
            "  \"replayGainPreampDb\": {:.2},\n",
            "  \"cacheSizeMb\": {},\n",
            "  \"sponsorBlockEnabled\": {},\n",
            "  \"equalizer\": {{\n",
            "    \"enabled\": {},\n",
            "    \"presetName\": {},\n",
            "    \"preampDb\": {:.2},\n",
            "    \"bassBoostStrength\": {:.2},\n",
            "    \"virtualizerStrength\": {:.2},\n",
            "    \"balance\": {:.2},\n",
            "    \"bands\": [{}]\n",
            "  }}\n",
            "}}"
        ),
        escape_json_str(&s.theme_mode),
        escape_json_str(&s.skin_type),
        escape_json_str(&s.lyrics_style),
        escape_json_str(&s.visualizer_style),
        s.crossfade_seconds,
        s.replay_gain_preamp_db,
        s.cache_size_mb,
        s.sponsor_block_enabled,
        s.equalizer.enabled,
        escape_json_str(&s.equalizer.preset_name),
        s.equalizer.preamp_db,
        s.equalizer.bass_boost_strength,
        s.equalizer.virtualizer_strength,
        s.equalizer.balance,
        bands_json
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sanitizes_out_of_range_and_non_finite_values() {
        let raw = r#"{
            "themeMode": "OLED",
            "crossfadeSeconds": 99.0,
            "replayGainPreampDb": "NaN",
            "cacheSizeMb": 16,
            "sponsorBlockEnabled": false,
            "equalizer": {
                "enabled": true,
                "presetName": "Bass Boost",
                "preampDb": -42,
                "bassBoostStrength": 5.0,
                "virtualizerStrength": -0.5,
                "balance": 2.0,
                "bands": [{"gainDb": 20.0}, {"gainDb": "inf"}, {"gainDb": -15.0}]
            }
        }"#;
        let sanitized = validate_and_sanitize_backup(raw).unwrap();
        assert_eq!(sanitized.theme_mode, "OLED");
        assert_eq!(sanitized.crossfade_seconds, 12.0);
        assert_eq!(sanitized.replay_gain_preamp_db, 0.0);
        assert_eq!(sanitized.cache_size_mb, 64);
        assert!(!sanitized.sponsor_block_enabled);
        assert_eq!(sanitized.equalizer.preamp_db, -12.0);
        assert_eq!(sanitized.equalizer.bass_boost_strength, 1.0);
        assert_eq!(sanitized.equalizer.virtualizer_strength, 0.0);
        assert_eq!(sanitized.equalizer.balance, 1.0);
        assert_eq!(sanitized.equalizer.band_gains_db, vec![12.0, 0.0, -12.0]);
        assert!(!sanitized.warnings.is_empty());

        let roundtrip = serialize_backup_json(&sanitized);
        let parsed_again = validate_and_sanitize_backup(&roundtrip).unwrap();
        assert!(parsed_again.warnings.is_empty());
    }

    #[test]
    fn rejects_oversized_empty_and_non_object_backups() {
        assert_eq!(validate_and_sanitize_backup("  "), Err(BackupError::Empty));
        assert_eq!(validate_and_sanitize_backup("[1,2,3]"), Err(BackupError::RootNotObject));
        let huge = " ".repeat(MAX_BACKUP_JSON_BYTES + 10);
        assert!(matches!(
            validate_and_sanitize_backup(&huge),
            Err(BackupError::TooLarge { .. })
        ));
    }
}
