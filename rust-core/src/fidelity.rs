//! Auris/ReChord-style audio fidelity scoring engine.
//!
//! Scores streams and local files from 0 to 100 across codec, bitrate, sample rate,
//! bit depth, channel count, and USB DAC bit-perfect / direct output bonuses.

/// Supported audio codec families for fidelity scoring.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum AudioCodec {
    Flac,
    Alac,
    Wav,
    Aiff,
    Dsd,
    Pcm,
    Opus,
    Aac,
    Vorbis,
    Mp3,
    Wma,
    Amr,
    Unknown,
}

impl AudioCodec {
    /// Parses a codec or MIME substring into an [`AudioCodec`].
    pub fn from_str_lossy(raw: &str) -> Self {
        let s = raw.trim().to_ascii_lowercase();
        if s.contains("flac") {
            Self::Flac
        } else if s.contains("alac") {
            Self::Alac
        } else if s.contains("dsd") || s.contains("dsf") || s.contains("dff") {
            Self::Dsd
        } else if s.contains("wav") || s.contains("wave") {
            Self::Wav
        } else if s.contains("aiff") || s.contains("aif") {
            Self::Aiff
        } else if s.contains("pcm") || s.contains("lpcm") {
            Self::Pcm
        } else if s.contains("opus") {
            Self::Opus
        } else if s.contains("aac") || s.contains("mp4a") {
            Self::Aac
        } else if s.contains("vorbis") || s.contains("ogg") {
            Self::Vorbis
        } else if s.contains("mp3") || s.contains("mpeg") {
            Self::Mp3
        } else if s.contains("wma") {
            Self::Wma
        } else if s.contains("amr") {
            Self::Amr
        } else {
            Self::Unknown
        }
    }

    /// Returns true if the codec is lossless.
    pub fn is_lossless(self) -> bool {
        matches!(
            self,
            Self::Flac | Self::Alac | Self::Wav | Self::Aiff | Self::Dsd | Self::Pcm
        )
    }
}

/// Human-readable quality tier badge.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum FidelityTier {
    Low,
    Standard,
    High,
    Lossless,
    HiRes,
    HiResMaster,
}

impl FidelityTier {
    /// Short badge label for UI display.
    pub fn badge(self) -> &'static str {
        match self {
            Self::Low => "LOW",
            Self::Standard => "STANDARD",
            Self::High => "HIGH",
            Self::Lossless => "LOSSLESS",
            Self::HiRes => "HI-RES",
            Self::HiResMaster => "HI-RES MASTER",
        }
    }
}

/// Input parameters describing the active audio stream or file.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct AudioFormatInput {
    pub codec: AudioCodec,
    pub bitrate_kbps: u32,
    pub sample_rate_hz: u32,
    pub bit_depth: u8,
    pub channels: u8,
    pub usb_dac_bit_perfect: bool,
    pub direct_output: bool,
}

/// Individual category scores summing to the final 0..=100 score.
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct FidelityBreakdown {
    pub codec_score: u8,
    pub bitrate_score: u8,
    pub sample_rate_score: u8,
    pub bit_depth_score: u8,
    pub channel_score: u8,
    pub dac_bonus: u8,
}

/// Complete fidelity assessment for an audio stream.
#[derive(Debug, Clone, PartialEq, Eq)]
pub struct FidelityReport {
    pub score: u8,
    pub tier: FidelityTier,
    pub badge: &'static str,
    pub is_lossless: bool,
    pub is_hi_res: bool,
    pub breakdown: FidelityBreakdown,
    pub summary: String,
}

/// Computes an Auris/ReChord-style fidelity score (0..=100) with tier badge and breakdown.
pub fn score_audio_fidelity(input: &AudioFormatInput) -> FidelityReport {
    let is_lossless = input.codec.is_lossless();

    // Codec: 0..=30
    let codec_score: u8 = match input.codec {
        AudioCodec::Dsd => 30,
        AudioCodec::Flac | AudioCodec::Alac | AudioCodec::Wav | AudioCodec::Aiff | AudioCodec::Pcm => 29,
        AudioCodec::Opus => 22,
        AudioCodec::Aac => 20,
        AudioCodec::Vorbis => 19,
        AudioCodec::Mp3 => 14,
        AudioCodec::Wma => 12,
        AudioCodec::Amr => 6,
        AudioCodec::Unknown => 8,
    };

    // Bitrate: 0..=20
    let bitrate_score: u8 = if is_lossless {
        match input.bitrate_kbps {
            0 => 15, // Unknown bitrate on local lossless stream; infer baseline.
            1..=500 => 13,
            501..=900 => 16,
            901..=1600 => 18,
            _ => 20,
        }
    } else {
        match input.bitrate_kbps {
            0 => 4,
            1..=64 => 4,
            65..=128 => 8,
            129..=192 => 12,
            193..=256 => 15,
            257..=320 => 18,
            _ => 19,
        }
    };

    // Sample rate: 0..=20
    let sample_rate_score: u8 = match input.sample_rate_hz {
        0 => 0,
        1..=22_050 => 4,
        22_051..=32_000 => 8,
        32_001..=44_099 => 10,
        44_100 => 13,
        44_101..=48_000 => 14,
        48_001..=88_200 => 16,
        88_201..=96_000 => 18,
        96_001..=176_400 => 19,
        _ => 20,
    };

    // Bit depth: 0..=15
    let bit_depth_score: u8 = if input.codec == AudioCodec::Dsd {
        15
    } else {
        match input.bit_depth {
            0 => {
                if is_lossless {
                    10
                } else {
                    8
                }
            }
            1..=12 => 4,
            13..=16 => 10,
            17..=23 => 12,
            24 => 14,
            _ => 15,
        }
    };

    // Channels: 0..=5
    let channel_score: u8 = match input.channels {
        0 => 0,
        1 => 2,
        2 => 4,
        _ => 5,
    };

    // USB DAC bit-perfect / direct output bonus: 0..=10
    let dac_bonus: u8 = if input.usb_dac_bit_perfect {
        10
    } else if input.direct_output {
        5
    } else {
        0
    };

    let raw_sum = codec_score as u16
        + bitrate_score as u16
        + sample_rate_score as u16
        + bit_depth_score as u16
        + channel_score as u16
        + dac_bonus as u16;
    let score = raw_sum.min(100) as u8;

    let is_hi_res = is_lossless
        && (input.codec == AudioCodec::Dsd
            || input.sample_rate_hz >= 88_200
            || input.bit_depth >= 24);

    let tier = if is_hi_res && (score >= 95 || (input.usb_dac_bit_perfect && input.sample_rate_hz >= 96_000)) {
        FidelityTier::HiResMaster
    } else if is_hi_res {
        FidelityTier::HiRes
    } else if is_lossless {
        FidelityTier::Lossless
    } else if score >= 62 {
        FidelityTier::High
    } else if score >= 42 {
        FidelityTier::Standard
    } else {
        FidelityTier::Low
    };

    let badge = tier.badge();
    let sr_khz = if input.sample_rate_hz > 0 {
        format!("{:.1}kHz", input.sample_rate_hz as f64 / 1000.0)
    } else {
        "unknown Hz".to_string()
    };
    let dac_tag = if input.usb_dac_bit_perfect {
        " • USB DAC Bit-Perfect"
    } else if input.direct_output {
        " • Direct Output"
    } else {
        ""
    };
    let summary = format!(
        "{} ({}/100) • {} • {} kbps • {}-bit • {}ch{}",
        badge, score, sr_khz, input.bitrate_kbps, input.bit_depth, input.channels, dac_tag
    );

    FidelityReport {
        score,
        tier,
        badge,
        is_lossless,
        is_hi_res,
        breakdown: FidelityBreakdown {
            codec_score,
            bitrate_score,
            sample_rate_score,
            bit_depth_score,
            channel_score,
            dac_bonus,
        },
        summary,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn scores_hires_master_with_usb_dac() {
        let input = AudioFormatInput {
            codec: AudioCodec::Flac,
            bitrate_kbps: 5400,
            sample_rate_hz: 192_000,
            bit_depth: 24,
            channels: 2,
            usb_dac_bit_perfect: true,
            direct_output: true,
        };
        let report = score_audio_fidelity(&input);
        assert_eq!(report.tier, FidelityTier::HiResMaster);
        assert_eq!(report.badge, "HI-RES MASTER");
        assert!(report.is_lossless);
        assert!(report.is_hi_res);
        assert!(report.score >= 95 && report.score <= 100);
        assert_eq!(report.breakdown.dac_bonus, 10);
    }

    #[test]
    fn scores_cd_lossless_and_lossy_tiers_in_order() {
        let mp3_low = score_audio_fidelity(&AudioFormatInput {
            codec: AudioCodec::Mp3,
            bitrate_kbps: 96,
            sample_rate_hz: 44_100,
            bit_depth: 16,
            channels: 2,
            usb_dac_bit_perfect: false,
            direct_output: false,
        });
        let opus_high = score_audio_fidelity(&AudioFormatInput {
            codec: AudioCodec::Opus,
            bitrate_kbps: 256,
            sample_rate_hz: 48_000,
            bit_depth: 16,
            channels: 2,
            usb_dac_bit_perfect: false,
            direct_output: false,
        });
        let flac_cd = score_audio_fidelity(&AudioFormatInput {
            codec: AudioCodec::Flac,
            bitrate_kbps: 1000,
            sample_rate_hz: 44_100,
            bit_depth: 16,
            channels: 2,
            usb_dac_bit_perfect: false,
            direct_output: false,
        });
        let flac_hires = score_audio_fidelity(&AudioFormatInput {
            codec: AudioCodec::Flac,
            bitrate_kbps: 3200,
            sample_rate_hz: 96_000,
            bit_depth: 24,
            channels: 2,
            usb_dac_bit_perfect: false,
            direct_output: false,
        });

        assert!(mp3_low.score < opus_high.score);
        assert!(opus_high.score < flac_cd.score);
        assert!(flac_cd.score < flac_hires.score);
        assert_eq!(opus_high.tier, FidelityTier::High);
        assert_eq!(flac_cd.tier, FidelityTier::Lossless);
        assert_eq!(flac_hires.tier, FidelityTier::HiRes);
        assert!(!opus_high.is_lossless);
        assert!(flac_cd.is_lossless);
    }

    #[test]
    fn handles_zero_and_unknown_inputs() {
        let report = score_audio_fidelity(&AudioFormatInput {
            codec: AudioCodec::from_str_lossy("mystery"),
            bitrate_kbps: 0,
            sample_rate_hz: 0,
            bit_depth: 0,
            channels: 0,
            usb_dac_bit_perfect: false,
            direct_output: false,
        });
        assert_eq!(report.tier, FidelityTier::Low);
        assert!(report.score <= 100);
    }
}
