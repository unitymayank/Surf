# Echo Music — Exhaustive Feature, UI & Animation Inventory

> Source repository: `https://github.com/EchoMusicApp/Echo-Music` (shallow-cloned to `/tmp/refs/Echo-Music`)  
> Package: `com.music.echo` / `echo.music.iad1tya`  
> License: GPL-3.0  
> Primary Stack: Kotlin, Jetpack Compose (Material 3 Expressive + custom iOS/Nothing/Cyberpunk design layers), Media3 ExoPlayer, Room (v52), Hilt, DataStore Preferences, Rust native crates (`echo_dsp`, `echo_metadata`, `echo_usbaudio`), C++ JNI (`vibrafp`, `usbaudio_driver`), ONNX Runtime (`beat_this_final0_q8.onnx`, `vocals_umxhq_int8.onnx`).

---

## 1. Module Architecture (22 Gradle Modules)

| Module | Responsibility |
| --- | --- |
| `:app` | UI screens, Compose components, themes, widgets, AI, cloud (Jellyfin/Navidrome), LAN sync (Echo Connect), Listen Together, recognition, Spotify import, song editor |
| `:core` | Room DB (`MusicDatabase` v52), DAOs, entities, `PreferenceKeys.kt` (DataStore), shared models, extensions |
| `:domain` | Pure domain models (`Song`, `Playlist`), repository interfaces, use cases (`GetQuickPicksUseCase`, `ResolveLocalMixUseCase`) |
| `:innertube` | YouTube Music InnerTube API client + BravePipe/NewPipe extractor fallback + PoToken solver (`po_token.html`, `yt.solver.core.js`) |
| `:playback` | `AudioSinkSelector`, `RoutingAudioSink`, `ChunkingDataSource`, `SleepTimer`, `EqualPowerCurve`, `AutomixPlanner`, `AdaptivePreArmManager`, `StandbyCrossfadeScheduler`, Mix engine (`MixEngine`, `BlendRenderer`, `ChannelStrip`, `TimeStretcher`, `Varispeed`, `StemMix`, `CrossmixStyles`), ONNX beat tracking (`BeatThisTracker`) & vocal detection (`VocalDetector`), `StemSeparator` |
| `:dsp-core` | Pure Kotlin `BiquadFilter`, `FilterType`, `ParametricEQ`, `SavedEQProfile`, `ParametricEQParser`, `NativeDspBridge` |
| `:audio-dsp` | ExoPlayer `AudioProcessor`s (`CustomEqualizerAudioProcessor`, `SpatialReverbAudioProcessor`, `StereoWidenerAudioProcessor`, `AutomixDuckAudioProcessor`, `PeakLimiter`), `DspControllerImpl`, `EQProfileRepository`, native `libecho_dsp.so` |
| `:usbaudio` | Bit-perfect USB DAC pass-through driver (`UsbAudioDriver`, `UsbDacAudioSink`, `UsbDacManager`, `UsbDeviceDetector`, `BitPerfectPcm`, `VolumeController`, `DacCapabilities`/`DacFormat`/`VolumeMode`), C++ UAC descriptor parser + SPSC lock-free ring buffer + `libusbaudio_driver.so` |
| `:lyrics` | Unified `LyricsHelper`, `LyricsProviderRegistry`, `LyricsTranslationHelper`, `LyricsUtils`, `LyricsEntry` |
| `:youlyplus`, `:paxsenixlyrics`, `:betterlyrics`, `:unison`, `:simpmusic`, `:lrclib`, `:kugou` | Dedicated lyrics provider modules |
| `:shazamkit` | Shazam audio recognition protocol integration |
| `:canvas`, `:echomusiccanvas`, `:applecanvas`, `:artistvideo` | Looping Canvas artwork & artist video backends |
| `:metadata` | Metadata extraction & Rust `libecho_metadata.so` bridge |
| `rust/` (workspace) | `echo_dsp` (`biquad.rs`, `spatial_reverb.rs`, `stereo_widener.rs`, `automix_duck.rs`), `echo_metadata`, `echo_usbaudio` (`descriptor_parser.rs`, `spsc_ring_buffer.rs`, `usb_stream_engine.rs`) |

---

## 2. Design System, Themes & Visual Language

### 2.1 Theme Modes (`ThemeScreen.kt`, `PreferenceKeys.kt`)
1. **Material You / Dynamic Color (Default)**:
   - Android 12+ system dynamic palette extraction; fallback seed `0xFFED5564` via `materialKolor`.
   - `AlbumArtThemeRecoloringKey`: dynamic recoloring from current track artwork.
   - `DarkMode`: `AUTO`, `ON`, `OFF`.
   - `PureBlackKey` / `PureBlackMiniPlayerKey`: OLED `#000000` canvas.
   - `IsMonochromeThemeKey`: monochrome palette toggle.
2. **Nothing OS Theme (`NothingTokens.kt`, `NothingComponents.kt`)**:
   - **OLED Dark**: `#000000` canvas, `#111111` surface-1 bento cards, `#1C1C1E` surface-2 pills, `#2A2A2D` 1dp hairline borders, `#FFFFFF` primary ink, `#8E8E93` secondary, `#48484A` muted.
   - **Matte Light**: `#F4F4F4` canvas, `#FFFFFF` surface-1, `#E8E8EA` surface-2, `#D4D4D8` hairline borders, `#000000` ink.
   - **Signature Accent (`NothingRed` `#D71921`)**: strictly for active nav dots, play/pause ring highlights, seekbar thumb, switches, live dot badges, active queue indicators, liked heart.
   - **Typography**: `DotGothic16` uppercase (`0.06em–0.1em` tracking) for display/section headers, `Inter` for track titles/body, `JetBrains Mono` (`tnum`) for durations, codec badges, zero-padded track indices (`01`, `02`, `03`).
   - **Components**: `NothingDottedDivider` (`· · · · ·`), `NothingDottedSeekbar` (solid elapsed + red thumb + dotted remaining), `NothingDotEqualizer`, `NothingArtworkFrame` (crop marks + 1dp border), `NothingSwitch`, `NothingCircularProgressArtwork`. Disables Liquid Glass & rainbow blur.
3. **Cyberpunk Theme (`CyberpunkTokens.kt`, `CyberpunkComponents.kt`)**:
   - **Dark**: `#06070B` canvas, `#0C101B` surface-1, `#131A2C` surface-2, `#1E2D4A` border, `#EAF6FF` primary text.
   - **Light**: `#ECF2F8` canvas, `#F7FAFD` surface-1, `#E1E9F4` surface-2.
   - **Accents**: `CyberCyan` (`#00F0FF`), `CyberMagenta` (`#FF0055`), `CyberYellow` (`#FCE803`), `CyberGreen` (`#39FF14`).
   - **Geometry**: Asymmetric `CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 2.dp, bottomStart = 2.dp)` cards, `CutCornerShape(8.dp)` pills, `glowBorder`, mono uppercase display headers with `tnum`.

### 2.2 Liquid Glass System (`GlassEffect.kt`, `GlassEffectSettings.kt`, `GlassLivePreview.kt`)
- Custom `Modifier.liquidGlass(config, shape, applyEdgeEffects)` using Android 12+ (`API 31+`) `RenderEffect` over a recorded `Backdrop`. Graceful fallback on older APIs via `isGlassSupported()`.
- **Dynamic backdrop resolution scaling** (`glassResolutionScale`) down to `33%` depending on blur radius.
- **Configurable parameters** (with live draggable preview card `GlassLivePreviewCard`):
  - `LiquidGlassGlobalEnabledKey` + per-component toggles (`player`, `miniPlayer`, `navBar`).
  - `LiquidGlassVibrancyKey` (saturation multiplier `1f + 0.5f * vibrancy`, default `1.5x`).
  - `LiquidGlassBlurRadiusKey` (default `8f` dp; full-screen player uses `4x` multiplier `PLAYER_BLUR_MULTIPLIER`).
  - `LiquidGlassLensHeightKey` & `LiquidGlassLensAmountKey` (edge lens refraction on `CornerBasedShape`s; disabled for full-screen backgrounds).
  - `LiquidGlassChromaticAberrationKey` (specular highlight rim / aberration).
  - `LiquidGlassDepthEffectKey` (drop shadow / depth).
  - `LiquidGlassSurfaceTintColorKey` (adaptive default `0xFFFAFAFA` light / `0xFF121212` dark) & `LiquidGlassSurfaceOpacityKey` (default `0.4f`).
  - `LiquidGlassTextColorKey` (adaptive black/white).
  - Flat `0.dp` elevation rule for child action buttons placed over glass surfaces.

### 2.3 Custom Typography, Density & App Icons
- **Fonts (`AppFont`)**: `SYSTEM`, `GOOGLE_SANS`, `SANS_FLEX`, `OUTFIT`, `PLUS_JAKARTA_SANS`, `CUSTOM` (`.ttf`/`.otf` path picker via `FontSelectionScreen.kt`).
- **UI Density Scale (`DensityScale`)**: `NATIVE` (100%), `SLIGHTLY_COMPACT` (85%), `COMPACT` (75%), `VERY_COMPACT` (65%), `ULTRA_COMPACT` (55%), plus custom float via `com.dpi.DensityScaler`.
- **App Icons (`AppIconSettingsScreen.kt`, `CustomIconEditorDialog.kt`)**: Dynamic icon, legacy icon, selectable presets, custom icon editor.
- **Translucent Cards & iOS Grouped Settings**: Cards use `surfaceVariant.copy(alpha = 0.3f)`, `RoundedCornerShape(24.dp)` or `28.dp`, `0.dp` elevation. Settings use `Material3SettingsGroup` with `surfaceContainerHighest` and `24.dp` corners.

### 2.4 Navigation Chrome
- **Floating Nav Bar / Floating Tab Bar** (`FloatingNavBar.kt`, `FloatingNavigationToolbar.kt`, `floatingtabbar/FloatingTabBar.kt`).
- `SlimNavBarKey`, `UseFloatingNavBarKey`, `CollapseNavBarOnScrollKey`.
- `DefaultOpenTabKey` configurable.
- **Settings Live Previews**: `PlayerLivePreviewCard` and `GlassLivePreviewCard` pinned at the top of settings screens (scroll with list on short/landscape windows); tapping a part rings it and scrolls/highlights the matching setting row.

---

## 3. Player UI, Mini-Players & Background Styles

### 3.1 Player Designs & Backgrounds
- **Player Styles**: Material You Player (`UseNewPlayerDesignKey = false`) and Apple Music-Inspired Player (`UseNewPlayerDesignKey = true`).
- **Mini-Players**: Standard `MiniPlayer.kt` and `FloatingMiniPlayer.kt` (`UseNewMiniPlayerDesignKey`, `MiniPlayerOutlineKey`, `MiniPlayerBackgroundStyleKey`, `PureBlackMiniPlayerKey`).
- **7 Player Background Styles (`PlayerBackgroundStyle`)**:
  1. `DEFAULT`
  2. `GRADIENT`
  3. `BLUR`
  4. `GLOW_ANIMATED`
  5. `APPLE_MUSIC`
  6. `LIVE_MESH`
  7. `LIQUID_GLASS`
- **Live Blur Density** (`LiveBlurDensityKey`).

### 3.2 Controls, Artwork & Seekbars
- **Slider Styles (`SliderStyle`)**: `DEFAULT`, `WAVY` (`WavySlider.kt`), `SLIM`; plus `SquigglySlider.kt` (`SquigglySliderKey`) and `WavyPlayPauseKey`.
- **Button Styles (`PlayerButtonsStyle`)**: `DEFAULT`, `PRIMARY`, `TERTIARY`.
- **Artwork Features**:
  - `CanvasArtworkPlayer.kt` / `AlbumCanvasEnabledKey` / `CanvasThumbnailAnimationKey` (looping Apple/Echo/artist canvas video).
  - `HidePlayerThumbnailKey`, `CropAlbumArtKey`, `ThumbnailCornerRadiusKey` (`ThumbnailCornerRadiusSelector.kt`).
  - `RotatingThumbnailKey` (turntable/vinyl spin).
  - `SwipeThumbnailKey`, `SwipeSensitivityKey`, `EnablePlayerSwipeKey`.
  - `HidePlayerSliderKey`, `ShowSeekButtonsKey`, `SeekExtraSeconds` (-10s/+10s).
  - `ShowCodecOnPlayerKey` (real-time format/bitrate/sample-rate badge: `FLAC 24-bit/96kHz`, `LDAC`, `Bit-Perfect`, alternating every 3s with `PLAYING ON <DEVICE>` during Echo Connect remote playback).
  - `ShowCommentButtonKey` (opens `CommentSheet.kt` / `CommentTogether.kt`).
  - `ShowLyricsOnPlayerKey`, `SwipeLyricsKey`, `EnableLyricsThumbnailPlayPauseKey`.
  - `HideStatusBarOnFullscreenKey`, `KeepScreenOn`.
- **Queue (`Queue.kt`)**: Reorderable queue, `QueueEditLockKey`, `SwipeToRemoveSongKey`, `PreventDuplicateTracksInQueueKey`, `PersistentQueueKey`, `PersistentShuffleAcrossQueuesKey`, `ShufflePlaylistFirstKey`, `RememberShuffleAndRepeatKey`.
- **Song Share Card (`SongShareCardDialog.kt`)**: 9:16 card generated from cover art palette with gradient, soft moving glow, centered cover, title/artist, and equalizer bars. Exports as still **PNG** or animated **GIF** (static cover, animated glow + bars).
- **Music DNA (`SongDnaBottomSheet.kt`)**: Genius annotations + Wikipedia API extract fallback for track backstory.
- **Song Editor (`SongEditorDialog.kt`, `LyricsFileReader.kt`, `SongCoverFiles.kt`)**: Edit metadata, custom cover, import local lyrics file.

---

## 4. Lyrics Engine, Providers & Animation Styles

### 4.1 9 Lyrics Providers (`LyricsProviderRegistry.kt`)
Default priority order (user-reorderable via `DraggableLyricsProviderList.kt`, `LyricsProviderOrderKey`):
1. `YouLyPlus` (word-synced)
2. `Paxsenix` (synced/rich)
3. `Unison`
4. `BetterLyrics` (TTML/syllable-synced)
5. `SimpMusic`
6. `LrcLib`
7. `Kugou`
8. `YouTubeSubtitle`
9. `YouTubeMusic`

- `FetchFasterLyricsKey` (parallel/race fetch optimization).
- `PreloadLyricsEnabledKey` (prefetch lyrics for upcoming queue items).
- Per-song timing offset & click-to-seek (`LyricsClickKey`), auto-scroll (`LyricsScrollKey`).

### 4.2 10 Lyrics Animation Styles (`LyricsAnimationStyle`)
1. `NONE`
2. `FADE`
3. `GLOW` (`LyricsGlowEffectKey`)
4. `SLIDE`
5. `KARAOKE`
6. `APPLE` (word-by-word Apple Music style with optional blur `AppleMusicLyricsBlurKey`)
7. `APPLE_V2` (line/phrase Apple style)
8. `echomusic_1` (`EchoMusicLyrics.kt` — default)
9. `LYRICS_V2` (`LyricsV2.kt`)
10. `METRO_LYRICS` (`MetroLyrics.kt`)

- Additional options: `LyricsTextPositionKey`, `LyricsTextSizeKey`, `LyricsLineSpacingKey`, `LyricsStandardBlurKey`, `PlayerSyncedLyricsView.kt`, `LyricsImageCard.kt` (shareable lyric quote cards).

### 4.3 Romanization & AI Translation
- **Per-script Romanization toggles**: Japanese, Korean, Chinese, Russian, Ukrainian, Serbian, Bulgarian, Belarusian, Kyrgyz, Macedonian, Hindi, Punjabi.
- `LyricsRomanizeAsMainKey` (show romanized text as primary), `LyricsRomanizeCyrillicByLineKey`.
- **Translation (`LyricsTranslationHelper.kt`)**:
  - Built-in Google Translate integration.
  - OpenAI-compatible AI translation (`AiProviderKey`, `OpenRouterBaseUrlKey`, `OpenRouterApiKey`, `OpenRouterModelKey` — presets include API Route `claude-fable-5-1` and AI/ML API `openai/gpt-4o-mini`).
  - DeepL integration (`DeeplApiKey`, `DeeplFormalityKey`).
  - `TranslateModeKey`, `TranslateLanguageKey`, `AutoTranslateKey`.

---

## 5. Animations, Transitions & Haptics Inventory

| Feature | Implementation / Details |
| --- | --- |
| **Launch Intro** (`LaunchIntro.kt`) | Near-black splash with rippling rings, light burst, and logo settle; fades into pre-loaded app underneath. Tap/back to skip; skipped on links/widgets/shortcuts/notifications; silent when media is playing or phone muted. Toggleable via `LaunchIntroKey`. |
| **Material 3 Emphasized Easing** | App-wide fluid transitions with `EnableHighRefreshRateKey` support for 90/120Hz displays. |
| **Music Flow Lyrics Pair Slide** | 50ms position sampling; 280ms upward slide/fade (`24dp` incoming travel, `12dp` outgoing travel, `180ms` outgoing fade) with smooth height change; backward seeks reverse direction; respects reduced motion. |
| **Echo Wrapped Story** (`WrappedScreen.kt`) | 18-segment top progress bar; tap left/right, hold-to-pause, horizontal swipe, swipe-down dismiss; adaptive `AuroraBackground` gradients; interactive `AlbumCrate3D`, `BookCover3D`, `ArtistTradingCardView`, genre tap-to-sample, listening age guess-before-reveal; respects `ANIMATOR_DURATION_SCALE == 0f`. |
| **Heart Burst** (`HeartBurstIcon.kt`) | Animated burst effect on like/double-tap. |
| **Playing Indicator** (`PlayingIndicator.kt`) | Animated equalizer bars on active track. |
| **Shimmer Placeholders** (`ui/component/shimmer/`) | `ShimmerHost`, `ButtonPlaceholder`, `GridItemPlaceholder`, `ListItemPlaceholder`, `TextPlaceholder`. |
| **Song Share Card GIF** | Animated loop glow + equalizer bars around static cover art. |
| **Squiggly / Wavy Slider** | Continuous sine-wave animated progress bar while playing. |
| **Haptics System** (`HapticsSettings.kt`) | Master toggle `EnableHapticsKey`; 3-level `HapticIntensity` (`LIGHT` 0.4x, `MEDIUM` 0.75x, `STRONG` 1.0x); granular toggles for click, long-press, scroll-edge, and slider ticks. |
| **Custom Nav Bar Collapse** | Smooth scroll-linked collapse on default nav bar / shrink on floating tab bar. |

---

## 6. Audio Pipeline, DSP, Equalizer & Crossmix (DJ Mix)

### 6.1 Streaming & Extensions
- **Audio Quality (`AudioQuality`)**: `AUTO`, `LOW` (~64 kbps, 29 MB/hr), `MEDIUM` (~160 kbps Opus, 77 MB/hr), `HIGH` (320 kbps addon, 144 MB/hr), `LOSSLESS` (FLAC/ALAC up to 24-bit/192kHz via addon, 300+ MB/hr), `OPUS`. Separate Wi-Fi (`AudioQualityWifiKey`) and cellular (`AudioQualityCellularKey`) presets + `DataSaverEnabledKey`.
- **Playback Engines (`PlaybackEngine`)**: `POTOKEN`, `BRAVEPIPE`, `AUTO`.
- **Third-Party Extension Sources** (`ExtensionSettings.kt`): Custom server URLs for 320 kbps & Lossless FLAC/ALAC extensions, `PreferExtensionAudioKey`, `PreferredAudioAddonIdKey`, `JioSaavnSourceEnabledKey`, `MonochromeSourceEnabledKey`, `ShowAudioFallbackToastKey`.
- **Network**: `EnableCronetKey` (HTTP/3), `ForceOpusKey`, `IpVersionKey`, Proxy settings (`ProxyEnabledKey`, `ProxyUrlKey`, `ProxyTypeKey`, `ProxyUsernameKey`, `ProxyPasswordKey`).
- **Preloading & Gapless**: `PreloadNextSongEnabledKey`, `PreloadNextSongLimitKey`, `CrossfadeGaplessKey`, `AudioOffload`.
- **Normalization & Silence**: `AudioNormalizationKey`, `AudioLoudnessPreset` (`QUIET` -6dB, `NORMAL` 0dB, `LOUD` +3dB, `AGGRESSIVE` +7dB), `SkipSilenceKey`, `SkipSilenceInstantKey`, `VarispeedKey`.

### 6.2 Audio Lab & DSP (`AudioLabScreen.kt`, `audio-dsp`, `dsp-core`, `rust/echo_dsp`)
- **Connected Signal Path Hero Card**: Live visual chain showing EQ → Widener → Progenitor Reverb → Spatial 8D → USB DAC.
- **Equalizer & AutoEq** (`EqScreen.kt`, `AxionEqScreen.kt`, `CircularEqControl.kt`, `AutoEqBottomSheet.kt`): Parametric EQ with `BiquadFilter`s, saved profiles, AutoEq headphone correction import/parser (`ParametricEQParser.kt`).
- **Progenitor Studio Reverb** (`SpatialReverbAudioProcessor.kt`): Multiple presets, room size & wet sliders.
- **Spatial 8D Orbit**: Speed and depth sliders (`DspSpatial8dEnabledKey`, `DspSpatial8dSpeedKey`, `DspSpatial8dDepthKey`).
- **Stereo Widener, Crossfeed, Bass Boost, Virtualizer** (`StereoWidenerAudioProcessor.kt`, `SpatialAudioStrengthKey`, `CrossfeedEnabledKey`, `BassBoostKey`, `VirtualizerKey`).
- **Peak Limiter** (`PeakLimiter.kt`) & **Automix Ducking** (`AutomixDuckAudioProcessor.kt`).

### 6.3 USB DAC Bit-Perfect Output (`usbaudio`, `rust/echo_usbaudio`)
- Custom UAC driver bypassing Android OS resampling (`libusbaudio_driver.so`).
- USB descriptor parser, lock-free SPSC ring buffer, `BitPerfectPcm`, `DacCapabilities`/`DacFormat`.
- `EnableBitPerfectUsbDacKey`, `UsbDacVolumeModeKey` (hardware/software volume modes).
- Real-time Bluetooth codec telemetry (`LDAC`, `aptX HD`, `LC3`) via `BluetoothUtils.kt`.

### 6.4 Crossfade & Mix (Beta) / Crossmix DJ Engine (`TransitionsSettings.kt`, `playback/mix/`)
- **Standard Crossfade**: Enable toggle, 1–15s duration slider, gapless album bypass (`CrossfadeGaplessKey`), manual skip crossfade (`CrossfadeManualSkipKey`), equal-power curve (`EqualPowerCurve.kt`).
- **Automix / Crossmix**: On-device ONNX beat tracker (`beat_this_final0_q8.onnx`) + Silero vocal detector (`vocals_umxhq_int8.onnx`) + stem separation (`StemSeparator.kt`) + tempo-stretching (`TimeStretcher.kt`).
- **27 DJ Transition Styles (`CrossmixStyle`)**:
  - *Everyday*: `SilkBlend`, `BassSwap`, `FilterSweep`, `EchoOut`, `VocalHandoff`, `DropCut`, `HarmonicGlide`, `FarAway`, `Dampen`
  - *Lift (Energy rise)*: `HighPassLift`, `Backspin`, `LoopRoll`, `RiserBuild`, `ThunderDrop`
  - *Fall (Energy drop)*: `TapeStop`, `PowerDown`, `Downlifter`
  - *Flavour*: `DubThrow`, `ReverbWash`, `RewindWash`, `StutterGate`, `PhaserGlide`, `LofiMelt`, `SpatialOrbit`, `DopplerPass`, `GateFade`, `BreakdownBridge`
- Auto vs Manual mode, length selector (`CrossmixLengthKey`), stunts/special exit FX toggle (`CrossmixStuntsKey`, `AutomixSpecialEffectsKey`), debug overlay (`AutomixDebugOverlayKey`).

---

## 7. Screens Inventory

- **Discovery & Home**: `HomeScreen`, `ExploreScreen`, `ChartsScreen`, `MoodAndGenresScreen`, `NewReleaseScreen`, `BrowseScreen`, `YouTubeBrowseScreen`, `MusicFlowScreen` (Resso-style vertical swipe discovery), `AmbientModeScreen` (ambient glow + canvas visual mode).
- **Search**: `SearchScreen`, `LocalSearchScreen`, `OnlineSearchScreen`, `OnlineSearchResult`, `DiscoverCategories`, `SuggestionRegionSheet` (40+ countries), `AppleMusicScraper` / `TabNewsSuggestion`.
- **Library**: `LibraryScreen`, `LibrarySongsScreen`, `LibraryAlbumsScreen`, `LibraryArtistsScreen`, `LibraryPlaylistsScreen`, `LibraryMixScreen`, `LibraryPodcastsScreen`, `LibrarySpotifyScreen`, `LocalSongScreen` (with folder include/exclude filter & min duration).
- **Details**: `AlbumScreen`, `ArtistScreen`, `ArtistAlbumsScreen`, `ArtistSongsScreen`, `ArtistItemsScreen`, `CanvasAlbum`, `PodcastsScreen`, `PodcastVideoScreen`.
- **Playlists**: `LocalPlaylistScreen`, `OnlinePlaylistScreen`, `AutoPlaylistScreen`, `TopPlaylistScreen`, `BottomPlaylistScreen`, `CachePlaylistScreen`, `SpotifyPlaylistDetailScreen`, `AiModifyPlaylistDialog`.
- **Recognition & Social**: `RecognitionScreen` (Echo Find via C++ `vibrafp`/ShazamKit), `RecognitionHistoryScreen`, `ListenTogetherScreen` (protobuf group listening).
- **Stats & Recap**: `StatsScreen`, `ListeningSummaryScreen`, `ActivityHistory`, `DetailedListeningHistoryScreen`, `WrappedScreen` (18-slide Echo Wrapped + `ListeningReceiptSheet` + `WrappedShareEditor`).
- **Accounts & Imports**: `AccountScreen`, `LoginScreen`, `SpotifyLoginScreen`, `SpotifyImportScreen`, `WelcomeDialog`, `CrashActivity`.
- **Settings** (searchable via `SearchableSettings.kt`, Account-first layout):
  `SettingsScreen`, `AccountSettingsScreen`, `EchoConnectSettingsScreen`, `AppearanceSettings`, `ThemeScreen`, `FontSelectionScreen`, `AppIconSettingsScreen`, `GlassEffectSettings`, `HapticsSettings`, `PlayerSettings`, `TransitionsSettings`, `AudioLabScreen`, `EqScreen`/`AxionEqScreen`, `AmbientSettingsScreen`, `MusicFlowSettings`, `ContentSettings`, `AiSettings`, `ExtensionSettings`, `StorageSettings`, `BackupAndRestore`, `PrivacySettings`, `BlockedArtistsScreen`, `DislikedSongsScreen`, `LastFMSettingsScreen`, `DiscordSettings` (+ `DiscordExperimental`, `DiscordTokenWebView`), `ListenTogetherSettings`, `JellyfinScreens`, `NavidromeScreens`, `TroubleshootScreen`, `UptimeScreen`, `UpdateSettings`, `AboutScreen`.

---

## 8. Offline Downloads, Caching & Export

- Dedicated download manager (`DownloadUtil` / Media3 offline downloads) for tracks, albums, and playlists.
- `DownloadOnWifiOnlyKey`, `DownloadWithMetadataKey`.
- `AutoDownloadOnLikeKey`, `AutoDownloadOnListenKey`, `AutoDownloadLimitKey` (10 / 25 / 50 / 100 / Unlimited via `EnumDialog`).
- **Export to Device Storage**: `ExportDirectoryUriKey`, `EnableExportAsMp3Key`, progress tracking (`ExportProgressKey`), exported playlist view.
- **Cache Controls**: `MaxSongCacheSizeKey`, `MaxImageCacheSizeKey`, `CachePlaylistScreen`.

---

## 9. Playlists, AI & Recommendations

- **Auto Playlists** (individually toggleable in Library): Liked, Downloaded, Exported, Top (`MyTopFilter`: `ALL_TIME`, `DAY`, `WEEK`, `MONTH`, `YEAR`), Bottom (least played), Cached, Uploaded.
- **Sorting & Views**: `LIST`/`GRID`, `GridItemSize` (`BIG`/`SMALL`), per-tab sort types & descending flags (`CREATE_DATE`, `NAME`, `ARTIST`, `YEAR`, `SONG_COUNT`, `LENGTH`, `PLAY_TIME`, `LAST_UPDATED`, `CUSTOM`).
- **AI Playlists & Echo Brain** (`ai/`, `generate/`):
  - `CreateAiPlaylistDialog.kt` & `AiModifyPlaylistDialog.kt`.
  - `CreateFromTasteDialog.kt` (`CreateFromTasteDailyKey`).
  - `AiRecommendationWorker.kt` (`AiRecommendationsKey`), `RecommendationSource` (`YOUTUBE` / `SPOTIFY`), weather-aware folder (`ai/weather`).
  - `LocalTasteEngine.kt`, `TasteProfileProvider.kt`, `RecommendationEngine.kt`.
  - `BlockedArtistsKey` & `DislikedSongsKey`.
- **Import/Backup**: Spotify playlists import, M3U & CSV import, full library backup & restore.
- **Podcasts**: Hide played episodes (`PodcastHidePlayedKey`), episode progress sync (`EpisodeProgress.kt`, `EpisodeDetails.kt`, `EpisodeControls.kt`).

---

## 10. Connectivity, Integrations & Platform Features

- **Echo Connect (`lansync/`, `docs/ECHO_CONNECT.md`)**: Zero-cloud local Wi-Fi mDNS (`_echomusic._tcp.`) + ADB fallback (`45870`/`45871`) linking Android & Desktop. 6-digit pairing code (refreshes every 60s), automatic Google account transfer, bidirectional local playlist & podcast progress sync, Android → Desktop Spotify playlist sync, 5-min auto-sync + Force Sync + activity log, seamless playback handoff & full remote control.
- **Listen Together (`listentogether/`, `listentogether.proto`)**: Synced group listening rooms with invite codes, host approval (`ListenTogetherAutoApprovalKey`), volume sync, smart resync, blocked users, top bar shortcut.
- **Cloud Servers (`cloud/`)**: Native **Jellyfin** & **Navidrome** client integration.
- **Scrobbling & Social**: Last.fm (scrobble, now playing, send likes, configurable delay %/seconds & min duration), ListenBrainz, Discord Rich Presence (custom status, activity type/name/details/state, platform, custom large/small images, 2 custom buttons, show when paused), Odesli / Song.link cross-platform sharing.
- **Hardware / System**:
  - **Android Auto** with browse tree & voice search + `AutoplayOnAutomotiveConnectKey`.
  - **Google Cast** (`EnableGoogleCastKey`) with device picker.
  - **Smart Playback**: `PauseOnMute`, `ResumeOnBluetoothConnectKey`, `ScreenOffVolumeKeyControlsKey`, `StopMusicOnTaskClearKey`, `AutoSkipNextOnErrorKey`, `SponsorBlockEnabledKey`.
  - **Set as Ringtone** (`RingtoneTrimmerDialog.kt`, `RingtoneProgressDialog.kt`, `RingtoneViewModel.kt`).
  - **Quick Settings Tile** (`MusicRecognizerTileService.kt`) for instant Echo Find.
  - **11 Home-Screen Widgets** (`widget/`): Standard `MusicWidget`, `EchoModernWidget`, `EchoSlimWidget`, `EchoSquareWidget`, `EchoVintageWidget`, `EchoVinylWidget`, `TurntableWidget`, `EchoShowcaseWidget`, `EchoAdaptiveWidget` (with queue service), `PlaylistWidget`, `MusicRecognizerWidget`.

---

## 11. Local Database Schema (`MusicDatabase` v52)

Entities in `:core`:
`SongEntity`, `ArtistEntity`, `AlbumEntity`, `PlaylistEntity`, `SongArtistMap`, `SongAlbumMap`, `AlbumArtistMap`, `PlaylistSongMap`, `SearchHistory`, `FormatEntity`, `LyricsEntity`, `Event`, `RelatedSongMap`, `SetVideoIdEntity`, `PlayCountEntity`, `RecognitionHistory`, `SpeedDialItem`, `BeatInfoEntity`, `MixSourceEntity`, `SongPlayStatsEntity`, `RecommendationExclusionEntity`, `TasteProfileEntity`, plus views `SortedSongArtistMap`, `SortedSongAlbumMap`, `PlaylistSongMapPreview`.

---

## 12. Notable Gaps / Ideas for Surf to Adopt or Improve

1. **Multi-theme Architecture**: Echo Music excels by offering Material You, Nothing OS (dot-matrix monochrome + `#D71921`), Cyberpunk (cut corners + neon glow), OLED Pure Black, and Liquid Glass under one token system.
2. **Modular Lyrics Pipeline**: User-reorderable 9-provider waterfall with 10 distinct rendering/animation modes (word-level Apple, karaoke, metro, glow, slide) + romanization for 12 scripts + AI/DeepL/Google translation.
3. **DJ Crossmix + Audio Lab**: Visual connected signal path card, AutoEq profiles, Progenitor Reverb, Spatial 8D, USB DAC bit-perfect driver, and 27 beat-matched transition styles.
4. **Live Previews in Settings**: Interactive `GlassLivePreviewCard` and `PlayerLivePreviewCard` that tap-to-scroll directly to the matching setting row.
5. **Discovery & Recap**: Vertical-swipe Music Flow (Resso-style), 18-slide Echo Wrapped story with 3D crate/book/card interactions, and 9:16 PNG/GIF share cards.
6. **Hardware/Ecosystem Polish**: 11 widget styles (vinyl/turntable/adaptive), Quick Settings recognition tile, Ringtone trimmer, Echo Connect LAN handoff, Listen Together protobuf rooms, Jellyfin/Navidrome.
