//! DSP and EQ mathematics for Surf.
//!
//! Includes:
//! - 10-band biquad peaking EQ coefficients (Audio EQ Cookbook) and Direct Form II Transposed filter.
//! - ReplayGain dB-to-linear conversion with peak clipping guard and NaN/Inf sanitization.
//! - Equal-power crossfade curve.
//! - In-place radix-2 Cooley-Tukey FFT, Hann window, and log-spaced band energy visualizer helper.

use std::f64::consts::PI;

/// Standard ISO-style 10-band graphic equalizer center frequencies (Hz).
pub const EQ_BAND_FREQUENCIES_HZ: [f64; 10] = [
    31.25, 62.5, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16_000.0,
];

/// Normalized biquad filter coefficients (`a0 = 1.0`).
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct BiquadCoeffs {
    pub b0: f64,
    pub b1: f64,
    pub b2: f64,
    pub a1: f64,
    pub a2: f64,
}

impl Default for BiquadCoeffs {
    /// Unity passthrough filter.
    fn default() -> Self {
        Self {
            b0: 1.0,
            b1: 0.0,
            b2: 0.0,
            a1: 0.0,
            a2: 0.0,
        }
    }
}

/// Delay state for a single channel of a Direct Form II Transposed biquad filter.
#[derive(Debug, Clone, Copy, Default, PartialEq)]
pub struct BiquadState {
    pub z1: f64,
    pub z2: f64,
}

impl BiquadState {
    /// Processes a single audio sample, resetting state cleanly if non-finite input occurs.
    pub fn process_sample(&mut self, sample: f32, coeffs: &BiquadCoeffs) -> f32 {
        let x = sample as f64;
        if !x.is_finite() {
            self.z1 = 0.0;
            self.z2 = 0.0;
            return 0.0;
        }
        let y = coeffs.b0 * x + self.z1;
        self.z1 = coeffs.b1 * x - coeffs.a1 * y + self.z2;
        self.z2 = coeffs.b2 * x - coeffs.a2 * y;

        if !y.is_finite() || !self.z1.is_finite() || !self.z2.is_finite() {
            self.z1 = 0.0;
            self.z2 = 0.0;
            0.0
        } else {
            y as f32
        }
    }
}

/// Computes normalized peaking EQ biquad coefficients using the Audio EQ Cookbook formulas.
///
/// Guards against non-finite inputs, non-positive sample rates, frequencies at/above Nyquist,
/// and extreme gain/Q values. Invalid parameters fall back safely to unity passthrough.
pub fn compute_peaking_eq(
    sample_rate_hz: f64,
    center_freq_hz: f64,
    gain_db: f64,
    q: f64,
) -> BiquadCoeffs {
    if !sample_rate_hz.is_finite()
        || !center_freq_hz.is_finite()
        || !gain_db.is_finite()
        || !q.is_finite()
        || sample_rate_hz <= 0.0
        || center_freq_hz <= 0.0
    {
        return BiquadCoeffs::default();
    }

    let safe_gain_db = gain_db.clamp(-24.0, 24.0);
    if safe_gain_db.abs() < 1e-6 {
        return BiquadCoeffs::default();
    }

    let nyquist = sample_rate_hz * 0.5;
    let safe_freq = center_freq_hz.clamp(10.0, (nyquist * 0.99).max(10.0));
    if safe_freq >= nyquist {
        return BiquadCoeffs::default();
    }

    let safe_q = q.clamp(0.1, 18.0);
    let a = 10.0_f64.powf(safe_gain_db / 40.0);
    let w0 = 2.0 * PI * safe_freq / sample_rate_hz;
    let cos_w0 = w0.cos();
    let alpha = w0.sin() / (2.0 * safe_q);

    let b0 = 1.0 + alpha * a;
    let b1 = -2.0 * cos_w0;
    let b2 = 1.0 - alpha * a;
    let a0 = 1.0 + alpha / a;
    let a1 = -2.0 * cos_w0;
    let a2 = 1.0 - alpha / a;

    if !a0.is_finite() || a0.abs() < 1e-12 {
        return BiquadCoeffs::default();
    }

    let coeffs = BiquadCoeffs {
        b0: b0 / a0,
        b1: b1 / a0,
        b2: b2 / a0,
        a1: a1 / a0,
        a2: a2 / a0,
    };

    if coeffs.b0.is_finite()
        && coeffs.b1.is_finite()
        && coeffs.b2.is_finite()
        && coeffs.a1.is_finite()
        && coeffs.a2.is_finite()
    {
        coeffs
    } else {
        BiquadCoeffs::default()
    }
}

/// Computes normalized biquad peaking coefficients for all 10 standard EQ bands.
pub fn compute_10band_eq(sample_rate_hz: f64, gains_db: &[f64; 10], q: f64) -> [BiquadCoeffs; 10] {
    let mut coeffs = [BiquadCoeffs::default(); 10];
    for (i, &freq) in EQ_BAND_FREQUENCIES_HZ.iter().enumerate() {
        coeffs[i] = compute_peaking_eq(sample_rate_hz, freq, gains_db[i], q);
    }
    coeffs
}

/// Converts ReplayGain (plus optional preamp) in dB to a linear gain multiplier.
///
/// - Non-finite `gain_db` or `preamp_db` default to `0.0`.
/// - Total dB is clamped to `[-60.0, 30.0]`.
/// - When `prevent_clipping` is true and `peak > 0.0` (and finite), the returned gain is
///   capped at `1.0 / peak` so `gain * peak <= 1.0`.
pub fn replay_gain_linear(
    gain_db: f64,
    peak: f64,
    preamp_db: f64,
    prevent_clipping: bool,
) -> f32 {
    let g = if gain_db.is_finite() { gain_db } else { 0.0 };
    let p = if preamp_db.is_finite() {
        preamp_db
    } else {
        0.0
    };
    let total_db = (g + p).clamp(-60.0, 30.0);
    let mut linear = 10.0_f64.powf(total_db / 20.0);

    if prevent_clipping && peak.is_finite() && peak > 0.0 {
        let max_safe_gain = 1.0 / peak;
        if linear > max_safe_gain {
            linear = max_safe_gain;
        }
    }

    if !linear.is_finite() || linear < 0.0 {
        1.0
    } else {
        linear as f32
    }
}

/// Computes equal-power crossfade gains `(outgoing_gain, incoming_gain)` for `t` in `[0.0, 1.0]`.
///
/// Satisfies `outgoing_gain^2 + incoming_gain^2 ≈ 1.0`. Non-finite `t` defaults to `0.0`.
pub fn equal_power_crossfade(t: f64) -> (f32, f32) {
    let clamped = if t.is_finite() {
        t.clamp(0.0, 1.0)
    } else {
        0.0
    };
    let angle = clamped * (PI * 0.5);
    (angle.cos() as f32, angle.sin() as f32)
}

/// Applies a Hann window in place to minimize spectral leakage before FFT.
pub fn apply_hann_window(samples: &mut [f32]) {
    let n = samples.len();
    if n <= 1 {
        return;
    }
    let denom = (n - 1) as f64;
    for (i, s) in samples.iter_mut().enumerate() {
        let w = 0.5 * (1.0 - (2.0 * PI * i as f64 / denom).cos());
        let v = if s.is_finite() { *s as f64 } else { 0.0 };
        *s = (v * w) as f32;
    }
}

/// In-place iterative Cooley-Tukey radix-2 FFT.
///
/// If `re.len() != im.len()`, empty, or not a power of two, this is a safe no-op.
/// Non-finite inputs are sanitized to `0.0`.
pub fn fft_radix2(re: &mut [f32], im: &mut [f32]) {
    let n = re.len();
    if n == 0 || n != im.len() || !n.is_power_of_two() {
        return;
    }

    for i in 0..n {
        if !re[i].is_finite() {
            re[i] = 0.0;
        }
        if !im[i].is_finite() {
            im[i] = 0.0;
        }
    }

    // Bit-reversal permutation.
    let mut j = 0usize;
    for i in 1..n {
        let mut bit = n >> 1;
        while j & bit != 0 {
            j ^= bit;
            bit >>= 1;
        }
        j ^= bit;
        if i < j {
            re.swap(i, j);
            im.swap(i, j);
        }
    }

    let mut len = 2usize;
    while len <= n {
        let half = len >> 1;
        let angle = -2.0 * PI / len as f64;
        let wlen_re = angle.cos();
        let wlen_im = angle.sin();

        let mut start = 0usize;
        while start < n {
            let mut w_re = 1.0_f64;
            let mut w_im = 0.0_f64;
            for k in 0..half {
                let even = start + k;
                let odd = even + half;

                let u_re = re[even] as f64;
                let u_im = im[even] as f64;
                let o_re = re[odd] as f64;
                let o_im = im[odd] as f64;

                let v_re = o_re * w_re - o_im * w_im;
                let v_im = o_re * w_im + o_im * w_re;

                re[even] = (u_re + v_re) as f32;
                im[even] = (u_im + v_im) as f32;
                re[odd] = (u_re - v_re) as f32;
                im[odd] = (u_im - v_im) as f32;

                let next_w_re = w_re * wlen_re - w_im * wlen_im;
                let next_w_im = w_re * wlen_im + w_im * wlen_re;
                w_re = next_w_re;
                w_im = next_w_im;
            }
            start += len;
        }
        len <<= 1;
    }
}

/// Computes normalized log-spaced frequency band energies `[0.0, 1.0]` for a wavr-style visualizer.
///
/// Automatically zero-pads to the next power of two (minimum 64, capped at 4096).
pub fn compute_band_energies(samples: &[f32], sample_rate_hz: f32, num_bands: usize) -> Vec<f32> {
    if num_bands == 0 || samples.is_empty() || !sample_rate_hz.is_finite() || sample_rate_hz <= 0.0
    {
        return vec![0.0; num_bands];
    }

    let target_len = samples.len().min(4096).next_power_of_two().max(64);
    let mut re = vec![0.0_f32; target_len];
    let copy_len = samples.len().min(target_len);
    for i in 0..copy_len {
        re[i] = if samples[i].is_finite() {
            samples[i]
        } else {
            0.0
        };
    }
    apply_hann_window(&mut re[..copy_len]);
    let mut im = vec![0.0_f32; target_len];
    fft_radix2(&mut re, &mut im);

    let half = target_len / 2;
    let bin_hz = sample_rate_hz as f64 / target_len as f64;
    let min_hz = 20.0_f64;
    let max_hz = (sample_rate_hz as f64 * 0.5).max(min_hz + 1.0);
    let log_ratio = (max_hz / min_hz).ln();

    let norm = 2.0 / copy_len.max(1) as f64;
    let mut bands = vec![0.0_f32; num_bands];

    for (b, out) in bands.iter_mut().enumerate() {
        let f0 = min_hz * (log_ratio * b as f64 / num_bands as f64).exp();
        let f1 = min_hz * (log_ratio * (b + 1) as f64 / num_bands as f64).exp();

        let i0 = ((f0 / bin_hz).floor() as usize).clamp(1, half.saturating_sub(1));
        let i1 = ((f1 / bin_hz).ceil() as usize).clamp(i0 + 1, half);

        let mut energy_sum = 0.0_f64;
        let mut count = 0usize;
        for bin in i0..i1 {
            let mag = ((re[bin] as f64).hypot(im[bin] as f64)) * norm;
            energy_sum += mag;
            count += 1;
        }
        let avg = if count > 0 {
            energy_sum / count as f64
        } else {
            0.0
        };
        // Gentle perceptual compression into [0.0, 1.0].
        let scaled = (1.0 + avg * 4.0).ln() / (5.0_f64).ln();
        *out = if scaled.is_finite() {
            scaled.clamp(0.0, 1.0) as f32
        } else {
            0.0
        };
    }

    bands
}

/// Applies attack/release exponential smoothing between consecutive visualizer frames.
pub fn smooth_visualizer_bands(prev: &[f32], next: &[f32], attack: f32, release: f32) -> Vec<f32> {
    let a = if attack.is_finite() {
        attack.clamp(0.0, 1.0)
    } else {
        0.5
    };
    let r = if release.is_finite() {
        release.clamp(0.0, 1.0)
    } else {
        0.2
    };

    next.iter()
        .enumerate()
        .map(|(i, &target_raw)| {
            let target = if target_raw.is_finite() {
                target_raw.clamp(0.0, 1.0)
            } else {
                0.0
            };
            let current = prev
                .get(i)
                .copied()
                .filter(|v| v.is_finite())
                .unwrap_or(0.0)
                .clamp(0.0, 1.0);
            let coeff = if target >= current { a } else { r };
            (current + (target - current) * coeff).clamp(0.0, 1.0)
        })
        .collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn peaking_eq_handles_flat_boost_and_extreme_inputs() {
        let flat = compute_peaking_eq(48_000.0, 1000.0, 0.0, 1.41);
        assert_eq!(flat, BiquadCoeffs::default());

        let bands = compute_10band_eq(48_000.0, &[6.0; 10], 1.41);
        for c in bands {
            assert!(c.b0.is_finite() && c.b1.is_finite() && c.b2.is_finite());
            assert!(c.a1.is_finite() && c.a2.is_finite());
        }

        // NaN / Inf / invalid sample rate fall back cleanly to unity.
        assert_eq!(compute_peaking_eq(f64::NAN, 1000.0, 6.0, 1.0), BiquadCoeffs::default());
        assert_eq!(compute_peaking_eq(48_000.0, 1000.0, f64::INFINITY, 1.0), BiquadCoeffs::default());
        assert_eq!(compute_peaking_eq(-48_000.0, 1000.0, 6.0, 1.0), BiquadCoeffs::default());
        assert_eq!(compute_peaking_eq(44_100.0, 25_000.0, 12.0, 1.0), compute_peaking_eq(44_100.0, 21_829.5, 12.0, 1.0));

        // Filter state recovers cleanly from NaN sample.
        let mut st = BiquadState::default();
        assert_eq!(st.process_sample(f32::NAN, &bands[4]), 0.0);
        assert!(st.process_sample(0.5, &bands[4]).is_finite());
    }

    #[test]
    fn replay_gain_guards_clipping_and_extremes() {
        let unity = replay_gain_linear(0.0, 1.0, 0.0, true);
        assert!((unity - 1.0).abs() < 1e-6);

        let cut = replay_gain_linear(-6.0, 1.0, 0.0, true);
        assert!((cut - 0.5011872).abs() < 1e-4);

        // With peak 0.9, +6 dB (~2.0x) would clip unless guarded to 1 / 0.9.
        let guarded = replay_gain_linear(6.0, 0.9, 0.0, true);
        assert!(guarded * 0.9 <= 1.0001);

        let unguarded = replay_gain_linear(6.0, 0.9, 0.0, false);
        assert!(unguarded > guarded);

        // Extreme and NaN/Inf inputs remain finite.
        assert!(replay_gain_linear(f64::NAN, f64::NAN, f64::INFINITY, true).is_finite());
        assert!(replay_gain_linear(500.0, 0.0, 500.0, true).is_finite());
        assert!(replay_gain_linear(-500.0, -1.0, -500.0, true) >= 0.0);
    }

    #[test]
    fn equal_power_crossfade_preserves_power() {
        for i in 0..=10 {
            let t = i as f64 / 10.0;
            let (g_out, g_in) = equal_power_crossfade(t);
            let power = g_out * g_out + g_in * g_in;
            assert!((power - 1.0).abs() < 1e-5);
        }
        assert_eq!(equal_power_crossfade(f64::NAN), (1.0, 0.0));
        assert_eq!(equal_power_crossfade(-5.0), (1.0, 0.0));
        let (g_out, g_in) = equal_power_crossfade(5.0);
        assert!(g_out.abs() < 1e-6 && (g_in - 1.0).abs() < 1e-6);
    }

    #[test]
    fn fft_detects_sine_wave_and_band_energies_are_finite() {
        let sr = 48_000.0_f32;
        let freq = 1_000.0_f32;
        let samples: Vec<f32> = (0..1024)
            .map(|i| (2.0 * std::f32::consts::PI * freq * i as f32 / sr).sin())
            .collect();

        let energies = compute_band_energies(&samples, sr, 16);
        assert_eq!(energies.len(), 16);
        assert!(energies.iter().all(|&e| e.is_finite() && (0.0..=1.0).contains(&e)));
        let max_energy = energies.iter().copied().fold(0.0_f32, f32::max);
        assert!(max_energy > 0.2);

        let smoothed = smooth_visualizer_bands(&[0.0; 16], &energies, 0.5, 0.2);
        assert_eq!(smoothed.len(), 16);
        assert!(smoothed.iter().all(|&v| v.is_finite() && (0.0..=1.0).contains(&v)));
    }
}
