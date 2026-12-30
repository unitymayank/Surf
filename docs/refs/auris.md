# Auris — Feature, Architecture & UI/Animation Inventory

> **Repository:** `https://github.com/OreoMuncher45/Auris` (shallow-cloned to `/tmp/refs/Auris`)
> **Base:** Community fork of BitChord (`kushagrasinghx/BitChord`)
> **License:** GPL-3.0
> **Inspected Version:** `app/build.gradle.kts` reports `versionName = "2.2.13"`, `versionCode = 75` (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 26`).
> **Note on README vs. source tree:** `README.md` references release `2.2.17` (`versionCode 79`, package `com.dev.bitchord`) and lists three items **not present in this cloned source tree**: (1) **AI badge with strict mode** (flags/skips AI-generated uploads), (2) **Customisation hub** colour pinning for buttons/seekbar/text/lyrics (automatic ink from artwork average color), and (3) a Customisation toggle for moving **Replay** into Library. Those are noted below as README-only references so Surf can decide whether to implement them independently.

---

## 1. Module & Tech Stack Architecture

- **Gradle Modules:** `:app` (Android), `:shared` (KMP common/JVM data, lyrics, Flow, Innertube, Kizzy Discord RPC), `:sharedUi` (Compose Multiplatform player/home/explore/library/search UI), `:desktopApp` (upstream desktop target, unused by Auris Android builds), `backend/` (Go Listen Together party server, upstream).
- **Flavors & Build Types:** `dev` (`com.dev.bitchord`, "BitChord Next") and `prod` (`com.music.bitchord`); `debug`, `release` (R8 `isMinifyEnabled = true`, `-dontobfuscate`), and `benchmark` (release settings + debug signing + `.benchmark` suffix for realistic startup profiling).
- **ABI Splits:** `armeabi-v7a`, `arm64-v8a`, `x86_64`, plus `universal`.
- **Key Dependencies:**
  - Compose BOM `2024.12.01` + `foundation:1.10.0` (for `OverscrollFactory` in `IosOverscroll`).
  - Media3 `1.11.0` (`exoplayer`, `session`, `common`, `datasource-okhttp`, `exoplayer-hls`, `exoplayer-dash`).
  - Vendored **FFmpeg Audio Decoder** (`androidx.media3.decoder.ffmpeg.*` + `libffmpegJNI.so` built from `librempeg`) supporting ALAC, AC-4, E-AC-3/AC-3 (Dolby Atmos music), TrueHD, and DTS.
  - Native **DSD/DST** (`app/src/main/cpp/dsd/`): `dsd_decimator.cpp` + LGPL DST decoder (`DsdExtractor`, `DsdDecoders`, `DsdFormat`).
  - Native **Audio Analyzer** (`native/analyzer/` + `app/src/main/cpp/jni/`): mel spectrogram, tempo analysis, vocal spectrogram, resampler.
  - **ONNX Runtime Android** `1.28.0` for Automix on-device beat/downbeat tracking (*Beat This!* model).
  - **Coil 3** `3.0.4` + `palette-ktx:1.0.0` for image loading and artwork color extraction.
  - **Haze** `1.3.1` (`haze`, `haze-materials`) for frosted glass / progressive blur (with scrim fallback below API 31).
  - **Ktor** `3.5.2` + `kotlinx.serialization-json:1.11.0` + `ktor-client-websockets` (Innertube & Discord Gateway).
  - **InnerTubeX** `v0.7.0` + stripped **NewPipeExtractor** `v0.26.3` (custom patched `Utils.class`, original stripped from jar at build time to avoid D8 duplicate class errors) + Rhino `1.8.1`.
  - **QuickJS** (`quickjs-kt-android:1.0.14`) for JS source module plugins.
  - **SMBJ** `0.15.0` for SMB2/3 LAN shares.
  - **Google Cast** (`play-services-cast-framework:22.2.0`, `mediarouter:1.8.1`).
  - **ZXing core** `3.5.3` for custom-rendered Listen Together party invite QR codes.
  - **compose-richtext** `0.20.0` for release-notes Markdown inside Haze dialogs.
  - **security-crypto** `1.1.0-alpha06` (`EncryptedPrefs` for auth/tokens/source registry).
- **Localization:** 17+ `values-*` locale folders (`de`, `es`, `fr`, `he`, `hi`, `id`, `it`, `ja`, `pl`, `pt`, `ru`, `th`, `tr`, `vi`, `zh`, plus default `en`).

---

## 2. Startup Optimizations

1. **AGSL Shader Pre-Warmup (`GlassShaderWarmup.kt`):**
   - Called from `BitChordApplication.onCreate()` before any Activity window exists.
   - Spawns a single background thread (`glass-shader-warmup`) at `Process.THREAD_PRIORITY_BACKGROUND`.
   - API 33+ only (`isRuntimeShaderSupported()`); non-fatal fallback to lazy compile per shader.
   - Compiles all 5 AGSL shaders via `RuntimeShaderCacheImpl` and sets dummy uniforms (acts as a startup smoke test against uniform drift):
     - `Refraction` (`RoundedRectRefractionShaderString`)
     - `RefractionWithDispersion` (`RoundedRectRefractionWithDispersionShaderString`)
     - `MultiRefraction` (`MultiRefractionShaderString`, 8-slot uniform arrays)
     - `Default` (`DefaultHighlightShaderString`)
     - `Ambient` (`AmbientHighlightShaderString`)
2. **Parallel Background Init (`startup-init` thread in `BitChordApplication.onCreate()`):**
   - Runs `SourceRegistry.init()`, `AndroidStreamHooks.initInnerTubeX()`, `CanvasCache.init()`, and 24-hour stale temp-file cleanup (`tagging-*`, `manifest-*`, `webdav-upload*`, `*.tmp`) off the main thread.
   - Started **after** `AuthStore(this)` to avoid two threads racing to create the Android Keystore master key.
   - Joined before `onCreate()` returns so downstream callers never see half-open stores.
3. **Cache Invalidation on Version Upgrade:**
   - `AppSettings.consumeVersionUpdate(BuildConfig.VERSION_CODE)` clears `AudioCache` and Coil memory+disk caches on first launch of a higher `versionCode`.
4. **R8 Optimization Without Obfuscation:**
   - `release` enables R8 (`isMinifyEnabled = true`, `-dontobfuscate`) specifically to optimize Compose, Media3, and coroutines; JNI/JS/reflection libraries are kept whole.
5. **Debug Pre-Verification (`verifyDevInstall` Gradle task):**
   - Runs `cmd package compile -m verify -f com.dev.bitchord` automatically after `installDevDebug`, eliminating ~2s of cold-start runtime class verification on debug installs.
6. **Coil Custom `ImageLoader`:**
   - Explicit 20% RAM memory cache + 100 MB disk cache at `cacheDir/image_cache` (overriding Coil's 2% free-space default).
   - 200ms crossfade; custom `WebDavCoilAuth` and `SmbCoverFetcher.Factory` components.

---

## 3. Honest Lossless Numbers, Telemetry & Audio Pipeline UI

> Note: Auris does **not** use a numeric 0–100 "Audio Fidelity score"; instead it implements a strict **measurement-only provenance & quality tier system** (`NerdStats.kt`, `MeasuredBitrate.kt`, `AudioPipelineDialog.kt`).

### 3.1 Provenance Levels (`TelemetryProvenance`)
- `AUTHORITATIVE` — confirmed directly by source/hardware.
- `MEASURED` — read from decoder `Format` / `MediaExtractor` / byte accumulator.
- `DERIVED` — computed (e.g., `sizeBytes / durationMs`).
- `UNKNOWN` — withheld rather than guessed.

### 3.2 Quality Classification Rules (`NerdStats.Snapshot`)
- **Decoder-Only Verdict:** The "Lossless" badge is **never** gated on `claimed` (what a source promised); only on the decoder's actual `mimeType`:
  - `isLossless`: `mimeType` ends with `flac`, `alac`, `raw` (WAV/PCM), or starts with `audio/dsd`.
  - `isDolbyAtmos`: `eac3-joc` or `eac3` (deliberately distinct from lossless).
  - `isHiRes`: `isLossless && (bitDepth > 16 || sampleRateHz > 48_000)`.
  - `isHiQuality`: `!isLossless && bitrateKbps >= 256` (`HI_QUALITY_KBPS`).
  - `isMediumQuality`: `!isLossless && bitrateKbps in 81..255`.
  - `isLowQuality`: `!isLossless && bitrateKbps in 1..80` (`LOW_QUALITY_MAX_KBPS`).
- **Downgrade Detection (`downgraded`):** True only when both `claimed` and measured values exist and `sampleRateHz < claimed.sampleRateHz` or `bitDepth < claimed.bitDepth`.
- **Displayed Bitrate (`displayBitrateKbps()`):**
  - Lossless (non-DSD): prints **PCM throughput** (`sampleRate * bitDepth * channels / 1000`, e.g., `1411 kbps` for 16/44.1, `4608 kbps` for 24/96) — never compressed container rate.
  - DSD: exact format rate (`1 bit × 2.8224 MHz × 2 ch`), formatted via `megahertzLabel()` (`2.8224 MHz`).
  - Lossy: encoded bitrate.
- **Measured Encoded Bitrate (`MeasuredBitrateMeter`):**
  - Tracks bytes loaded vs. **media span** (`DEFAULT_MIN_SPAN_MEDIA_MS = 5_000ms`, seek-proof, capped at `MAX_SPAN_PER_LOAD_MS = 600_000ms`) with **played-time** fallback (`DEFAULT_MIN_PLAYED_MS = 10_000ms`, speed cap `4x` wall time).
  - Requires `DEFAULT_MIN_BYTES = 50_000` bytes before emitting; `MAX_TRACKED = 16` LRU tracks.
  - `ContainerBitrate.isPlausibleEncodedBitrate()`: rejects container claims ≥ 9/10 of PCM master rate (`MAX_KBPS = 50_000`).
- **Lossless Race Tracking:** Atomic `StateFlow.update` on `NerdStats.racingLossless` set so concurrent read-ahead upgrades never overwrite the active track's "looking for a better copy" indicator.
- **Per-Host Refusal Tracking:** Records HTTP refusal messages (max 160 chars, `REFUSAL_TTL_MS = 15 min`, max 64 entries) so Sources screen displays real refusal reasons instead of silent fallbacks.
- **Session Reset:** `forgetLastSession()` clears all measured/declared/source state when `PlaybackService` is destroyed so stale "Lossless" badges never bleed across sessions.

### 3.3 Audio Pipeline Inspection Dialog (`AudioPipelineDialog.kt`)
- Frosted dark-palette card opened from `AudioOutputSheet`.
- Shows live 5-stage chain: **Track Info → Decoder → Resampler → DSP → Output Device**.
- **Animated Signal Flow:** While playing (and when `ANIMATOR_DURATION_SCALE != 0f`), draws a continuous pulsing line (`Animatable` 0→1 over `2400ms` linear loop) between stage icon centers on an isolated `graphicsLayer` with stage activation glow within `24dp` radius. Fade in `450ms LinearOutSlowInEasing` / fade out `320ms FastOutLinearInEasing`.
- **Bit-Exact Verdict (`bitExactVerdict`):** Reports the *first* breaking stage in order:
  1. `"No — DSD converted to PCM"`
  2. `"No — loudness normalization"`
  3. `"No — equalizer"`
  4. `"No — spatial audio"`
  5. `"Yes (<detail>)"` (if `outputExact`)
  6. `"No — <detail | converted downstream>"`

---

## 4. Playback, Sources & YTM Features

- **Multi-Source Priority Ranking:** Addons first → JioSaavn (opt-in) → YouTube Music fallback (`SourceResolver`, `SourceRegistry`, `AddonSource`, `HiresDirectSource`, `HiResMonochromeBackend`, `TidalSource`, `JioSaavnSource`, `ModuleSource`, `YouTubeSource`).
- **JS Module Plugins:** Sandboxed `QuickJsExecutor` VM (`SpineModule`, `ModuleManager`, `ModuleIndex`, `SharedCalls`).
- **YouTube Music / Innertube:** `Innertube`, `InnertubeParser`, `InnerTubeXResolver`, `PlayerClient`, `StreamResolver`, `PoTokenGenerator`/`PoTokenWebView`, `PlaybackTracker`, multi-account & brand-channel session switching (`AccountSessions`, `AccountChannelDialog`, `AccountProfileSelector`).
- **Remote Self-Hosted Libraries:**
  - **WebDAV** (`WebDavClient`, `WebDavRepository`, `WebDavCoilAuth`, `WebDavUploads`, `WebDavUploadNotifications`).
  - **SMB2/3 LAN Shares** (`SmbClient`, `SmbConfig`, `SmbConnection`, `SmbDataSource`, `SmbCoverFetcher`, `SmbRepository`).
- **Local Music:** `LocalMediaRepository`, SAF folder picker, sort/view modes, non-music audio filter.
- **Spotify Library Import:** `SpotifyImporter`, `SpotifyLibrary`, `SpotifyCanvasAuthScreen`, `LocalPlaylistStore`.
- **Flow (Endless Personal Mix, `FlowEngine.kt` & `FlowScreen.kt`):**
  - Unlocks at 16 favorites; survives restarts via `FlowStore`.
  - Refreshes hourly; never autoplays until user taps Play.
  - Pure scoring function combining: favorites (`+4.0`), recency history rank scaled by `memory` slider (`(1 - min(rank,20)/22) * (0.4 + 2.4 * memory)`), skips (`>=2` demotes `-2.0`, `>=3` excludes), discovery slider (fresh tracks boost + hard pool gates at `<=0.15` personal-only and `>=0.85` adventurous-only), mood genre hints (`+1.5` genre, `+0.5` title/artist).
  - Artist interleaving (avoids >2 same-artist tracks in a row); bans, dislikes, excluded genres.
  - **Flow Tuner:** Draft mood/sliders/genre chips applied atomically with one rebuild; Save Flow to playlist; rotating seed top-ups (`INITIAL_TRACKS = 50`, `TOPUP_TRACKS = 10`).
- **Automix V2 & Smart Transitions:**
  - On-device ONNX *Beat This!* beat/downbeat tracking + native C++ mel/vocal spectrograms (`TrackAnalyzer`, `BeatTracker`, `VocalTracker`, `AnalysisStore`).
  - Performance modes (`AutomixPerformanceMode`), engine selector (`V2` default), beat locking, entrance rescoring, vocal gating, `TransitionFilterProcessor`, `CrossfadeController` (`0..12s`), `VersionAudioAligner` (`smartVersionAlignment`).
- **Quality Upgrade Mid-Track:** Races lossless addons against YouTube resolve; swaps seamlessly on upgrade with revert + cache-tag isolation (`QualityUpgrade`, `StreamChoice`, `OriginalVersion`).
- **Listen Together (Jam Parties):** WebSocket sync via Go backend, 6-char room code, custom ZXing QR code invite, deep links (`JamInviteLink`), `PartySync`, `PartyPersonalQueueStash`, `PartyServerEditor`, members sheet.
- **Google Cast:** Custom `CastPlayback` / `CastController` resolving `bitchord://` URIs before handing to Cast receiver.
- **Scrobbling & Presence:**
  - **Last.fm** (optional keys from `local.properties`, configurable endpoint, min duration/delay percent/delay seconds, primary artist only, Now Playing).
  - **ListenBrainz** (token, primary artist only).
  - **Discord Rich Presence** (`KizzyRPC` WebSocket gateway, custom status/activity type/name, up to 2 custom buttons, optional honest audio quality readout via `DiscordAudioQuality`).
- **Replay (Listening Stats):** `ListeningStats`, `ListeningRecorder`, `ArtistFacts` (genres), `ReplayScreen`, `ReplayStories`, `ReplayPoster`, `ReplayShareSheet`, JSON `Backup.kt`.
- **Android Home Widget:** `MediaWidget`, `MediaWidgetPill`, `MediaWidgetArt`, `MediaWidgetActions`, `MediaWidgetSnapshot`.
- **Auto-Update Checker:** `AppUpdateChecker` + `UpdateAvailableDialog` with pure-Compose Markdown release notes.

---

## 5. Audio Engine, Output Routing & EQ / DSP

- **Canonical Float32 In-Place DSP Chain (`DspChain.kt`):**
  ```
  AudioBlock(Float32) -> VocalCutProcessor (Sing) -> SpatialAudioProcessor
    -> EqualizerProcessor -> TransitionFilterProcessor -> LoudnessProcessor
    -> AudioBlock(Float32)
  ```
  Every stage **self-bypasses** without touching samples when disabled, preserving bit-exact 16/24-bit integer round-trips via `PcmBoundary`.
- **10-Band Parametric Equalizer (`EqualizerProcessor.kt`):**
  - Two-integrator trapezoidal **State-Variable Filters (SVF)** with bilinear transform & frequency pre-warping (decouples frequency from Q, stable under live dragging).
  - Bands 0 & 9 are shelves (60 Hz / 14 kHz, shared with Bass/Treble tone controls); bands 1–8 are peaking bells.
  - Sub-block parameter **gliding** (`GLIDE_FRAMES`) prevents clicks/transients on preset switches or disabling (glides smoothly to flat).
  - Denormal flushing, preamp, stereo L/R balance (disabled on mono), Dynamic XY tone pad + Classic modes, preset selector.
- **Sing (Karaoke Vocal Cut, `SingMethod.kt`):**
  - Three selectable engines sharing one slider (`singLevel`):
    1. `ORIGINAL` — full-spectrum center cut with makeup gain (zero phase shift).
    2. `BAND_LIMITED` — 150 Hz–10 kHz cut with transient bypass.
    3. `VOICE_GATE` (default) — true bandpass mid split, gradual crest trigger, voice-activity gate (leaves instrumental solos untouched), side makeup gain.
- **Spatial Audio (`SpatialAudioProcessor.kt`):** Headroom-preserving Float32 processor.
- **Loudness Normalization (`LoudnessProcessor.kt`):** Last stage in chain (per-sink so crossfade tracks level independently), includes limiter, option to disable on phone speaker (`loudnessOffOnSpeaker`).
- **Transition Filter (`TransitionFilterProcessor.kt`):** Used by Automix transitions.
- **Output Routing & Hi-Res Policy:**
  - `OutputPcmMode` (`PCM_16` / `FLOAT_32`); **Route-aware policy (`AudioOutputPolicy.kt`)**: phone speaker capped at 16-bit (avoids OEM mixer distortion & Samsung `c2.sec.flac.decoder` / `omx.sec.*flac*` float timestamp bugs); external routes (USB/BT/Wired/HDMI) allowed Float32 when advertised.
  - **AAudio explicitly rejected (`AAudioEvaluation.kt`):** `snd-usb-audio` lacks MMAP, so AAudio silently falls back to SHARED AudioFlinger mixer. Uses `PrecisionAudioSink` + Android 13+ `DirectAudioProbe` + `OutputNegotiator` + `DefaultAudioSink` + isolated `UsbDirectManager` instead.
  - **Bluetooth codec tracker:** `BluetoothAudioTracker`.
  - **Dolby Atmos toggle:** `dolbyAtmos` + device capability check (`DeviceCodecs.playsDolbyAtmos`).
  - **Skip Silence**, **Playback Speed** (`playbackSpeed`), **Sleep Timer** (`SleepTimer`).

---

## 6. Lyrics Engine, Translation & Share Cards

- **15 Active + 2 Hidden Providers (`LyricsSource.kt`, user-reorderable & toggleable):**
  - **Word/Syllable-Synced:** `LRC_RED` (lrc.red, default #1), `BINI_LYRICS`, `BETTER_LYRICS`, `BETTER_LYRICS_PORTATO` (QQ Music karaoke), `PAXSENIX`, `PAXSENIX_MUSIXMATCH` (API key), `LYRICS_PLUS` (community mirrors), `UNISON` (listener-contributed).
  - **Line-Synced / Plain:** `PAXSENIX_SPOTIFY` (API key), `YOUTUBE_TRANSCRIPT`, `YOUTUBE_MUSIC`, `KUGOU`, `LRCLIB`, `MUSIXMATCH`, `GENIUS`.
  - **Hidden (retained in code, disabled in UI):** `SIMP_MUSIC`, `MEGALOBIZ`.
- **Formats & Processing:** TTML (`TtmlLyrics`), Enhanced LRC (`EnhancedLrc`), LRC writer (`LrcWriter`), embedded lyrics tags (`EmbeddedLyrics`), background vocals (`BackgroundVocals`), syllable runs (`SyllableRuns`), instrumental gaps (`LyricGaps`), section labels (`LyricSections`), timing alignment (`LyricAlignments`), per-track timing offset (`LyricsOffsetSheet`).
- **Syllable-Sync Priority Toggle:** `prioritizeSyllableSync`.
- **Lyrics Translation (`LyricsTranslation.kt`, `docs/LYRICS_TRANSLATION.md`):**
  - Follows app locale (`AppCompatDelegate.getApplicationLocales()`); normalizes legacy aliases (`iw`→`he`, `in`→`id`).
  - Batches text slots up to 3,500 chars with private-use delimiters; max 2 concurrent requests; 12s deadline; skips blank instrumental lines.
  - Projects original character progress onto translated text so word-synced sweep & vocal bloom follow original holds/pauses.
  - **540ms particle swap transition:** up to 18 particles/voice drifting from cached glyph positions, single draw-phase animation clock, RTL-aware reveal/glow, disabled under Reduce Animations.
- **Lyrics Share Card:** `AndroidLyricsShareSheet`, `LyricsShareCard`, `LyricsShare`.
- **Focus & Clock:** `LyricClock`, `LyricFocus`, `LyricsControlsGesture` (tested in `sharedUi/src/jvmTest`).

---

## 7. UI, Themes, Skins, Animations & Transitions

- **Two Full UI Modes (`AppUi`):**
  1. **BitChord Modern UI** (Apple Music-inspired): full-bleed Now Playing, seeded dynamic `ArtworkPalette`, animated `ArtworkMeshBackdrop` / `MeshGradient` (plus `legacyMeshGradient` toggle), motion artwork (`CanvasArtworkPlayer` via HLS from Apple Music, Spotify, Tidal, Community caches).
  2. **Classipod (iPod Classic Theme)** (`ui/classipod/*`, 12 files): authentic click-wheel navigation with clicks audio/haptics (`ClassipodClicks`), marquee scrolling (`ClassipodMarquee`), **Cover Flow** (`ClassipodCoverFlow`), classic menu/browse/playlists/now-playing/Flow screens.
- **Theme Modes:** Dark / Light (`ThemeMode`), `ColorHueless`, `GlassTintTokens`, `ConvxOuterDarkRim`, OLED/contrast-aware `StatusBarIcons`.
- **Liquid Glass Engine (`ui/components/backdrop/*`):**
  - Vendored Convx AGSL refraction/dispersion/multi-refraction shader engine (`MultiRefractionMaxShapes = 8`) with `HighlightStyle` (`Default`, `Ambient`), `InnerShadow`, `GlassPool`, `liquidGlassIntensity`.
  - **Motion Freeze Optimization (`GlassMotion.kt`):** Plain `@Volatile` nanosecond clock (`GlassMotionFreezeWindowNs = 500ms`) read only in draw phase (zero snapshot invalidation). Freezes backdrop re-captures during sheet drags/springs; `BackdropFreeze`, `NavTransitionFreeze`, `scheduleThawRedraw` thaw immediately on settle.
- **Folding Glass Navigation Bar (`GlassFoldingNavBar`, `foldingtabbar/*`):**
  - Single bar that folds on scroll (`FoldGeometry`, `FoldingTabBar`, `FoldingTabGroup`) with spring-eased selection pill (`SpringEasing(zeta, omegaT = 7.8f)`).
  - **Elastic Stretch Layer (`elasticStretchLayerBlock`):** `tanh`-damped drag displacement & directional scale on touch.
  - Integrated `NavSearchState` search pill docking directly above the keyboard.
- **Player Sheet Spring Physics (`PlayerSheetMotion.kt`):**
  - Critically damped spring (`Spring.DampingRatioNoBouncy`, `SLIDE_STIFFNESS = 195f`, `SLIDE_SETTLED_PX = 0.5f`, ~0.45s response — Apple Music feel).
  - Carries finger release velocity into spring; fallback average-velocity calculation over pull duration (`pullStartNanos`); `WINDOW_ENTER_MS = 600ms` suppresses competing Android window enter/exit animations.
  - Seamless `PlayerDock` shared-element-style artwork flight between MiniPlayer and full Now Playing.
- **Held Context Menu Morph:** `HeldContextMenu`, `HeldMenuGlass`, `HeldMenuMorph`, `LongPressOrigin`.
- **iOS-Style Overscroll:** `IosOverscroll` using Compose `foundation:1.10.0` `OverscrollFactory`.
- **Performance & Accessibility:** `DisplayRefreshRates` (`highPerformanceMode`, `performanceRefreshRate`), `reduceAnimation`, `reduceDynamicBlur`, `lyricsBlur`, `OptimizedHaze`, `Skeletons`, `Haptics`.

---

## 8. Caching & Offline Features

- **Audio Disk Cache (`AudioCache.kt`):**
  - Media3 `SimpleCache` keyed by `videoId` (not expiring URLs), with rendition suffixes: `#alt`, `-noatmos`, `#<upgradeTag>`, and `source|track`.
  - **Dynamic LRU Evictor (`DynamicLruCacheEvictor`):** 512 MB default, configurable up to 10 GB or unlimited; adjusts live without reopening `SimpleCache`.
  - **Chunked Read-Ahead:** `PRELOAD_BYTES = 1 MB` opening prefetch after `PREFETCH_DELAY_MS = 8s` grace period; `CHUNK_BYTES = 2 MB` bounded HTTP ranges (avoids googlevideo playback-speed throttling); `LOCK_PROBE_BYTES = 64 KB` lock check; `QUEUE_LOOKAHEAD = 1` with `500ms` stagger (prevents concurrent NewPipe extraction collapse).
  - **Automix Analysis Isolation:** Separate `META_ANALYSIS` tag (`MAX_ANALYSIS_HEAD_BYTES = 4 MB`, `MAX_ANALYSIS_TRACK_BYTES = 16 MB`); analysis-only & foreign addon (`Origin.OTHER`) entries evicted after track leaves playhead (`dropForeignEntries`).
  - **Corruption Recovery:** `discard()`, `discardRendition()`, `discardBadRendition()` (refuses to delete live-playing entry).
  - **Cached Songs Folder:** Metadata stored inside cache entry (`bc_origin`, `bc_title`, `bc_artist`, `bc_album`, `bc_duration`, `bc_art`, `bc_played`), verified against real disk spans.
  - Local `file://` and `content://` URIs bypass disk cache.
- **Canvas Video Cache (`CanvasCache.kt`):** Dedicated cache directory & eviction policy separate from audio.
- **Liked Songs Cache (`LikedCache.kt`):** Instant first-paint rows before network fetch.
- **Offline Downloads (`download/*`):**
  - `Downloader`, `DownloadService`, `DownloadSession`, `Downloads` (in-memory index avoids per-row MediaStore queries), `DownloadStore`.
  - Supports **DASH (`OfflineDash`)** and **HLS (`OfflineHls`)** offline packaging (`ManifestFile`).
  - **Rich Container Tagging:** `MediaTagger`, `FlacTagger`, `Mp4Tagger` (`Mp4Boxes`, `Mp4Sidx`), `WebmTagger`, `LyricsTag` (embeds synced lyrics).
  - Quality options (`DownloadQuality`: incl. `LOSSLESS`), `wifiOnlyDownloads`, `exportDownloads`, online-plays-preferred-quality with downloaded file as offline fallback, `OfflineBanner`, `DownloadManagerSheet`.
  - Save cover art (`ArtworkDownload`).
- **Offline Mode:** `offlineMode`, `effectiveOffline`, `streamingAvailable`, `meteredConnection`.

---

## 9. Complete Settings Inventory (`AppSettings.kt`)

| Category | Keys / Controls |
|---|---|
| **Audio Quality & Downloads** | `audioQualityWifi` (default `LOSSLESS`), `audioQualityCellular` (`LOSSLESS`), `upgradeLengthSlackSeconds` (default 3s), `downloadQuality` (`LOSSLESS`), `wifiOnlyDownloads`, `exportDownloads`, `meteredConnection`, `offlineMode` |
| **Playback & Automix** | `crossfadeSeconds` (0..12s), `smartFadeEnabled`, `automixPerformanceMode` (`BALANCED`), `automixEngine` (`V2`), `skipSilence`, `playbackSpeed` (1.0f), `autoplay`, `shuffleEnabled`, `repeatMode`, `stopOnTaskRemoved`, `dontRepeatSuggestions`, `preferMusicOnly`, `smartVersionAlignment`, `swipeToPlayNext` |
| **Audio Output & DSP** | `outputPcmMode` (`PCM_16`/`FLOAT_32`), `preferUsbDac`, `loudnessNormalization`, `loudnessOffOnSpeaker`, `dolbyAtmos`, `spatialAudio`, `singLevel`, `singMethod` (`VOICE_GATE`/`BAND_LIMITED`/`ORIGINAL`), `equalizerEnabled`, `equalizerMode` (`DYNAMIC`/classic), `equalizerToneX`/`Y`, `equalizerFocused`, `equalizerBalance`, `equalizerBands` (10), `equalizerPreset`, `audioSessionId` |
| **Appearance & Motion** | `themeMode` (`DARK`/light), `appUi` (`BITCHORD`/`CLASSIPOD`), `liquidGlass`, `liquidGlassIntensity`, `foldingNavBar`, `reduceAnimation`, `reduceDynamicBlur`, `highPerformanceMode`, `performanceRefreshRate`, `fullBleedArtwork`, `legacyMeshGradient`, `hideVolumeBar`, `hideSongStatus`, `showNerdStats` |
| **Lyrics** | `syncedLyrics`, `lyricsBlur`, `lyricsOffsetMs`, `translationLanguage`, `lyricsSources` (set), `lyricsSourceOrder` (list), `prioritizeSyllableSync`, `paxSenixApiKey` |
| **Canvas / Motion Art** | `animatedCanvas`, `canvasOverCellular`, `spotifyCanvasAutoHide`, `prioritizeSpotifyCanvas`, `spotifySpdcToken` |
| **Cache & Storage** | `audioCacheLimitBytes` (default 512 MB, up to 10 GB / unlimited), `showCacheFolder`, `localMusicFolderUri`, `filterNonMusicAudio` |
| **Library & Layout** | `replayGenres`, `localMusicSort`, `downloadedMusicSort`, `localMusicViewType`, `downloadedMusicViewType`, `homeRecentsViewType`, `librarySort`, `detailSongSorts`, `pinnedPlaylists`, `lastPlayerScreen` |
| **Remote Servers** | `webdavUrl`, `webdavUsername`, `webdavPassword`, `smbHost`, `smbShare`, `smbBasePath`, `smbUsername`, `smbPassword` |
| **Scrobbling** | `lastfmEnabled`, `lastfmUsername`, `lastfmSessionKey`, `lastfmApiKey`, `lastfmSecret`, `lastfmEndpoint`, `lastfmScrobbleEnabled`, `lastfmNowPlaying`, `lastfmPrimaryArtistOnly`, `scrobbleMinDuration` (30s), `scrobbleDelayPercent` (0.5f), `scrobbleDelaySeconds` (180s), `listenBrainzEnabled`, `listenBrainzToken`, `listenBrainzPrimaryArtistOnly` |
| **Discord RPC** | `discordToken`, `discordUsername`, `discordName`, `discordAvatar`, `discordRpcEnabled`, `discordUseDetails`, `discordShowAudioQuality`, `discordAdvancedMode`, `discordStatus`, `discordActivityType`, `discordActivityName`, `discordButton1Text`/`Url`/`Visible`, `discordButton2Text`/`Url`/`Visible`, `discordInfoDismissed` |
| **Sources & Language** | Source/Addon ordering, health checks & refusal diagnostics (`SourcesScreen`), per-app language picker (`AppLanguageDialog`) |
