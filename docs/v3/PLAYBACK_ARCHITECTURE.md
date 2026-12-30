# Surf v3 — Unified Playback Architecture

> Owner: Agent 3 (`@res-echomusic`)  
> Package: `com.surf.music.core.audio`  
> Principle: **Single shared playback engine, zero duplicate `ExoPlayer` / `MediaLibraryService` instances across all 7 player experiences.**

---

## 1. High-Level Topology

```text
                    ┌──────────────────────────────────────────┐
                    │       ExperienceRegistry (Agent 2)       │
                    │  ECHO_MUSIC (default) · SIMPMUSIC ·      │
                    │  MEETUBE · RECHORD · WAVR · BITCHORD ·   │
                    │  AURIS                                   │
                    └────────────────────┬─────────────────────┘
                                         │ onExperienceSwitched(from, to)
                                         ▼
                    ┌──────────────────────────────────────────┐
                    │     ExperienceAudioAdapter (Agent 3)     │
                    │  AudioExperienceProfile per experience   │
                    │  Zero-drop handoff · preserves queue,    │
                    │  positionMs, isPlaying, lyrics sync      │
                    └────────────────────┬─────────────────────┘
                                         │ applies profile hints safely
                                         ▼
┌─────────────────────────────────────────────────────────────────────────┐
│                    SurfPlayerController (Singleton)                     │
│  • Single Media3 ExoPlayer (live InnerTube stream + local + offline)    │
│  • MergingMediaSource for adaptive video-only + audio streams           │
│  • OkHttpDataSource with per-client InnerTube headers                   │
│  • Atomic *.part offline playback fallback via SurfDownloadManager      │
│  • SponsorBlock loop-safe skip resolver (clamped to duration - 250ms)   │
│  • Parallel Lyrics race (BetterLyrics TTML + LRCLib exact/fuzzy)        │
│  • Sleep timer (minutes / end-of-track)                                 │
│  • Playback speed & pitch (NaN/Inf guarded)                             │
│  • activePlayer: Player? exposed to VIDEO_MODE PlayerView               │
└──────┬──────────────────────┬───────────────────────┬───────────────────┘
       │                      │                       │
       ▼                      ▼                       ▼
┌────────────────┐   ┌──────────────────┐   ┌─────────────────────────┐
│ SurfPlayback   │   │ SurfEqualizer    │   │ AudioDeviceMonitor      │
│ Service        │   │ Controller       │   │ AudioDeviceCallback     │
│ MediaLibrary   │   │ • Equalizer      │   │ • Speaker / Wired / BT  │
│ Service        │   │ • BassBoost      │   │ • LE Audio / USB DAC    │
│ • Android Auto │   │ • Virtualizer    │   │ • Negotiated rate/depth │
│ • Notification │   │ • Bit-perfect    │   │ • Exclusive mode state  │
│ • Audio Focus  │   │   auto-bypass    │   │ • Triggers ReplayGain   │
│ • Noisy/BT     │   │ • NaN-safe clamp │   │   restore on DAC unplug │
└────────────────┘   └──────────────────┘   └─────────────────────────┘
```

---

## 2. Core Design Invariants

1. **Single Active Engine**: Switching experiences (`ECHO_MUSIC` ↔ `MEETUBE` ↔ `RECHORD` ↔ `WAVR` ↔ `BITCHORD` ↔ `AURIS` ↔ `SIMPMUSIC`) **never** tears down, pauses, restarts, or recreates `ExoPlayer` or `SurfPlaybackService`.
2. **Zero-Drop Handoff (`ExperienceAudioAdapter`)**:
   - Captures an immutable `PlaybackHandoffSnapshot(trackId, queueSize, positionMs, isPlaying, isVideoMode, replayGainActive, bitPerfectActive)`.
   - Applies non-destructive profile hints (e.g., preferred EQ preset only when user has not locked a custom EQ, bit-perfect preference hint on `RECHORD`, SponsorBlock/RYD preference on `MEETUBE`/`SIMPMUSIC`, crossfade default hints on `WAVR`/`BITCHORD`).
   - Leaves active `queue`, `currentIndex`, `positionMs`, `isPlaying`, and `lyrics` document untouched.
3. **Stream Resolution Waterfall**:
   1. Offline completed download (`SurfDownloadManager.getLocalFilePath(track.id)`, excludes `*.part`).
   2. Local device URI (`content://` / `file://` from `MediaStore`).
   3. Multi-client InnerTube resolver (`ANDROID_VR` → `IOS` → `ANDROID_MUSIC` → `TVHTML5_SIMPLY_EMBEDDED_PLAYER` → `WEB_REMIX`).
   4. Graceful demo/offline fallback for `surf_demo_*` tracks.
4. **Adaptive A/V Merging**: When `VIDEO_MODE` chooses a high-resolution (1080p/1440p/4K) adaptive video-only stream (`!info.videoHasAudio`), `SurfPlayerController` composes a Media3 `MergingMediaSource(videoSource, audioSource)` so video playback is never silent.
5. **Bit-Perfect & ReplayGain Safety**:
   - When `usbDacState.bitPerfectActive == true`, `SurfEqualizerController.setBypassedForBitPerfect(true)` disables EQ/BassBoost/Virtualizer, and `SurfPlayerController.applyReplayGainForState(true)` pins software volume to `1.0f`.
   - When the USB DAC disconnects or bit-perfect toggles off, ReplayGain is immediately restored from `_activeStreamInfo.value?.loudnessDb`.
6. **Loop-Safe SponsorBlock**: Merged non-overlapping segments are queried against `positionMs`; skips record `lastSkippedEndMs` and clamp target seek to `(durationMs - 250L).coerceAtLeast(0L)` so the player cannot enter an infinite skip loop.
7. **NaN / Inf Resilience**: Every float parameter (`gainDb`, `preampDb`, `bassBoostStrength`, `virtualizerStrength`, `balance`, `speed`, `pitch`, `crossfadeSeconds`) passes through finite clamping before reaching Android audio FX or Media3.

---

## 3. Per-Experience `AudioExperienceProfile` Matrix

| Experience | Crossfade Default | Gapless | ReplayGain Policy | EQ Preset Hint | Bit-Perfect USB DAC | Spatial / DSP Hint | Video / Privacy | Visualizer Hint |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| **`ECHO_MUSIC`** *(default)* | `4.0s` (Crossmix DJ ready) | Yes | On (bypassed on DAC) | `STUDIO_REF` | Respect user | Spatial 3D + AutoEq hint | SponsorBlock on | `BARS` |
| **`SIMPMUSIC`** | `2.5s` | Yes | On (Night Compressor ready) | `FLAT` (10-band EQ ready) | Respect user | bs2b crossfeed hint | SponsorBlock + RYD on | `WAVE` |
| **`MEETUBE`** | `0.0s` | Yes | On | `VOCAL` | Optional | Standard stereo | Dual Audio↔Video + 4K + SponsorBlock + RYD | `BARS` |
| **`RECHORD`** | `0.0s` (album purist) | Yes | Strict bypass on DAC | `FLAT` | **Prioritized** | Direct path preferred | Minimal off-topic skip | `BARS` |
| **`WAVR`** | `6.0s` (Automix blend) | Yes | On | `ELECTRONIC` | Respect user | 3-band crossover split (`<200 / 200–2500 / >2500 Hz`) | Standard | `WAVE` |
| **`BITCHORD`** | `1.5s` (gentle Apple curve) | Yes | On | `FLAT` | Respect user | Clean thin volume curve | Standard | `OFF` |
| **`AURIS`** | `0.0s` | Yes | Route-aware (off on speaker) | `STUDIO_REF` | Route-aware PCM | SVF EQ gliding hint + NerdStats telemetry | Standard | `CIRCULAR` |

---

## 4. Reference Engine Comparison

| Reference App | Playback Engine | Native DSP / USB | Automix / Crossfade | Key Strength Surf Adopts |
| --- | --- | --- | --- | --- |
| **Echo-Music** | Media3 ExoPlayer + PoToken / BravePipe | Rust `echo_dsp` + `echo_usbaudio` + ONNX beat/vocal | 27-style Crossmix DJ engine | Default architecture, Audio Lab signal path, Crossmix presets |
| **SimpMusic** | Media3 ExoPlayer + InnerTube | Android AudioFX + DSP | Equal-power crossfade | SponsorBlock, RYD, Night Compressor, WavySeekBar |
| **MeeTube** | Media3 + Cronet + SABR | API 34+ USB DAC + KEMAR HRTF | MeeTuneMix | Dual Audio↔Video `PlayerView`, 4K streaming/downloads |
| **ReChord** | Media3 ExoPlayer | `usbdac` v0.2.6 (DSD/DoP) | Gapless + purist mode | Bit-perfect USB DAC priority, Fidelity scoring, Vinyl/Poster |
| **Wavr** | KMP + Media3 + C++ DSP/ONNX | Bit-perfect / DSD / EQ | Automix + 3-band crossover | Lossless streaming focus, 3-band crossover visualizer energy |
| **BitChord** | Media3 ExoPlayer | Clean Apple-style pipeline | Smooth gentle crossfade | Clean thin volume curve, gapless elegance, low-jank transitions |
| **Auris** | Media3 ExoPlayer | Float32 SVF EQ + Sing + Spatial | Gapless + honest telemetry | Honest Lossless NerdStats, route-aware PCM policy, 5-stage pipeline |

---

## 5. Threading & Lifecycle Safety

- **Main thread**: `ExoPlayer` calls, `AudioDeviceCallback` registration (`Looper.getMainLooper()`), UI `StateFlow` observations.
- **IO dispatcher**: InnerTube HTTP resolution, OkHttp chunked `*.part` downloads, parallel lyrics race, SponsorBlock & RYD fetches.
- **Cancellation**: Stale resolve/download/metadata jobs are cancelled cleanly on track switch; `CancellationException` is always rethrown.
- **Release**: `SurfPlayerController.release()` cancels all coroutine scopes, stops `AudioDeviceMonitor`, releases `SurfEqualizerController`, and releases the single `ExoPlayer` instance.
