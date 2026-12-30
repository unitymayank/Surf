# wavr — Feature, Architecture & UI/Animation Inventory

> Source inspected: `https://github.com/flamex111/wavr` (shallow clone at `/tmp/refs/wavr`)  
> Base lineage: Kotlin Multiplatform fork/rebrand of BitChord (`kushagrasinghx/BitChord`, GPL-3.0).  
> Licence: GNU GPL v3.0.  
> Tagline: **"FEEL EVERY FREQUENCY"**

---

## 1. Repository & Multi-Module Architecture

Top-level modules declared in `settings.gradle.kts` and directory tree:

| Module / Dir | Platform / Role | Key Technologies |
| --- | --- | --- |
| `shared/` | Shared KMP logic (`commonMain`, `jvmSharedMain`) | Kotlin 2.3.20, Ktor, `kotlinx.serialization`, lyrics providers, lossless brokers, Spotify catalog/importer, smart transition planner, Discord KizzyRPC, EQ curves |
| `sharedUi/` | Shared Compose UI (`commonMain`, `jvmSharedMain`, `androidMain`, `jvmMain`) | Jetpack Compose Material 3, Coil 3, Palette, Haze, player themes, synced lyrics panel, Automix canvas, mesh gradients |
| `app/` | Android phone app (`minSdk 26`, `targetSdk 36`, `compileSdk 37`) | Media3/ExoPlayer, bit-perfect USB DAC audio sink, DSD extractor, offline downloader/tagger, lock-screen activity, home-screen widgets, onboarding, Replay/Wrapped, Extensions |
| `tv/` | Android TV app | Compose for TV (`androidx.tv.material3`), D-pad navigation, QR-code phone auth server (`TvAuthServer`), USB music, spatial audio engine, display refresh-rate controller |
| `wearos/` | Wear OS companion app | Phone-to-watch stream data source, standalone playback service, mesh background, ambient mode, self-update |
| `native/` | C++ DSP & ML native libraries | Audio analyzer (`mel_spectrogram`, `tempo_analysis`, `vocal_spectrogram`, `resampler`), FFmpeg JNI, `loop_mix_renderer`, ONNX Runtime, `signalsmith-linear` & `signalsmith-stretch` |
| `backend/` | Go Listen Together / Jam server | WebSocket hub, party state machine, presence tracking, heartbeat, Render/Caddy/systemd deploy configs |
| `web/` | Web companion app & browser extension | Vite + React/TypeScript web app (`web/app`), WXT browser extension (`web/extension`) for YouTube/Spotify/Discord/lyrics bridging, recorded fixtures |
| `docs/` | Website (`flamex111.github.io/wavr`) & brand assets | Static HTML/CSS/JS showcase, invite page, lyrics translation docs |
| `tools/` | Python UI patch/migration scripts (`wavr_ui50..96.py`, `wavr_tv01.py`) | Build-time and historical UI/brand scripting |

> **Important Build Note (`.github/workflows/build-wavr.yml`):**  
> The repo's CI workflow (`Build wavr APK`) fetches missing binary assets (icons, fonts, `.so`, `.onnx`, Gradle wrapper jar) from `wavr-legacy` and applies rebrand patches on top of the source before building (`assembleProdRelease`). Debug builds from plain source keep the plain look.

---

## 2. Spotify Library Integration & Connect

### 2.1 Library, Catalog & Authentication
- **Files:**
  - `app/src/main/java/com/music/wavr/data/spotify/SpotifyLibraryStore.kt`
  - `app/src/main/java/com/music/wavr/data/spotify/HomeFeedStore.kt`
  - `app/src/main/java/com/music/wavr/data/spotify/LocalPlaylistStore.kt`
  - `app/src/main/java/com/music/wavr/data/spotify/SpotifyProfile.kt`
  - `app/src/main/java/com/music/wavr/data/spotify/SpotifyCatchup.kt`
  - `app/src/main/java/com/music/wavr/data/spotify/PageAdFilter.kt`
  - `shared/src/jvmSharedMain/kotlin/com/music/wavr/data/spotify/SpotifyCatalog.kt`
  - `shared/src/jvmSharedMain/kotlin/com/music/wavr/data/spotify/SpotifyImporter.kt`
  - `shared/src/jvmSharedMain/kotlin/com/music/wavr/data/spotify/SpotifyLibrary.kt`
  - `app/src/main/java/com/music/wavr/ui/screens/SpotifyLibraryScreen.kt`
- **Capabilities:**
  - One-time sign-in on Spotify's own web login page (email & password or email sign-in code); session re-mints silently.
  - Imports **Playlists**, **Liked Songs** (pinned first in Library), **Recently Played**, **Charts**, **New Releases**, **Trending**, **Made For You**, **Top artists & tracks**, and **Popular radio**.
  - **Snapshot Caching (`SpotifyLibraryStore` / `HomeFeedStore`):** Persists playlist list and Home shelves to SharedPreferences so Home and Library render instantaneously on launch, refreshing in place behind the cached snapshot.
  - **Rate-limit Resilience:** Detects Spotify HTTP 429 bursts, paces and retries quietly instead of displaying empty screens or raw errors.
  - **Search Pipeline:** Single-flight cached live search-as-you-type prioritizing official studio tracks over sped-up, slowed, karaoke, and cover versions.
  - **Track Matching (`SpotifyMatch.kt` / `TrackMatcher.kt`):** Maps Spotify catalogue rows to lossless/audio sources before queuing ("Play next" / "Add to queue").
  - **Spotify Recents Mirror (`SpotifyPlayMirror.kt`):** Optional Spotishit-style hidden WebView mirror registering as a web/laptop device so plays count in Spotify Recents (ad-skipping, muted barely-there volume, synced pause/play, retry logic).

### 2.2 Spotify Connect & Wavr Connect
- **Files:** `app/src/main/java/com/music/wavr/data/spotify/connect/*`
  - `auth/`: `SpotifyAuth.kt`, `ClientTokenClient.kt`, `CoreSpotifyTokenProvider.kt`
  - `core/`: `ClusterParser.kt`, `ConnectStateMachine.kt`, `RemoteCommandParser.kt`, `RemoteSyncRules.kt`
  - `net/`: `ConnectHttpClient.kt`, `DealerWebSocket.kt`
  - `protocol/`: `ConnectStateProto.kt`, `ProtoWire.kt`, `TrackUri.kt`, `TransferState.kt`
  - `SpotifyConnect.kt`, `SpotifyTrackResolver.kt`, `WavrConnectHost.kt`, `ConnectSessionCoordinator.kt`
  - UI: `SpotifyConnectSheet.kt`, `ConnectSheet.kt`, `tools/wavr_ui72_HandoffToDesktop.kt`
- **Capabilities:**
  - Full Spotify Connect protocol client (Dealer WebSocket + protobuf state wire).
  - **Wavr Connect:** Send playback from Android phone to the Windows desktop app (`flamex111/wavr-desktop`) using a pairing code and control desktop playback remotely from the phone.

---

## 3. Word-Synced Lyrics, Translation & Sharing

### 3.1 Multi-Provider Parallel Race (`LyricsRepository.kt`)
- **Single-flight racing:** Every enabled provider is queried **concurrently** in an independent `SupervisorJob + Dispatchers.IO` scope so slow/blocking OkHttp calls never block faster answers. Concurrent callers for the same song join a single flight with callback fan-out.
- **Priority & Quality Hierarchy:**
  - Word/syllable-synced answers win outright over line-synced over plain text.
  - Short grace window lets a higher-tier (word-synced) provider land before settling on line-synced.
  - Supports user custom local `.lrc` file (highest priority, overrides all providers and cache).
  - Supports **ISRC-based recording matching** (resolves via `BiniLyrics` before querying others when enabled, or uses embedded file ISRC tags).
- **Providers (`shared/src/jvmSharedMain/kotlin/com/music/wavr/data/lyrics/`):**
  1. `LrcRed` (Apple Music TTML by ISRC)
  2. `BetterLyrics` (Apple Music TTML, per-syllable)
  3. `BiniLyrics` (Apple Music TTML, per-syllable + ISRC resolver)
  4. `LyricsPlus` (YouLy+ backend, fine word timing, accepts ISRC)
  5. `SimpMusicLyrics` (keyed by video ID)
  6. `Megalobiz` (fallback)
  7. `Genius` (plain fallback)
  8. `Unison` (community-contributed)
  9. `LrcLib` (line-synced)
  10. `KuGou` (line-synced, broad Asian/global catalog)
  11. `YouTubeLyrics` (YouTube Music lyrics tab)
- **Formats & Processing:** `TtmlLyrics.kt`, `EnhancedLrc.kt`, `LrcWriter.kt`, `SyllableRuns.kt`, `BackgroundVocals.kt`, `LyricGaps.kt`, `LyricSections.kt`, `LyricAlignments.kt`.
- **Translation & Romanization:** `LyricsTranslation.kt`, `TranslationLanguages.kt`, `TranslationLanguageDialog.kt`, `docs/LYRICS_TRANSLATION.md`.

### 3.2 Lyrics UI & Sharing
- **Files:**
  - `sharedUi/.../ui/player/SyncedLyricsPanel.kt` (reused by both phone and TV)
  - `sharedUi/.../ui/player/PlayerLyrics.kt`
  - `sharedUi/.../ui/player/LyricClock.kt` (position-transformable clock for convert-to-video alignment)
  - `sharedUi/.../ui/player/LyricFocus.kt` (active line focus & center-focus mode)
  - `sharedUi/.../ui/player/LyricsOffsetSheet.kt` (manual sync offset adjustment)
  - `sharedUi/.../ui/player/LyricsProviderSheet.kt` (live race status per provider)
  - `app/.../ui/player/LyricsShareCard.kt`, `LyricsShareVideo.kt`, `AndroidLyricsShareSheet.kt`
- **Features:**
  - Word-by-word illumination and smooth vertical scrolling (`AppleDuration.LyricsScroll = 500ms` on TV).
  - Unsung lines dimmed to reduced alpha; tap any line to seek.
  - Lock screen displays the active sung lyric line beneath the clock, expandable on tap.
  - Dot Matrix theme renders full-screen dot-style lyrics over a glass backdrop.
  - **Share Lyric Card:** Generates branded story image cards and shareable lyric videos.
  - **Video-Mode Sync:** Transforms playing item clock to catalogue clock (`lyricPositionTransform`) so lyrics stay synced after switching between Song and Official Music Video.

---

## 4. Lossless / Hi-Res Playback & Audio Engine

### 4.1 Lossless Providers & Quality Ladder
- **Built-in Sources (`LosslessProviders.kt`, `MonochromeSource.kt`, `ZarzSession.kt`):**
  - **Tidal** (`tidal-web@1.2.5`): Public web search + broker ticketed FLAC stream (`16/44.1` and Hi-Res; handles both direct FLAC URLs and DASH MPD manifests).
  - **Qobuz** (`qobuz-web`): Lossless Hi-Res FLAC via broker session with silent renewal.
  - **Monochrome** (`MonochromeSource.kt`, `MonochromeChallenge.kt`, `MonochromeProvider.kt`): Independent FLAC lossless source with origin-gate challenge handling.
  - **FLAC Bridge / Addons:** `ModuleSource.kt` + sandboxed QuickJS executor (`QuickJsExecutor.kt`, `ModuleSandboxPolicy.kt`, `ModuleManager.kt`) for user-added extension server links.
  - **Standard Fallbacks:** JioSaavn (up to 320 kbps), SoundCloud (`SoundCloudSource.kt`), YouTube Music Opus (`YouTubeSource.kt`, `PoTokenGenerator.kt`).
- **Quality Tiers (`PlayerEnums.kt`):**
  - `LOW`: ~64 kbps (29 MB/hr)
  - `MEDIUM`: Best available ~171 kbps Opus (77 MB/hr)
  - `HIGH`: JioSaavn up to 320 kbps + streaming fallback (144 MB/hr)
  - `LOSSLESS`: Addons + Tidal/Qobuz/Monochrome + JioSaavn, bit-exact where available (300+ MB/hr)
- **Honesty Policy:** Only displays `Lossless` / `Hi-Res` badge (`SourceQualityBadge.kt`) when the resolved stream actually is lossless/Hi-Res; clearly flags expired verification if silent renewal fails.
- **Direct Source Stream:** Default-on setting resolves FLAC before the first note so a cached standard-quality track doesn't override lossless mid-song.

### 4.2 Bit-Perfect USB DAC, DSD & DSP
- **Bit-Perfect Output (`app/.../playback/audio/bitperfect/`):**
  - `BitPerfectAudioSink.kt`, `BitPerfectOutput.kt`, `BitPerfectPcm.kt`, `BitPerfectRoutingSink.kt`, `BitPerfectTransport.kt`, `DacFormatConverter.kt`, `DacVolume.kt` (+ `DacVolumeHud.kt`), `ExclusiveTransport.kt`, `FailedOpenCache.kt`, `IdleReleaseScheduler.kt`.
- **DSD Support:** `app/.../playback/dsd/DsdExtractor.kt`.
- **DSP Chain (`app/.../playback/audio/` & `playback/`):**
  - `DspChain.kt`, `FloatAudioProcessor.kt`
  - **Equalizer:** `EqualizerProcessor.kt`, `EqualizerCurve.kt`, `EqualizerPreset.kt`, `EqualizerScreen.kt`, `PerSongEq.kt` (per-song EQ memory)
  - **Loudness:** `LoudnessProcessor.kt`, `PeakLimiter.kt`
  - **Spatial Audio:** `SpatialAudioProcessor.kt` (phone) & `TvSpatialAudioEngine.kt` (Android TV)
  - **Crossfade & Smart Automix/Crossmix:** `CrossfadeController.kt`, `Crossmix.kt`, `LoopMix.kt`, `TransitionPlanner.kt`, `TransitionPolicy.kt`, `TransitionFilter.kt`, `TrackAnalyzer.kt`, `VersionAudioAligner.kt`. Uses native C++ analyzer (`audio_analysis.cpp`, `tempo_analysis.cpp`, `mel_spectrogram.cpp`, `vocal_spectrogram.cpp`) + `signalsmith-stretch` + ONNX Runtime.

### 4.3 Official Music Video & Animated Artwork
- **Official Video Switch (`MusicVideoPlayer.kt`, `MusicVideoLayout.kt`):**
  - "Convert to video" switches seamlessly to the artist's official music video (or official lyrics video if no MV exists; rejects square art-track twins and third-party uploads), synced to current playback position.
  - Supports converting back to audio at the same position.
- **Animated Album Art (`CanvasArtworkPlayer.kt`, `SpotifyCanvasAuthScreen.kt`):**
  - Apple Music animated art first, then Spotify Canvas loop, with optional 5–6s video clip fallback. Also rendered in dot-matrix style when Dot Matrix theme is active.

### 4.4 Offline Downloads & Local Files
- **Files:** `app/.../download/*`
  - `Downloader.kt`, `DownloadService.kt`, `DownloadStore.kt`, `DownloadRecoveryWorker.kt`, `PlaylistSync.kt`, `DrainSupervisor.kt`
  - `AlacToFlac.kt`, `OfflineDash.kt`, `OfflineHls.kt`
  - Metadata taggers: `FlacTagger.kt`, `Mp4Tagger.kt`, `WebmTagger.kt`, `MediaTagger.kt`, `LyricsTag.kt`
- **Other:** Local folder scanning (`LocalFolder.kt`), WebDAV server library & uploads (`data/webdav/*`), Wi-Fi-only toggle. Downloads only start on explicit user press.

---

## 5. Frequency Visualizer, Waveforms & Audio Analysis

- **What `wavr` actually has** (note: no full-screen live FFT bar spectrum visualizer was found in the inspected source tree; instead it ships targeted animated audio indicators and offline-decoded waveforms):
  1. **Mini 3-Bar Animated Equalizer (`tv/.../ui/tv/components/TvMiniEqualizer.kt`):**
     - 3 vertical rounded bars (`width = 2dp`, `maxHeight = 10dp`, `spacing = 2dp`) next to the active track title.
     - Driven by `rememberInfiniteTransition` with independent reversed linear tweens (`420ms`, `350ms`, `480ms`). Freezes to static `[0.40, 0.70, 0.40]` when paused.
  2. **Brand Loading Equalizer / Spinner (`WavrLoading.kt` injected via `build-wavr.yml`):**
     - Animated canvas equalizer bars + violet-cyan shimmer used app-wide during loading states.
  3. **Three-Band DJ Automix Waveform (`app/.../playback/smart/MixWaveform.kt` + `sharedUi/.../ui/player/MixViewPopup.kt`):**
     - Decodes PCM fresh from the blend region (streaming, memory-bounded) through two-stage 12 dB/octave one-pole crossover filters:
       - **Low (bass):** `< 200 Hz`
       - **Mid:** `200 Hz – 2,500 Hz`
       - **High:** `> 2,500 Hz`
     - Outputs separate `FloatArray` peak envelopes (`low`, `mid`, `high`) rendered as a layered DJ-style waveform in the Automix popup.
  4. **Dotted Progress Waveform (`DotMatrixPlayer.kt`):**
     - Dot-matrix progress bar with red playhead (`#E60012`) and drag/tap seeking.
  5. **Native C++ Audio Analysis (`native/analyzer/`):**
     - Computes mel spectrograms, vocal spectrograms, tempo/beat tracking (`BeatTracker.kt`, `VocalTracker.kt`, `TrackFeatures.kt`), and resampled audio for Smart Automix and Replay's "Best Part" detection.
  6. **Opening Bass Wave (`WavrOpening.kt`):**
     - Procedural woven-fabric canvas carrying a bass wave and vibrating silver line synchronized to a synthesized writing sound.

---

## 6. Cross-Platform Support

### 6.1 Android Phone (`app/`)
- Android 8.0+ (`minSdk 26`), Compose Material 3, Media3 `MediaSessionService`.
- **Home-Screen Widgets** (`WidgetGalleryScreen.kt`, release 1.11.79):
  - 5 resizable widgets: **Signature (4x2)**, **Mini (4x1)**, **Artwork (2x2)**, **Immersive (4x3)**, **Now Playing (4x4)**.
  - Obsidian, ivory, and silver styles with cursive `wavr` signature, dynamic artwork colors, play/pause/prev/next, favorite, shuffle, repeat, tap-to-open player; 10s progress refresh while playing.
- **Lock-Screen Player (`LockScreenActivity.kt`, `WavrLockScreen.kt`, `LockScreenPlayer.kt`, `LockScreenSettings.kt`):**
  - Off by default; matches iOS-style layout: blurred artwork, large clock, active sung lyric line beneath clock, dark glass card with seek bar & times, volume slider, and device pill. Tap-to-expand synced lyrics.

### 6.2 Android TV (`tv/`)
- Dedicated app with Leanback banner (`tv_banner_wavr.xml`), splash (`tv_splash.xml`), and `androidx.tv.material3` UI.
- **Screens:** `TvHomeScreen`, `TvExploreScreen`, `TvSearchScreen`, `TvLibraryScreen`, `TvDetailScreen`, `TvArtistPage`, `TvSettingsScreen`, `TvNowPlayingScreen`, `TvSetupScreen`.
- **TV-Specific Features:**
  - Full D-pad focus navigation & transport controls.
  - **Local QR-Code Auth Server (`TvAuthServer.kt`, `QrCodeGenerator.kt`, `TvQrCodeView.kt`):** Sign in from phone browser on LAN.
  - **Display Refresh Rate Controller (`TvRefreshRateController.kt`, `TvDisplayCapabilitiesReader.kt`)**
  - **TV Spatial Audio (`TvSpatialAudioEngine.kt`)** & **TV Equalizer Dialog (`TvEqualizerDialog.kt`)**
  - **USB Music Playback (`TvUsbMusic.kt`)**
  - **PIN Lock with Throttle (`TvPinThrottle.kt`)**
  - Shared `SyncedLyricsPanel` ready in Now Playing.
  - Companion Wear OS bridge (`WearBridge.kt`, `WatchInstaller.kt`).

### 6.3 Desktop (Windows)
- Moved out of this monorepo to **`https://github.com/flamex111/wavr-desktop`** (Windows x64 installer, e.g. `wavr-1.11.17-win-x64-setup.exe`).
- Connects to Android phone via **Wavr Connect** (code pairing + phone remote control).
- Note: `settings.gradle.kts` still conditionally builds `:shared` and `:sharedUi` desktop/JVM targets when no Android SDK is present.

### 6.4 Wear OS (`wearos/`)
- `WearActivity`, `WearApp`, `NowPlayingScreen`, `ListScreens`, `MeshBackground`, `Ambient` mode.
- Streams audio from phone via `PhoneStreamDataSource` / `PhoneLink` and supports watch speaker playback (`Speaker.kt`, `WatchPlaybackService.kt`) and self-updates (`SelfUpdate.kt`).

### 6.5 Web App & Browser Extension (`web/`)
- Vite + React/TypeScript web app (`web/app`) and WXT browser extension (`web/extension`) with relay content script for YouTube auth/fetch, Spotify, Discord, and lyrics fetching.

---

## 7. UI Theme, Design System & Visual Styles

### 7.1 Obsidian Black-Silver Palette (`Theme.kt`)
- Introduced in `v1.11.76` (replaces earlier black-gold palette; legacy gold aliases now resolve to silver-ice).
- **Core Tokens:**
  - `WavrObsidian`: `#050607` (ground)
  - `WavrDoomWhite`: `#FEFEFC` (primary text on dark)
  - `WavrSilverWhite`: `#F2F5F9` (tertiary / highlight ink)
  - `WavrIce`: `#8FA5B8` (primary accent)
  - `WavrIceBright`: `#C9D6E2` (bright accent / dark `primary`)
  - `WavrSteel`: `#8A94A6` / `WavrSteelLight`: `#C7CEDA`
  - `AccentRed`: `#FA2D48` (retained specifically for Replay rank badges)
  - `DotRed`: `#E60012` (Dot Matrix playhead & highlight accent)
- **Light Theme:** Mist ground (`#EEF2F6`), deep ice accent (`#4A6076`), obsidian text.
- **Shape Scale (`WavrShapes`):** Generous rounded radii — `extraSmall: 14dp`, `small: 18dp`, `medium: 26dp`, `large: 34dp`, `extraLarge: 42dp` (+ `ContinuousCornerShape.kt`, `SquirclePillShape.kt`).
- **Note on CI Rebrand (`build-wavr.yml`):** Workflow also applies a violet-cyan gradient (`#8250FF` → `#00D6FF`) to the wave-w launcher icon, splash vector, `WelcomeMeshPalettes`, and loading shimmer, replacing some `#FA2D48` occurrences in source.

### 7.2 Typography
- **SF Pro Display (`SFProDisplay`):** Mapped one weight lighter than requested to match Apple Music's visual weight (`W500 → Regular`, `W600 → Medium`, `W700 → Semibold`, `W800 → Bold`). Tightened letter-spacing at display sizes (`-0.5sp` at `40sp`), opened up at small metadata sizes (`+0.25sp` to `+0.3sp` at `11–14sp`).
- **Legacy Scale (`SFProDisplayLegacy`):** Restores original 1:1 weights including `Heavy`.
- **Custom Icon Set:** `SfIcons.kt`, `WavrIcons.kt`, `BrokenHeart.kt`.

### 7.3 Liquid Glass & Frost (`LiquidGlass.kt`, `WavrGlass`)
- Built on vendored `Kyant0/backdrop` (`RenderEffect` on `RenderNode`, Android 12+ / API 31+), integration glue adapted from Echo Music.
- Fixed glass parameters: `VIBRANCY = 1.45f`, `BLUR_RADIUS_DP = 20f`, `LENS_HEIGHT = 0.65f`, `LENS_AMOUNT = 0.85f`, `LENS_MAX_DP = 48f`, `SURFACE_OPACITY = 0.32f`.
- Exports recorded glass backdrop (`LocalGlassExport`) so the floating tab bar's **travelling selection pill** (`GlassSelectionPill.kt`) refracts the glass itself rather than the raw page behind it.
- `WavrGlass` tokens: blue-black dark body (`#0B1118`), mist-white light body (`#F4F8FC`), lit rim (`#DCE9F4` @ 22%, `0.75dp`), ice selected indicator (`#C9D6E2` @ 20%).
- **Haze (`OptimizedHaze.kt`):** Used for translucent surfaces where backdrop refraction isn't active.
- **Navigation Bar (`FloatingBottomBar.kt`, `GlassNavBar.kt`, `FloatingTabBar.kt`):** Circular Liquid Glass floating bottom bar with travelling glass selection pill. Explore tab was removed in `1.11.67` for snappier bottom bar response.

### 7.4 Player Themes (`PlayerEnums.kt`)
7 selectable player themes:
1. **`DEFAULT`**: Artwork colors hung off the bottom edge as a dynamic mesh (`ArtworkMeshBackdrop.kt`).
2. **`POSTER`**: ReChord/Mochy-inspired full-bleed artwork with curved bottom edge, arc progress ticks, single large lyric line, and vertical control rail (`PosterPlayer.kt`).
3. **`DOT_MATRIX`**: Colour-dot-sampled square album cover (full-frame, uncropped), clean SF text, dotted progress waveform with red playhead (`#E60012`), large rounded transport blocks, and full-screen dot lyrics (`DotMatrixPlayer.kt`).
4. **`LEGACY`** (app default since `1.11.85` for users who never chose a theme): Four quantized drifting color blobs behind the player.
5. **`SIMPLE`**: Blurred cover filling the entire screen.
6. **`MINIMAL`**: Plain Obsidian/Bone surface with no mesh or blur.
7. **`DIAL`**: Black premium surface (`#050607`), large square cover, artist/title card, and circular control dial flanked by round side buttons (`DialPlayer.kt`).

### 7.5 Seasonal Overlay
- **Winter Theme (`WinterOverlay.kt`, `SantaCap.kt`):** Default-on snow particles and festive lights (toggleable in *Settings → Appearance → Winter theme*), plus seasonal launcher icon.

---

## 8. Animations & Transitions Inventory

| Surface / File | Animation / Motion Detail |
| --- | --- |
| **App Opening (`WavrOpening.kt`)** | Native Compose 3.25s launch sequence (compressed from 10.6s HTML reference): black woven fabric fades in with procedural bass wave → thin vibrating silver line → glowing pen tip traces 4-stroke cursive `"wavr"` outline (`920×284` contours, even-odd fill, 1.4s reveal with bright silver-white tip cooling to silver-ivory) → shine sweep → soft pulse ring → `"FEEL EVERY FREQUENCY."` tagline settles below. Tap skips immediately. Paired with synthesized writing sound via `AudioTrack`. |
| **Android 12+ Splash (`wavr_splash_avd.xml`)** | Animated vector `trimPathEnd` (0→1, 650ms fast-out-slow-in) draws the wave-w logo with a white shine segment sweeping along it (startOffset 300ms, 650ms linear). |
| **TV Motion System (`TvMotion.kt`)** | Explicit Apple-spec motion tokens: durations (`Instant 0`, `Fast 100ms`, `Normal 150ms`, `Slow 200ms`, `Reveal 400ms`, `LyricsScroll 500ms`) and spring presets (`Snappy: 400f/0.65f`, `Smooth: 200f/0.75f`, `Gentle: 120f/0.85f`). |
| **Player Controls (`ExpandedPlayPauseMotion.kt`, `PlayerPlayPauseMotion.kt`, `PlayerSkipMotion.kt`)** | Dedicated spring/motion choreography for play/pause morphing, skip feedback, and expanded control transitions. |
| **Song Info (`SongInfoTransition.kt`)** | Animated transitions on track title/artist/metadata changes. |
| **Player Sheet (`PlayerSheetMotion.kt`)** | Drag/expand/collapse sheet physics with gesture guards (`SheetGestureGuard.kt`, `LyricsControlsGesture.kt`). |
| **Automix Art Transitions (`AutoMixCanvas.kt`, `AutoMixCover.kt`, `AutoMixAmbient.kt`, `AutoMixRevealClock.kt`, `AndroidAutoMixReveal.kt`)** | Synchronized cover-art blend and ambient wash transitions matching DJ track crossmixes. |
| **Mesh Gradient (`MeshGradient.kt`)** | Drifting multi-color mesh backdrop sampled from album artwork (`ArtworkPalette.kt`) or welcome/onboarding palettes. |
| **Lyrics Scrolling & Word Illumination (`LyricsPanel`, `DotMatrixPlayer.kt`)** | Smooth scroll to active line, per-word brightness/color highlight (`animateColorAsState` / `animateFloatAsState`), dimmed upcoming lines. |
| **Replay / Wrapped (`ReplayYearMotion.kt`, `ReplayYearStories.kt`, `ReplayStories.kt`)** | Animated story reel in 3 styles (Spotify Wrapped ripple-wave story with count-up minutes & trading-card top artists, Apple Music Replay reel, and wavr glass/SF style) with audio previews of "Best Part". |
| **iOS Overscroll (`IosOverscroll.kt`)** | Rubber-band overscroll feel on scrollable lists. |
| **Display Refresh Rate (`DisplayRefreshRates.kt`)** | Requests optimal high-refresh display mode on supported phones. |
| **Fading Edges (`FadingEdges.kt`, `FadeCurve.kt`, `TopFadeBlur.kt`, `BottomFadeScrim.kt`)** | Smooth curved alpha/blur scrims behind floating chrome. |
| **Queue Swipe (`QueueSwipeRow.kt`)** | Swipe gestures on queue rows for reorder/remove. |

---

## 9. Additional Features & Integrations

- **Listen Together / Jam (`ListenTogetherScreen.kt`, `ListenTogetherSheets.kt`, `ListenTogetherMembersSheet.kt`, `PartyServerEditor.kt`, `backend/`):** Real-time synchronized group listening backed by the Go WebSocket hub.
- **Smart Radio & Automix:** Infinite official-track radio when queue ends; DJ-style crossmix with style presets, length presets, and transition popup.
- **Extensions Menu (`ExtensionsScreen.kt`):** Tabs for *Discover / Lossless / Search / Installed*. Wires built-in sources (`Monochrome`, `Qobuz`, `Tidal`, `JioSaavn`, `SoundCloud`), group toggles (`SpotiFLAC`, `Lossless FLAC`, `FLAC Bridge Multi`), utility switches (`LRCLIB`, `Lyrics Romanizer`, `Never Play`, `Poster player`, `Sunset Look`, `Fresh Home`, `Live Radio autoplay`, `Wi-Fi-only downloads`), `WebDAV`, and honest "Add link" placeholders for unbundled external servers (`Ak1ra 2.0`, `NoteBurner`, `Sidify`, `Melzo`, `Culture`, `Cyan`).
- **Listening History & Stats (`HistoryScreen.kt`, `ListeningRecorder.kt`, `ListeningStats.kt`, `BucketMath.kt`, `ArtistFacts.kt`):** Stats, Top artists, Top tracks, and timed history log.
- **Discord Rich Presence (`DiscordScreen.kt`, `KizzyRPC.kt`, `DiscordWebSocket.kt`):** Live playing card with album art, elapsed progress bar, "Listen on Spotify" exact-track button, and toggle between Spotify card/logo and wavr card/logo.
- **Scrobbling (`AccountAndScrobblingScreen.kt`):** Last.fm scrobbling.
- **Chromecast (`CastDialog.kt`):** Cast playback to Cast devices.
- **Hide AI Songs (`AiSongsSettings.kt`):** Runtime fetch of community `Override92/AiSList` to filter AI-generated tracks.
- **Backup & Sync (`Backup.kt`, `DriveBackupScreen.kt`, `DriveDevicesScreen.kt`, `DriveBackupAlerts.kt`):** Export/import `wavr-backup-…` files and Google Drive backup/auto-restore across reinstalls.
- **Playlist Transfer & Tools (`PlaylistTransferSheet.kt`, `PlaylistTransfer.kt`, `PlaylistPageTools.kt`, `ReorderPlaylistPage.kt`):** Transfer, filter, and reorder playlists.
- **Onboarding (`OnboardingScreen.kt`):** Animated opening → orbiting album art Connect Spotify bottom-sheet → optional toggles → honest source readiness checklist with zen flute audio loop (muteable).
- **In-App Updater (`UpdateAvailableDialog.kt`, `TvUpdateDialog.kt`):** Checks GitHub releases for phone, TV, and Watch updates.
- **Localization:** Strings localized across `de`, `he`, `hi`, `id`, `it`, `ja`, `ko`, `pl`, `pt`, `ru`, `zh`, `zh-rTW`, `zh-Hant`.
