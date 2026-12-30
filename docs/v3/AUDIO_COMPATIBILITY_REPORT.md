# Surf v3 — Audio Compatibility & Hardware Limits Report

> Owner: Agent 3 (`@res-echomusic`)  
> Scope: Android API 26–36, Media3 ExoPlayer, USB DAC, Bluetooth, ReplayGain, EQ, and NDK-less build target.

---

## 1. Codec & Container Support Matrix

| Codec / Container | Streaming (YTM) | Local / Offline | Android Software Decode | Lossless Tier | Notes |
| --- | --- | --- | --- | --- | --- |
| **Opus (`audio/webm`, `opus`)** | Primary (128–160 kbps) | Supported | Native (API 21+) | Lossy | Best efficiency/quality for YouTube Music |
| **AAC-LC / HE-AAC (`audio/mp4`)** | Fallback (128–256 kbps) | Supported | Native (API 16+) | Lossy | Used on `IOS` / muxed streams |
| **FLAC (`.flac`)** | Via custom addon | Supported | Native (API 16+) | **Lossless / Hi-Res** | Up to 24-bit/192 kHz when device/DAC allows |
| **ALAC (`.m4a`)** | Via custom addon | Supported | Media3 / device-dependent | **Lossless / Hi-Res** | Decode support varies on budget SoCs |
| **WAV / PCM (`.wav`)** | N/A | Supported | Native | **Lossless / Hi-Res** | Uncompressed; high storage footprint |
| **MP3 (`.mp3`)** | Legacy | Supported | Native | Lossy | Full MediaStore & ID3 support |
| **Ogg Vorbis (`.ogg`)** | Rare | Supported | Native | Lossy | Full local support |
| **DSD / DoP (`.dsf`, `.dff`)** | N/A | **Not enabled (No NDK)** | Requires native driver | Hi-Res (Reference) | Documented from ReChord/Wavr; requires NDK `usbaudio` lib |

---

## 2. Output Route & Bit-Perfect Compatibility

| Route | Sample Rate / Bit Depth | Bit-Perfect Possible? | Android Mixer Bypass | Surf Behavior |
| --- | --- | --- | --- | --- |
| **USB DAC (Wired OTG)** | `44.1 / 48 / 88.2 / 96 / 176.4 / 192 kHz`, 24-bit (device-dependent) | **Conditional** | API 34+ `AudioMixerAttributes` preferred-mixer API; full direct UAC requires native NDK | `AudioDeviceMonitor` detects `TYPE_USB_DEVICE` / `TYPE_USB_HEADSET`, auto-bypasses EQ & pins ReplayGain to `1.0f` when enabled |
| **Wired 3.5mm Headphones** | Usually `48 kHz` / 16-bit (24-bit on Quad DAC devices) | No (OS mixer) | No (device-specific vendor HAL) | Full EQ, ReplayGain, Crossfade, Virtualizer active |
| **Bluetooth A2DP (SBC/AAC/aptX/LDAC)** | `44.1–96 kHz` (lossy air link) | **No** | No | Shows route-aware warning in Audio Lab if bit-perfect is enabled |
| **Bluetooth LE Audio (LC3)** | `48 kHz` (API 31+) | **No** | No | Detected via `TYPE_BLE_HEADSET` / `TYPE_BLE_SPEAKER` |
| **Built-in Phone Speaker** | `48 kHz` / 16-bit | **No** | No | Loudness normalization optional; Auris profile disables it on speaker |
| **Cast / Remote** | Controlled by receiver | No | N/A | Future handoff target (Echo Connect / CastV2) |

---

## 3. DSP & AudioFX Limits

1. **Android `Equalizer` / `BassBoost` / `Virtualizer` (`SurfEqualizerController`)**:
   - Bound strictly to ExoPlayer's `audioSessionId` (`onAudioSessionIdChanged`).
   - Hardware band count varies by OEM (commonly 5 bands on stock Android, 10 bands on Samsung/Sony/custom HALs). Surf maps its 10-band state to the **nearest hardware center frequency** so all 10 UI sliders produce meaningful response.
   - `strengthSupported` is checked before calling `setStrength(...)` to avoid `UnsupportedOperationException` on vendor ROMs.
   - Automatically bypassed when `bitPerfectActive == true`.
2. **Pre-computed Rust Core Algorithms (`rust-core` / Kotlin mirror)**:
   - Biquad peaking EQ (10-band & 12-band + 22 presets), mid-side vocal cut (Karaoke/Sing), bs2b crossfeed, soft-knee night compressor, equal-power crossfade, ReplayGain peak-clipping guard, FFT/band energy helper.
   - Current Android build runs **without NDK**, so native `.so` DSP hooks (`echo_dsp`, `usbaudio_driver`, `vibrafp`, ONNX Runtime beat/vocal models) are **gracefully deferred**; pure-Kotlin mirrors guarantee zero crashes and identical math.
3. **ReplayGain & Clipping Guard**:
   - Uses finite linear gain calculation with peak limiter clamping so positive preamp + hot loudness metadata never distorts or emits `NaN`/`Inf`.
   - Switching `bitPerfectActive` from `true` → `false` immediately restores ReplayGain for the current stream's `loudnessDb`.

---

## 4. Experience-Switch Audio Compatibility

| Switch Scenario | Playback Interrupted? | Queue Preserved? | Position Preserved? | Lyrics Sync Preserved? |
| --- | --- | --- | --- | --- |
| `ECHO_MUSIC` ↔ any other experience | **No** | **Yes** | **Yes** (0 ms jump) | **Yes** |
| Any ↔ `RECHORD` (USB DAC connected) | **No** | **Yes** | **Yes** | **Yes** (bypass flag updated safely) |
| Any ↔ `MEETUBE` (Audio ↔ Video) | Only when user explicitly toggles Video mode (resumes at `resumePos`) | **Yes** | **Yes** (`startPositionMs`) | **Yes** |
| Backgrounded / Screen Off | **No** (`MediaLibraryService` keeps foreground playback) | **Yes** | **Yes** | **Yes** |
| Bluetooth / Headphones Disconnect | Auto-pause (AUDIO_BECOMING_NOISY) | **Yes** | **Yes** | **Yes** |

---

## 5. Known Hardware & Build Constraints

- **No NDK in build environment**: Native C++/Rust USB UAC driver (`libusbaudio_driver.so`), `vibrafp` Shazam fingerprinting, and ONNX beat/vocal stem separation are excluded from the APK build to keep builds portable and fast.
- **YouTube adaptive video-only streams**: High-res 1080p/4K streams use `MergingMediaSource(videoSource, audioSource)` for live playback; single-file downloads prefer muxed streams so downloaded MP4s remain playable offline with audio.
- **AudioFX global vs session**: Some OEM ROMs disable `Virtualizer` or `BassBoost` on speaker output; failures are caught safely via `runCatching` and never crash playback.
