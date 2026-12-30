# Integration Feasibility Assessment — Wave 3 Multi-Experience Surf

## 1. Feasibility Summary

| Experience | Source Basis | Feasibility | Approach in Surf | Key Blockers / Notes |
|---|---|---|---|---|
| **Echo Music (`ECHO_MUSIC`, Default)** | `Echo-Music` | **High (Native Fit)** | Primary Surf foundation (`experiences/echo/`) | Independent Kotlin/Compose architecture; Crossmix DJ + Spatial 3D + Audio Lab defaults map cleanly. |
| **SimpMusic (`SIMPMUSIC`)** | `SimpMusic` | **High** | Isolated Compose module (`experiences/simpmusic/`) | Must obey GPL-3.0 Sec 7 (no verbatim code copy, no SimpMusic logo). WavySeekBar, EQ/DSP presets, SponsorBlock/RYD, lyrics/romanization all fit natively. |
| **meetube (`MEETUBE`)** | `meetube` | **High (via Clean Reimpl)** | Isolated Compose module (`experiences/meetube/`) | Raw SmartTube Groovy/Java modules are **not** directly mergeable; dual Audio↔Video feed, live `PlayerView`, 4K picker, and SponsorBlock/RYD work cleanly on Surf's Media3 engine. |
| **BitChord (`BITCHORD`)** | `BitChord` | **High** | Isolated Compose module (`experiences/bitchord/`) | Clean Apple-inspired shell, mesh backdrop, thin scrubber, held-note glow lyrics. Do **not** vendor duplicate `com.music.bitchord` code or InnerTubeX AAR (`compileSdk 37`). |
| **Auris (`AURIS`)** | `Auris` (BitChord fork) | **High** | Isolated Compose module (`experiences/auris/`) | Honest Lossless telemetry, 5-stage `AudioPipelineDialog`, Cover Flow deck, interactive Classipod Click-Wheel all build cleanly in Compose. |
| **ReChord (`RECHORD`)** | `ReChord` (BitChord fork) | **High** | Isolated Compose module (`experiences/rechord/`) | Vinyl turntable (6 finishes + polar tonearm), Poster editorial skin, USB DAC / local Hi-Res hub all map cleanly to Surf's audio engine. |
| **wavr (`WAVR`)** | `wavr` (Wavr/BitChord fork) | **Medium-High (License Caution)** | Isolated Compose module (`experiences/wavr/`) | Dot Matrix scrubber, Dial rotary control, 3-band crossover visualizer, Spotify Sync, Replay cards. **Do not copy code** (AGPL-3.0 `LICENSE` vs GPL-3.0 `NOTICE.md` discrepancy) and **do not bundle `AiSList`**. |

## 2. Out-of-Scope / Deferred Features (Honest Assessment)

- **Native C++ `ffmpeg` / `onnxruntime` / `loopmix` binaries**: Too heavy and redundant alongside Android Media3 + pure-Rust `rust-core/`. Deferred.
- **Go Listen-Together party backend server**: Requires hosted WebSocket infrastructure. UI/settings placeholders only unless user deploys a backend.
- **iOS (`iosApp` / `iosFramework`) & Desktop (`desktopApp` / `desktopRust`) targets**: Surf Wave 3 targets Android (Phone/Tablet/Foldable/TV/Auto) + portable pure-Rust `rust-core/` CLI.
- **Discord AIDL IPC (`LastWave`) & proprietary API keys (Last.fm / Sentry)**: Excluded to keep Surf FOSS-clean with zero hardcoded secrets.
