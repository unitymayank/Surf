# ReChord — Feature, UI & Animation Inventory

> Source inspected: `https://github.com/dabestakoh/ReChord` (shallow-cloned to `/tmp/refs/ReChord`, release docs through `v1.33.0`, GPL-3.0).  
> Upstream foundation: **BitChord** (`kushagrasinghx/BitChord`). Design & behavioral inspirations preserved by ReChord: **Mochy Music** (`@realidkroo`, Vinyl/Poster concepts), **Auris** (`@OreoMuncher45`, Audio Fidelity UI/score, glass motion clock, startup optimization), and **usbdac** (`@johnneerdael`, Rust `usbdac-core` direct USB DAC driver v0.2.6).

---

## 1. Repository & Multi-Module Architecture

| Module / Path | Purpose |
|---|---|
| `app/` | Phone, tablet, DAP, and car Android client (`com.music.rechord` / `com.rechord.preview`) |
| `tv/` | Android TV / Google TV client (`com.music.rechord.tv` / `com.rechord.preview.tv`) |
| `wearos/` | Wear OS companion / watch speaker bridge |
| `shared/` | Multiplatform domain models, Equalizer presets/curves, PEQ, Smart AutoMix transition planning, enums (`PlayerEnums.kt`) |
| `sharedUi/` | Shared Compose UI (`jvmSharedMain`): all Now Playing skins (`VinylRecord.kt`, `TapeDeck.kt`, `SpeakerDriver.kt`, `AlternateNowPlaying.kt`, `PosterExpressiveLyrics.kt`, `TvPlayerSkins.kt`), motion engines, lyrics, queue, screens |
| `native/` | C++ JNI DSP/analysis (`audio_analysis.cpp`, `mel_spectrogram.cpp`, `tempo_analysis.cpp`, `vocal_spectrogram.cpp`, `loop_mix_renderer.cpp`, `ffmpeg_jni.cc`, `signalsmith-stretch`/`linear`) |
| `web/`, `backend/`, `rechord-api/`, `rechord-diagnostics-worker/` | Web companion, backend services, diagnostics worker |

**Key Playback Architecture (`PLAYBACK-ARCHITECTURE.md`):**
- Two `ExoPlayer` instances (`active` + `spare`) managed by `PlaybackService` with `SessionPlayer` facade.
- Pipeline: `controllers -> SessionPlayer -> PlaybackService -> ExoPlayers -> AudioCache / PlaybackStreamResolver -> extractor/decoder -> BitPerfectRoutingSink -> normal sink (effects) or exclusive output -> device`.
- Modular packages under `playback/`: `output/`, `audio/`, `audio/bitperfect/`, `player/`, `queue/`, `resolve/`, `recovery/`, `upgrade/`, `version/`, `cache/`, `progress/`, `library/` (Android Auto), `session/`, `presence/` (scrobbles/Discord), `lyrics/`, `diagnostics/`, `render/`.
- Strict threading: players/queue on main thread; stream resolver on Media3 loader thread; sinks/loudness/`SessionDsp.activeFilter` on audio/playback threads.

---

## 2. Now Playing Skins & Mochy Music Concepts

Enum `NowPlayingLayout` (`shared/.../PlayerEnums.kt`): **`DEFAULT`**, **`VINYL`**, **`POSTER`**, **`TAPE_DECK`**, **`SPEAKER`**.  
Deck helper predicates:
- `isDeck(layout)` = `VINYL | TAPE_DECK | SPEAKER` (built on the shared Vinyl frame).
- `deckHoldsStill(layout)` = `TAPE_DECK | SPEAKER` (stay stationary on swipe and play bespoke song-change animations instead of sliding).

### 2.1 Player Themes (per-skin, `PlayerTheme`)
Introduced/expanded in v1.33.0 — selectable **per skin**:
- **`DEFAULT`** — Artwork's own colors hung off bottom edge as a mesh.
- **`LEGACY`** — Four quantized drifting blobs behind the whole screen (v1.5 style).
- **`SIMPLE`** — Blurred cover across the entire screen (matching lyrics/queue).
- **`SOLID`** — Clean dark tinted studio backdrop (default for alternate skins; subtle 36% mesh on Poster).

### 2.2 Vinyl Skin (`VinylRecord.kt` — Mochy Music inspired)
- **Visual design & geometry (`RecordGeometry`):**
  - Cropped close-up disc in portrait (`RECORD_WIDTH_FRACTION = 0.703f`, `RECORD_HEIGHT_FRACTION = 0.446f`) and landscape (`wholeDisc = false`); or full whole disc + arm (`wholeDisc = true`) for previews/TV/wide landscape.
  - Real polar tonearm kinematics (`pivot`, `reach` = `1.24×` landscape/whole or `1.39×` portrait, `outer = 0.952r`, `inner = 0.565r`). Exact law-of-cosines angle solving maps track progress `0..1` to needle groove position (`angle(progress)`, `tip(progress)`, `fraction(angle)`).
  - Pre-baked **640×640 `ImageBitmap` wax texture cache** (`waxBitmapCache`, LRU size 10) for smooth 60/120fps rotation (`VINYL_SPIN_DEG_PER_SEC = 28f`).
  - Phase continuity across navigation/appearance editor via `lastRecordPhases` LRU map (size 8).
  - Remembered `lastVinylMaxDiscBottom` per stage size so opening from mini-player uses final radius on Frame 1 with zero mid-open texture redraw.
- **Customization (`VinylAppearance` — Vinyl Studio):**
  - **3 Color Modes (`VinylColorMode`):** `BLACK`, `ALBUM`, `CUSTOM` (primary + optional `secondaryColor`).
  - **16 Vinyl Finishes (`VinylFinish`):**
    1. `PLAIN`
    2. `TRANSLUCENT`
    3. `SMOKED`
    4. `MARBLED`
    5. `SWIRL`
    6. `GALAXY`
    7. `SPLATTER`
    8. `SPLIT`
    9. `COLOR_IN_COLOR`
    10. `SHIMMER`
    11. `METALLIC`
    12. `GLITTER`
    13. `PICTURE_DISC`
    14. `PINWHEEL`
    15. `TRI_COLOR`
    16. `GOLD_RECORD`
- **Interactions & Animations:**
  - Continuous spin while playing (coasts smoothly on pause unless `reduceAnimation`).
  - Interactive **tonearm scrubbing**: drag the arm across grooves to seek with haptic feedback and real-time groove fraction mapping.
  - Tonearm seats before spin starts on track load (`onNeedleSeated`).
  - Long-press top area opens layout picker (`openLayoutOnHold`).

### 2.3 Poster Skin (`AlternateNowPlaying.kt` + `PosterExpressiveLyrics.kt` — Mochy Music inspired)
- **Visual design:**
  - Concert-poster typography & full-bleed motion artwork (`CanvasArtworkPlayer`) with rim audio-reactive visualizer fed read-only by `PosterSpectrumTap`.
  - Subtle 36% mesh backdrop when using `SOLID` theme.
- **Expressive Poster Lyrics (`PosterExpressiveLyrics.kt`):**
  - Tight display typography: `lineHeight = size * 0.96f`, `letterSpacing = -0.035em`, `LineHeightStyle.Trim.Both`, `TextMotion.Animated`, min size `12sp`.
  - **Auto word-emphasis (`posterWordScales`):** selects the first shortest word (`length >= 3`) to scale up **`1.55×`**; scales down long words (`length >= 11` → `0.74×`, `length >= 9` → `0.86×`).
  - **Script-aware splitting (`posterSplitsIntoLetters`):** splits Latin, Greek, Cyrillic, Armenian, Georgian, and Hangul letter-by-letter; keeps joined/shaped scripts (Arabic, Devanagari, Thai, Han, Kana, etc.) whole to preserve ligatures.
  - **Syllable weight (`posterSungLength`):** Han/Hiragana/Katakana/Hangul syllables weighted **`3×`** a Latin letter for sweep timing.
  - **First-strong RTL detection (`posterIsRtlText`)** matching Mochy Music's RTL layout and sweep direction.
  - Cached title fit (`PosterTitleFitCache`) so recompositions never re-measure concert poster titles.
  - Multi-line interactive lyrics directly on the Poster canvas.
- **Rim Visualizer (`PosterSpectrumTap.kt`):**
  - Zero-copy volatile tap reading `HeardSpectrum` (`read(out)`, `readBass()`, `readVocalEnergy()` bands `5..16` ~300 Hz–3.4 kHz).
  - Never modifies PCM samples — preserves byte-exact DSP bypass & Bit-Perfect playback.
  - Automatically pauses FFT work when UI is backgrounded (`uiForeground = false`) unless `autoSyncActive` is true.

### 2.4 Tape Deck Skin (`TapeDeck.kt` — contributed by `@jomzxc`)
- **Geometry & layouts (`ReelsGeometry` / `ReelLayout`):**
  - `PORTRAIT` — Large diagonal reels cropped by screen edges; tape runs over 2 outer rollers + tension guide roller.
  - `CROPPED` — Landscape diagonal cropped reels with lower transport (rollers, magnetic head, foam pad, shield, tape sensor, capstan + pinch roller).
  - `STAGGERED` — Landscape whole reels on gentle diagonal (supply upper-left, take-up lower-right).
  - `LEVEL` — Landscape whole reels side-by-side level.
- **Physics & Tape Rendering:**
  - `WOUND_LAYERS = 28`, `REEL_HUB_FRACTION = 0.34f`, `REEL_CORE_FRACTION = 0.455f`, `REEL_FULL_FRACTION = 0.93f`, `TURNED_RINGS = 44` machined rings.
  - Constant tape speed simulation: `REEL_BASE_DEG_PER_SEC = 34f` (emptier reel rotates faster as radius shrinks).
  - Interactive **reel-scratch seeking**: 1 full turn seeks `50%` of song (`REEL_SEEK_PER_TURN = 0.5f`); horizontal drag > `1.3×` vertical slope swipes track (`SWIPE_SLOPE = 1.3f`).
  - **Reload animation on track change:** `RELOAD_MS = 2400f` (max frame step `34ms`); old reels slide out, title crossfades at `CAPTION_SWAP = 0.40f` (fade-in `0.3f`), new reels slide in from `(0.85w, 0.08h)`.
- **Customization (`TapeDeckAppearance`):**
  - **5 Metallic/Plastic Finishes (`ReelFinish`):** `ALUMINUM`, `BLACK`, `GOLD`, `CHROME`, `SMOKED`.
  - **3 Color Modes (`ReelColorMode`):** `NATURAL`, `ALBUM`, `CUSTOM`.
  - **2 Tape Colors (`TapeColor`):** `BROWN`, `BLACK`.
  - **3 Cover Fill Modes (`ReelCover`):** `CENTER` (supply hub), `WHOLE_REEL` (face with open tape windows), `FULL` (solid cover discs on both reels).

### 2.5 Speaker Skin (`SpeakerDriver.kt`)
- **Geometry:** Screws around frame (`-10°, 35°, 80°, 125°, 170°, 215°, 260°, 305°`), 14 ridges, surround `0.86r`, cone `0.72r`, dust cap `0.33r`.
- **Seek Arc (`SpeakerArc`):** Cropped close-up arc `20°..165°` (clears pull handle); full speaker arc `-140°..140°` (gap at bottom for timestamps).
- **Real-time Woofer Physics (`SpeakerSpring` & `SpeakerFollower`):**
  - Bass-reactive damped harmonic oscillator: `HZ = 9f`, `DAMPING = 0.5f`, `KICK_PUSH = 1.2f`, `KICK_VELOCITY = 14f`, excursion clamped `-0.7..1.4` (`CONE_TRAVEL = 0.07f`).
  - Center bezel screen follows slightly loosely (`5 Hz`, `SCREEN_TRAVEL = 0.045f`).
  - Organic idle breathing (`speakerBreath`: `0.13*sin(0.7ωt) + 0.06*sin(1.9ωt)`) + fallback beat (`118 BPM`) if live bass cannot be heard after `3s` (`UNHEARD_NS`).
- **Song-change swap:** `SWAP_MS = 820f` — screen darkens, cone draws in, new song kicks out.
- **Customization (`SpeakerAppearance`):**
  - **3 Cone Finishes (`SpeakerConeFinish`):** `PAPER`, `WOVEN`, `ALUMINUM`.
  - **3 Color Modes (`SpeakerColorMode`):** `GRAPHITE`, `ALBUM`, `CUSTOM`.
  - Toggles: `fullSpeaker` (whole vs close-up) and `moveWithMusic`.

### 2.6 Default Skin & Seekbar Styles
- **Seekbar styles (`SeekbarStyle`):** `CAPSULE`, `BOLD`, `CLASSIC`.
- Audio-first music video toggle (`MusicVideoPlayer.kt`) and Canvas motion artwork (`CanvasArtworkPlayer.kt`).
- **AutoMix cover/ambient binding (`AutoMixSkinBinding`):** seamlessly crossfades artwork frames, mesh ambient gradients, and Canvas videos across all skins during DJ transitions.

---

## 3. Bit-Perfect & Direct USB DAC Audio Engine

Documentation: `docs/BITPERFECT-ROUTING.md`.  
Code: `app/src/main/java/com/music/bitchord/playback/audio/bitperfect/`.

### 3.1 Direct USB Core (`usbdac` v0.2.6)
- Powered by Rust `usbdac-core` (`libusbdac.so`) behind `UsbdacSessionHost` + `UsbdacDirectTransport` (guarded by `UsbdacNativeGuard`).
- Supports **PCM up to 32-bit/384 kHz**, **Native DSD**, and **DoP (DSD over PCM)** passthrough (`audio/x-rechord-dsd`, `DsdPassthroughAudioRenderer`, `0x69` idle lead-in bytes).
- **Per-DAC customizable controls:**
  - **DSD over USB:** `Auto` (default: Native DSD if supported, else 176.4 kHz PCM) / `Native` / `DoP` / `PCM`.
  - **USB Compatibility Mode:** `Standard` (`VERIFIED_ONLY`) / `Extended` (`SOURCE_BACKED`, 222 ALSA quirks + legacy native DSD tables).
  - **USB Buffer Profile:** `Balanced` (default: 30 ms / 15 transfers + 500/1000 ms software ring) / `Low Latency` (250/500 ms ring) / `Low CPU` (28 ms / 7 transfers + 1000/1500 ms ring).
  - **Strict DAC Verification:** `Off` (default: tolerates unusable clock readback after successful set) / `On`.
  - **Sample rate switching:** `Keep DAC` (default: parks `DacSession` for instant rate switches; in-place flush for same-format seeks) / `Reconnect`.
  - **Lead-in silence:** Off / `0.5 s` (default) / `1 s` / `2 s`.
  - **USB software volume:** per-DAC toggle (starts no louder than hardware level; disables raw DSD in favor of PCM unless fixed volume approved).

### 3.2 Output Routing Matrix (`OutputRoutePlanner`, `OutputSupervisor`)
| Active Output | Setting | Exact Order | Converting Fallback (opt-in) |
|---|---|---|---|
| USB DAC (perm granted) | Direct USB | Direct USB → Android 14+ mixer → Direct PCM | Direct USB |
| USB DAC (no perm / unapproved fixed) | Direct USB | Android 14+ mixer → Direct PCM | none |
| USB DAC | Android USB (API 34+) | Android mixer → Direct PCM | Android mixer |
| Wired DAP output | Wired Auto | AAudio Exclusive (API 27+) → Direct PCM (API 29+) | AAudio → Direct PCM |
| Wired DAP output | Direct PCM (API 29+) | Direct PCM | Direct PCM |
| Wired DAP output | Standard | none | none |
| BT / Speaker / HDMI | any | none | none |

- **LG Quad DAC / DAP support:** `DeviceProfiles` encodes quirks; Android 10–11 float Direct PCM (`allowFloatDirectPcm`) enabled only on supporting DAPs, integer-only on LG Quad DAC (`LM-V500N`). Buffer stays `< 100 ms` (`90 ms` target) to avoid AOSP `FLAG_DEEP_BUFFER`, or `maxOf(2× min, 500 ms)` for large-min HALs like HiBy R4.
- **Volume safety & handback:**
  - Direct USB starts at `-40 dB` (40%) if no saved level exists. `HardwareVolumeWriter` retries failed writes at `150 / 400 / 1000 ms`.
  - On close while attached, uses `HandBack.RESTORE_ORIGINAL` (never forces `0.0 dB` which blasts FiiO BTR13/15/17 and Moondrop Dawn Pro).
  - One-time lower-only soft handoff to Android `STREAM_MUSIC` only when switching directly from Direct USB back to Android on the same DAC.
- **Recovery & Resilience:**
  - Watchdogs: `1.5 s` AudioTrack/AAudio, `2.5 s` Direct USB (`UsbProgressWatchdog`).
  - `UsbFailureClass` retries (`GONE`, `NOT_READY`, `CONTENTION`, `CLOCK`, `VOLUME`, `FORMAT`, `DENIED`, `OTHER`): up to 3 claims at `0.5s, 1s, 2s` (max 8/track within `7 s` budget). Two `NOT_READY`/`CLOCK` failures auto-escalate an undecided DAC to Extended mode.
  - `DacReturnWindow`: waits up to `3 s` (+`0.5 s` settle, `7 s` max silence) for a briefly disconnected USB DAC to return without pausing or blasting speaker.
  - `UsbdacWakeLock` + `UsbdacSilentKeepAlive` (checked every `5 s`).
  - `Output domain isolation`: disables Bit-Perfect during Android Auto projection, Chromecast, and Wear OS Watch Speaker.
- **In-memory vs Disk Diagnostics:**
  - `DacMemory` persists per-DAC volumes, driver, lead-in, rate switching, and non-Direct-USB failures. Positive-only Direct USB capabilities cached in `rechord_dac_capabilities`.
  - `LogPolicy` + `PlaybackTimeline` (300 lines/run, 3 rolling 64 KB files) + USB ring (120 lines, 32 KB cap, "no error, no log" rule).

---

## 4. Audio Fidelity Scoring (Auris-inspired)

File: `app/src/main/java/com/music/bitchord/playback/audio/AudioFidelity.kt`.  
Measures **decoded-PCM-to-DAC modification only** — source codec/bitrate/lossy compression never deduct points.

### 4.1 Score Deductions (Start = `100`, clamped `0..100`)
| Condition | Deduction |
|---|---|
| Bluetooth re-encodes PCM | `-12` |
| DAC required format conversion / narrowed PCM precision / output cannot preserve PCM precision | `-12` |
| Resampled (`sourceRateHz != outputRateHz`) | `-8` |
| USB frames lost (`lostFrames > 0`) | `-8` |
| DSD converted to PCM (decimation; Native DSD & DoP = `0`) | `-6` |
| Equalizer active | `-8` |
| Spatial audio / Simulated Dolby Atmos active | `-8` |
| Vocal cut active | `-8` |
| JamesDSP active | `-8` |
| Speed & Pitch active | `-8` |
| Loudness normalization active | `-4` |
| *Volume below 100% (Direct USB / hardware / software gain)* | **`0` (no deduction)** |

### 4.2 Grades, Output Pills & Verification Tiers
- **Verification enum:** `VERIFIED` (exact dedicated transport, matched rate & lossless depth, zero deductions, DSP bypassed/empty), `UNVERIFIED` (no known alteration, insufficient endpoint proof), `MODIFIED` (deductions > 0).
- **Top-level Grade Strings:**
  - `Bit-Perfect` (verified dedicated mixer-bypassing path)
  - `Direct Output` (`DIRECT_UNVERIFIED` with 0 deductions)
  - `Original Quality` (PCM preserved on standard Android output)
  - `Checking Output` (opening USB / silent intro grace window)
  - Fallback score bands when modified: `>= 90` **Reference**, `>= 72` **High fidelity**, `>= 55` **Mixed path**, `>= 35` **Processed**, `< 35` **Heavily processed**.
- **Output Pill Labels (≤ 16 chars):** `Direct USB`, `Native DSD`, `USB DoP`, `Android 14+ USB`, `AAudio Exclusive`, `Direct PCM`, `USB Audio`, `Wired Hi-Res`, `HDMI Hi-Res`, `Bluetooth`, `Converted`, `Standard Output`, `Modified`.

---

## 5. Equalizer, ReplayGain & DSP

- **12-Band Graphic EQ (`EqualizerPreset.kt`):**
  - Centre frequencies: **`31, 62, 125, 250, 500, 1k, 2k, 4k, 6k, 8k, 12k, 16k Hz`** + manual preamp.
  - **16 built-in presets + Custom:** `FLAT`, `ACOUSTIC`, `BASS_BOOST`, `BASS_CUT`, `VOCAL`, `TREBLE_BOOST`, `TREBLE_CUT`, `LOUDNESS`, `SPOKEN_WORD`, `ELECTRONIC`, `ROCK`, `HIP_HOP`, `JAZZ`, `CLASSICAL`, `SMALL_SPEAKERS`, `LATE_NIGHT`, `CUSTOM`.
  - User-saved `CustomEqualizerPreset` (id, name, bandsDb, preampDb) with curve auto-matching (`< 0.05 dB` tolerance).
- **Parametric EQ (`PeqProfile.kt`), `PeakLimiter.kt`, `EqualizerCurve.kt`**.
- **ReplayGain (`ReplayGainStore.kt`)** and DSP bypass support.
- **Audio Quality Tiers (`AudioQuality`):**
  - `LOW` (`~64 kbps`, 29 MB/hr)
  - `MEDIUM` (`~171 kbps Opus`, 77 MB/hr)
  - `HIGH` (up to `320 kbps` via JioSaavn + YT fallback, 144 MB/hr)
  - `LOSSLESS` (add-ons, bit-exact where available, 300+ MB/hr)
- **Direct Source Stream** enabled by default (v1.33.0) for high-res add-ons (Qobuz, TIDAL, etc.) + seamless quality upgrade (`QualityUpgradeController.kt`).
- **AutoMix / Crossfade (`CrossfadeController.kt`):** DJ beat-matched cue-point blending, dual-player standby transfer (`StandbyQueueTransfer.kt`), native tempo/mel/vocal spectrogram analysis.

---

## 6. Local Hi-Res Library, Jellyfin & Downloads

- **Multi-folder indexing** across internal storage, SD cards, and USB drives (`LocalStorageVolumes.kt`, `LocalFolderPickerDialog.kt`, `LocalMusicHub.kt`).
- **Formats:** AIFF, MKA, ALAC, FLAC, DSD, standard lossy formats.
- **`.cue` sheet splitting** (liked keys support `localUri#start:end`).
- **Multi-value genre splitting**, `.m3u8` / `.pls` playlist import & recovery.
- **Safe atomic tag editing** (`LocalTagWriter.kt`, `LocalTagStorage.kt`, `LocalTagEditorDialog.kt`, `LocalBatchTagEditorDialog.kt`, contributed by `@OwPor` & extended international/legacy tag support in v1.33.0).
- **Duplicate song finder** (`LocalDuplicateSongsDialog.kt`), fast letter index scrubber (`LocalLetterIndex.kt`), local song info sheet (`LocalSongInfoSheet.kt`).
- **Personal server streaming:** **Jellyfin** (`JellyfinCoilAuth`), **SMB** (`SmbCoverFetcher`), and **WebDAV** (`WebDavCoilAuth`).
- **Downloads:** custom download templates (`DownloadManagerSheet.kt`, `DownloadSettingsUi.kt`), embedded lyrics tagging (`LyricsTag.kt`), offline playlists (`OfflinePlaylists.kt`).

---

## 7. Lyrics Engine, Translation & Auto-Sync

- **5 Lyrics Styles (`LyricsStyle`):**
  - `DEFAULT` (`rises = true, blooms = true, shimmers = false`)
  - `MOTION` (`rises = true, blooms = true, shimmers = false`)
  - `WAVE` (`rises = false, blooms = true, shimmers = true`)
  - `LIFT` (`rises = true, blooms = false, shimmers = false`)
  - `PLAIN` (`rises = false, blooms = false, shimmers = false`)
- **Translation Pipeline (`LyricsTranslation.kt`, `docs/LYRICS_TRANSLATION.md`):**
  - Auto-translate following `AppCompatDelegate.getApplicationLocales()`, auto-romanize, swap translated lyrics, compact current-lyric strip stays synced with chosen language.
  - Batched up to `3,500 chars` with private-use delimiters, max 2 concurrent requests, `12 s` deadline.
  - Projects original character progress onto translated text for word-synced sweep + RTL support.
  - **Particle reveal transition:** `540 ms`, up to 18 particles/voice drifting from glyph positions, draw-phase-only clock, disabled under **Reduce animations**.
  - Two-level cache: 12 entries in-memory + GZIP JSON in `cacheDir` (2 MiB LRU cap, SHA-256 keyed).
- **One-Tap Lyrics Auto-Sync (`LyricsAutoSyncEngine.kt`):**
  - Listens read-only to live vocal-band energy (`~300 Hz–3.4 kHz`, bands `5..16`) via `PosterSpectrumTap` for `6.0 s` (`150 frames × 40 ms`).
  - Z-score normalized cross-correlation of both vocal presence **and** vocal onsets (`positive Δenergy`) against expected lyric intervals across `MIN_LYRICS_OFFSET_MS..MAX_LYRICS_OFFSET_MS`.
  - Snaps winning offset to nearest **`50 ms`** increment and persists per-song.
- **Global & Per-Song Offset** (contributed by `@MaeSantos`).
- **Embedded & Local Lyrics:** `EmbeddedLyrics.kt`, `LocalLyricsSaver.kt`, `SaveLocalLyricsDialog.kt`, `LyricsSourcesDialog.kt`.
- **Unlocked Share Cards & Video Exports:** `LyricsShareCard.kt`, `LyricsShareVideo.kt`, `AndroidLyricsShareSheet.kt`.

---

## 8. Startup & Rendering Performance Optimizations

1. **Early SharedPreferences pre-warm** (`BitChordApplication.kt`): touches 8 prefs files (`bitchord_auth`, `bitchord_auth_plain`, `bitchord_settings`, `bitchord_last_played`, `bitchord_bounded_context`, `bitchord_listen_together`, `bitchord_original_versions`, `audio_cache_state`) before first dependent read (adapted from Auris).
2. **Parallel `AuthStore` initialization:** `FutureTask` spawned on dedicated `startup-auth` thread during `onCreate()`, joined only when needed.
3. **AGSL Shader Pre-Compilation (`GlassShaderWarmup.kt`):** on API 33+, compiles `RoundedRectRefractionShaderString`, `RoundedRectRefractionWithDispersionShaderString`, `DefaultHighlightShaderString`, and `AmbientHighlightShaderString` on a low-priority daemon thread (`glass-shader-warmup`) to eliminate first-frame jank.
4. **Navigation & Scroll Glass Freeze Clock (`GlassMotion.kt`):** monotonic unobservable clock freezes Liquid Glass backdrop captures for up to **`500 ms`** during navigation/scroll (separate `GlassMotion.nav` and `GlassMotion.scroll` clocks) without triggering Compose recompositions.
5. **Compose Adaptive Refresh Rate Disabled:** `ComposeUiFlags.isAdaptiveRefreshRateEnabled = false` prevents per-frame Samsung View stack-walk logging and lets `MainActivity.applyPerformanceMode` manage refresh rate cleanly.
6. **Release Logging Stripped:** `Media3` `LOG_LEVEL_OFF`, `java.util.logging` reset to `OFF`, `slf4j` set to `ERROR`.
7. **Baseline Profile (`app/src/main/baseline-prof.txt`)** + lazy `WorkManager` initialization.
8. **Tab State Preservation & Low-RAM Trimming (v1.33.0):** preserves scroll/pages/search results across tabs and frees inactive tab memory on low RAM.

---

## 9. Animations, Springs & Transitions Inventory

| Component | File | Parameters / Physics |
|---|---|---|
| **Player Sheet Open/Close** | `PlayerSheetMotion.kt` | Critically damped spring (`DampingRatioNoBouncy`, **`stiffness = 195f`**, ~`0.45 s` response, `visibilityThreshold = 0.5px`). Passes touches through (`FLAG_NOT_TOUCHABLE`) immediately on close; suppresses window exit animation (`WINDOW_ENTER_MS = 600ms`); waits 1 frame (`withFrameNanos`) before starting t=0 so Dialog mount doesn't cause frame jump. |
| **Play / Pause Morph Glyph** | `PlayerPlayPauseMotion.kt` | Vector contour morph splitting triangle into two pause bars (`OutlineSamples = 1024`, `OuterChainSamples = 256`, cached in `ConcurrentHashMap`). Morph spring: `DampingRatioLowBouncy`, `StiffnessLow`. Pinch-pulse: dip to `0.12f` (`stiffness = 2500f`, `damping = 1f`), return at `<= 0.03f` remaining with `stiffness = 322f`, `damping = 0.68f`. Press circle min hold `85 ms`. |
| **Skip Next/Prev Conveyor** | `PlayerSkipMotion.kt` | `600 ms` Hermite conveyor (`FrontGone = 0.35`, `NewOnset = 0.28`, `Settled = 0.90`). Front triangle shrinks/fades, back triangle translates to front slot, new triangle grows into back slot. Zero per-frame Path allocations. Press circle: `1.7×` glyph diameter, `0.08f` alpha, `45 ms` in / `125 ms` hold / `100 ms` out. |
| **Lyrics Translation Particles** | `LyricsTranslation.kt` / `NowPlayingScreen.kt` | `540 ms`, up to 18 particles/voice, draw-phase only, skipped when `reduceAnimation = true`. |
| **Vinyl Tonearm & Disc** | `VinylRecord.kt` | `28 deg/s` rotation, coast on pause, polar law-of-cosines groove tracking, tonearm seat gate. |
| **Tape Deck Reload** | `TapeDeck.kt` | `2400 ms` reload sequence, `CAPTION_SWAP = 0.40`, `CAPTION_FADE_IN = 0.30`, `34 deg/s` base reel speed. |
| **Speaker Woofer Physics** | `SpeakerDriver.kt` | `9 Hz / 0.5 damping` cone spring, `5 Hz` bezel follower, `820 ms` track-swap kick, `118 BPM` fallback beat. |
| **Glass Motion Freeze** | `GlassMotion.kt` | `500 ms` monotonic freeze window for nav & scroll backdrop reuse. |

---

## 10. Adaptive Layouts, Icons & Platform Reach

- **Adaptive Form Factors:** Phone (portrait & landscape), Tablet, DAP (HiBy R4, LG Quad DAC, etc.), **Android TV / Google TV** (`TvVinylTurntableStage`, `TvTapeDeckStage`, `TvSpeakerStage`, Poster interactive lyrics on TV), **Android Auto** browse tree, **Chromecast**, and **Wear OS** companion + watch speaker.
- **Home-Screen App Icons (`AppIcon.kt`):** **23** launcher `<activity-alias>` entries (`Default`, `Monochrome`, plus **21** glass/neon variants across Apple squircle, Samsung squircle, and Pixel circle shapes: `LiquidGlass*`, `SamsungGlass*`, `PixelGlass*`, `Neon{Silver,Cyan,Violet}`, `SamsungNeon*`, `PixelNeon*`). Enabled-before-disabled switching ensures launcher entry is never missing.
- **Queue & Discovery:** Familiar / Discovery Autoplay, Spotify playlist sync/import, Listen Together party mode, Replay / Year-in-Review stories & posters (`ui/replay/`), Discord Rich Presence, scrobbling.
- **UI Components:** Floating liquid-glass bottom nav bar (`GlassNavBar.kt`, `FloatingBottomBar.kt`), iOS-style menus/switches (`IosMenu.kt`, `IosSwitch.kt`), held context menus (`HeldContextMenu.kt`), continuous corner shapes (`ContinuousCornerShape.kt`), DAC Volume HUD (`DacVolumeHud.kt`), QR code sharing (`QrCode.kt`), Drive backup & cross-fork local backups.
