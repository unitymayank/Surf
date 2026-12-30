# SimpMusic — Exhaustive Feature, UI, Animation & Architecture Inventory

- **Source repo:** `https://github.com/maxrave-dev/SimpMusic` (shallow-cloned to `/tmp/refs/SimpMusic`, with `core` submodule `https://github.com/maxrave-dev/core` checked out at `f8187363213ddb0a5382546fbfcb84a2f656feb0`)
- **Architecture:** Compose Multiplatform (Android, iOS, Desktop JVM + optional `desktopRust` renderer + `desktopServer`) using Clean Architecture / MVVM, Koin DI, Room KMP (DB v35), Media3/ExoPlayer on Android.
- **Build variants:** `Full` (Sentry crashlytics/analytics, Google Cast, Last.fm, Discord OAuth) and `FOSS` (no tracking, no Play Services, token-based Discord RPC). Also `vivoAndroidApp` for vivo Origin Island / music widget.
- **License note:** GPL-3.0 with Section 7 additional terms (no closed-source reuse, attribution required, different name/ID/icon, no AI training). *Reference inventory only — do not copy code verbatim.*

---

## 1. Module Structure

| Layer | Modules |
|---|---|
| App entrypoints | `:androidApp`, `:vivoAndroidApp`, `:composeApp`, `:desktopApp`, `:desktopServer`, `:iosFramework` (opt-in) |
| Core | `:common`, `:data`, `:domain` |
| Media | `:media3`, `:media3-ui`, `:media-jvm`, `:media-jvm-ui` |
| Services | `:kotlinYtmusicScraper`, `:lyricsService`, `:spotify`, `:aiService`, `:autoEqService`, `:ktorExt`, `:kizzy`, `:discord`, `:listenTogether`, `:loginSync`, `:listenbrainz`, `:librefm`, `:teal`, `:lanCast` |
| Variant shims | `:cast` / `:cast-empty`, `:crashlytics` / `:crashlytics-empty`, `:lastfm` / `:lastfm-empty` |

---

## 2. Navigation Graph & Screens

All destinations live in `composeApp/.../ui/navigation/destination/` and graphs in `ui/navigation/graph/` (`AppNavigationGraph`, `HomeScreenGraph`, `LibraryScreenGraph`, `ListScreenGraph`, `LoginScreenGraph`).

### 2.1 Home & Discovery
- **HomeScreen** (`HomeDestination`): Home feed, Moods & Genres chips/grid, Quick Picks, Charts (YouTube Music + SimpMusic Chart `chart.simpmusic.org`), New Releases, Podcasts, Replay Mix / Mix for You, Wrapped entry card, Help & Feedback entry.
- **MoodScreen** (`MoodDestination`): Category browse with cached mood/genre artwork (`moodAndGenresCache`, `moodArtworkCache`).
- **BrowseScreen** (`BrowseDestination`): Generic InnerTube browse continuation pages.
- **PodcastsScreen** (`PodcastsDestination`): Podcast show & episode listing with resume-position support.
- **NotificationScreen** (`NotificationDestination`): Followed-artist new release notifications (RSS + WorkManager `RssFeedNotifyWork` / `NotifyWork`).
- **RadioBuilderScreen** (`RadioBuilderDestination`): Custom radio builder combining multiple artists, songs, and genres (`RadioBuilderPage`).
- **SearchScreen** (`SearchDestination`): Universal YouTube/YouTube Music search with suggestions, history, filters, song recognition (Shazam-based) integration & recognition history (`RecognitionHistory`, `RecognitionTileService` Quick Settings tile).

### 2.2 Library & Lists
- **LibraryScreen** (`LibraryDestination`): Library hub with playlists, albums, artists, podcasts, downloaded tracks, listening history, AI Taste Card (`TasteCard`, `ShareTasteSheet`).
- **LibraryDynamicPlaylistScreen** (`LibraryDynamicPlaylistDestination`): Dynamic collections (Liked, Downloaded, Top Played, etc.).
- **LocalPlaylistScreen** (`LocalPlaylistDestination`): Local playlist CRUD, custom drag-drop reordering (`RememberDragDropState`), sort filters (`older_first`, `newer_first`, `title`, `custom_order`), sync with YouTube Music, multi-select (`SongSelectionState`, `SongSelectionTopAppBar`, `SelectedSongsBottomSheet`), auto-download new tracks.
- **MixForYouScreen** (`MixForYouDestination`): Personalized daily Replay Mix / Mix for You.
- **LibraryWrappedTab**: In-library entry to monthly/yearly Wrapped recap playlists.
- **AlbumScreen** (`AlbumDestination`), **MoreAlbumsScreen** (`MoreAlbumsDestination`), **ArtistScreen** (`ArtistDestination`, with optional YouTube channel subscribe sync), **PlaylistScreen** (`PlaylistDestination`).

### 2.3 Player & Now Playing
- **MiniPlayer**: Persistent mini-player bar with play/pause, swipe/progress, expandable into `NowPlayingScreen`.
- **NowPlayingScreen** (`ArtworkPagerLogic`, `NowPlayingContentState`): Fullscreen player supporting **4 distinct styles** selectable via `nowPlayingStyle`:
  1. **Spotify / Classic** (`NowPlayingContentSpotify`)
  2. **Material 3 Expressive** (`NowPlayingContentM3Expressive`, `ExpressiveTransportRow`, `WavySeekBar`, `NowPlayingExpressiveCards`)
  3. **Apple Music** (`NowPlayingContentAppleMusic`, `AppleMusicMeshBackdrop`, `AppleMusicLyricStrip`, `AppleMusicLyricsView`, `AppleMusicQueueView`, `AppleMusicOutputSheet`, `AppleMusicShared`) — gated on Android 12+ for full blur/glass
  4. **SoundCloud** (`NowPlayingContentSoundCloud`, `SoundCloudWaveform` with real audio waveform extraction via `PlaybackWaveforms`, `WaveformAudioSink`, `WaveformReader`)
- **FullscreenPlayer** (`FullscreenDestination`): Landscape / fullscreen video & lyrics mode (1080p video with subtitles).
- **CommentsBottomSheet**: Read YouTube comments in Now Playing; post, reply, and like comments when signed in.
- **QueueSheet / QueueList**: Reorderable drag-and-drop queue (`QueueDragState`, `QueueListState`).
- **ShareItemSheet / ShareImageSheet**: Share track/album/playlist cards as images (`Capturable`).

### 2.4 Analytics & Wrapped
- **AnalyticsScreen** (`AnalyticsDestination`): On-device listening analytics (`AnalyticsCharts`, `AnalyticsDateRangeDialog`, `ListeningCalendar`, `ListeningReceipt`):
  - Period navigator & custom date ranges
  - Headline count & quick facts
  - Music ratio section
  - Listening fingerprint
  - Listening clock (24h distribution)
  - Decade distribution
  - Top genres (`song.genres`)
  - Listening calendar with milestones
  - Recently played (with timestamps)
  - Top artists, albums, tracks
  - Shareable **Listening Receipt** card
- **WrappedScreen** (`WrappedDestination`, `WrappedNotEnoughDataScreen`, `WrappedTokens`, `WrappedFormat`): Year-in-music & monthly recap story cards:
  - `WrappedOpeningCard`
  - `WrappedMinutesCard`
  - `WrappedTopTracksCard`
  - `WrappedTopArtistsCard`
  - `WrappedTopAlbumsCard`
  - `WrappedDecadesCard`
  - `WrappedClockCard`
  - `WrappedBiggestDayCard`
  - `WrappedTypeCard` (listener archetype)
  - `WrappedShareCard`

### 2.5 Social, Sync & Settings
- **ListenTogetherScreen** & **ListenTogetherSettingsScreen**: Shared synchronized listening rooms, join via QR code (`QrCodeImage`) or link, compatible with Metrolist (`:listenTogether`).
- **ScrobblingScreen**: Last.fm, ListenBrainz (incl. self-hosted `apiBase` & offline queue retry), Libre.fm, teal.fm (ATProto `fm.teal.actor.status` now-playing + scrobbling).
- **AndroidAutoScreen**: Configure pinned playlists (`CarPinnedPlaylistEntity`) for Android Auto.
- **MediaQualityScreen**: Audio/video streaming & download quality settings.
- **EqualizerSection**, **AutoEqPicker**, **AudioEffectsSection**: Full DSP controls (see §4).
- **SettingScreen** (`SettingsDestination`): Searchable settings (`search_settings`) covering Help & Feedback, Login/Library Sync, UI/Theme/App Icon, Playback, Audio/DSP, Lyrics, SponsorBlock, Downloads/Cache, AI Provider, Scrobbling, Discord RPC, Proxy, Auto-Backup, Updates, About/App Log (`AppLogScreen`, `CreditScreen`).
- **Login Screens**: `LogInScreen` (YouTube multi-account with `authUser`, `pageId`, `dataSyncId`, `visitorData`), `SpotifyLoginScreen`, `DiscordLoginScreen` (token), `DiscordOAuthLoginScreen` (OAuth), `LastfmLoginScreen`.

### 2.6 Android Platform Integrations
- **Home screen widgets** (`androidApp/.../ui/widget/`):
  - `TurntableWidget`
  - `PlaylistsWidget`
  - `ListeningInsightsWidget`
- **Quick Settings Tile**: `RecognitionTileService` (song recognition).
- **Android Auto** (`core/media/media3/.../carapp/`): `SimpMusicCarAppService`, `LibraryTabCarScreen`, `MediaListCarScreen`, `NowPlayingCarScreen`, `QueueCarScreen`, `SearchCarScreen`, online browse + voice requests + pinned playlists.
- **App Icon Picker**: `LIQUID_GLASS`, `OLD_SCHOOL`, `MINIMALISM_LIGHT`, `MINIMALISM_DARK` (+ pixel icon on iOS).
- **Background Workers**: `AutoBackupScheduler`/`Worker`, `LibrarySyncScheduler`/`Worker`, `RssFeedNotifyWork`, `NotifyWork`.

---

## 3. Lyrics Engine, Styles & Romanization

### 3.1 Lyrics Sources (`LyricsSource` enum — user-reorderable priority list)
Stored as ordered CSV `id:enabled` (`simpmusic:1,lrclib:0,...`):
1. `SIMPMUSIC` (`simpmusic`) — supports word-by-word times, community voting (`VoteLyricsDialog`), contribute/upload & delete (`DeleteBody`, `LyricsBody`, `TranslatedLyricsBody`, `AudioAnalysisBody`), share saved lyrics (`ShareSavedLyricsDialog`)
2. `SPOTIFY` (`spotify`) — requires sign-in (`spdc` / personal token)
3. `LRCLIB` (`lrclib`) — supports word times
4. `BETTER_LYRICS` (`better_lyrics`) — supports word times
5. `LRC_RED` (`lrc_red`) — supports word times
6. `KUGOU` (`kugou`) — zlib-inflated (`InflateZlib`, `KuGouLyricsParser`), word times
7. `NETEASE` (`netease`) — `NetEaseLyricsParser`, word times
8. `YOUTUBE` (`youtube`) — transcripts/captions (off by default unless selected; separate toggle `youtubeTranscriptForVideos` and `youtubeAutoCaptions`)

Additional parsers: `LrcTextParser`, `LyricsfileParser`, `TimedPieces`.
Additional controls:
- `preferWordSyncedLyrics`: keep querying downstream sources if an earlier source only has line-synced lyrics.
- Per-song version picker (`FindLyricsSheet`, `LyricsSourcesSheet`, `LyricsEntity.pickedFrom`/`pickedId`).
- Signed, unbounded **timing offset** (`lyricsOffsetMs`) applied at read time (`position - offset`) to compensate for Bluetooth latency without mutating cached lyrics or community DB.
- User-created synced lyrics (line-by-line or word-by-word) for songs without lyrics.
- Share lyrics as image (`ShareLyricsSheet`, `ShareLyricsCard`, `ShareLyricsLines`, `ShareLyricsSelection`).

### 3.2 Lyrics Display Styles
Independent of `nowPlayingStyle` (`lyricsStyle` setting):
- **Classic** (`LYRICS_STYLE_CLASSIC`)
- **Apple Music** (`LYRICS_STYLE_APPLE_MUSIC`) — word-by-word karaoke sweep (`AppleMusicLyricsView`, `AppleMusicLyricStrip`, `rememberSweepPlayhead`)
- **Fullscreen landscape lyrics** (`FullscreenLyricsContent`)
- **Animated beat-pulsing background** (`LyricsFlowBackground` with `ANIMATED_LYRICS_BACKGROUND_KEY`, `LYRICS_BACKGROUND_PULSE_KEY`, platform blur fallback via `isLyricsBlurSupported`)

### 3.3 On-Device Romanization (20 languages, per-line script detection)
`RomanizationLanguage` enum in `core/domain/.../lyrics/RomanizationLanguage.kt`:
- CJK: `JAPANESE` (Kana wins over Han), `KOREAN` (`HangulRomanizer`), `CHINESE` (`RomanizationDictionaryPack`)
- Indic: `HINDI`, `PUNJABI`, `BENGALI`, `GUJARATI`, `TAMIL`, `TELUGU`, `KANNADA`, `MALAYALAM` (`BrahmicRomanizer`, `IndicRomanizer`)
- Cyrillic (distinctive-letter heuristic disambiguation): `RUSSIAN`, `UKRAINIAN`, `SERBIAN`, `BULGARIAN`, `BELARUSIAN`, `KYRGYZ`, `MACEDONIAN` (`CyrillicRomanizer`)
- Other: `GREEK`, `GEORGIAN` (`AlphabetRomanizers`)

### 3.4 AI Lyrics Translation & Taste Reading (`:aiService`)
Structured JSON-schema translation preserving exact line indices (auto-detects source language, skips translation if same as target).
Supported `AIHost` providers:
- `GEMINI` (default model `gemini-2.0-flash`)
- `OPENAI` (default model `gpt-4o`)
- `OPENROUTER`, `GROQ`, `DEEPSEEK`, `MISTRAL`, `XAI`, `TOGETHER`, `FIREWORKS`, `CEREBRAS`, `ANTHROPIC` (native `/v1/models` endpoint)
- `KILO` (free router `kilo-auto/free`, anonymous requests via `DropEmptyBearer` plugin, no API key required)
- `CUSTOM_OPENAI` (arbitrary base URL, headers, model ID)

---

## 4. Audio Engine, Playback & DSP (`core/media/media3`)

- **Playback core:** `SimpleMediaService`, `ExoPlayerAdapter`, `CrossfadeExoPlayerAdapter`, `DelegatingForwardingPlayer`, `SimpleMediaSessionCallback`, `MergingMediaSourceFactory`, `LiveStreamPlayback` (YouTube Music live stations), `BetterShuffleOrder`.
- **Stream quality:** Up to 256kbps Opus/AAC for YouTube Music Premium; 1080p video option with subtitles (`youtubeSubtitleLanguage`); `preferredAudioLanguage` for multi-track/dubbed videos.
- **Audio output routing:** `AudioOutputRouter`, `TrackFollowingOutputProvider`, `AppleMusicOutputSheet` (per-app output selection: speaker, headphones, Cast, LAN Cast without moving other apps' audio).
- **Casting:** Google Cast (`CastHandoffManager`, `CastStreamResolver`, Full build) + LAN Cast (`:lanCast`, `LanCastHandoff`, `RemoteRendererPlayer`).
- **Crossfade:** Duration (`CROSSFADE_DURATION_AUTO = 0` or custom), **DJ-style** mode (`crossfadeDjMode`, `CrossfadeFilterAudioProcessor`, `CrossfadeEffects`), and `crossfadeSkipAlbum` (skip crossfade between consecutive tracks of the same album).
- **Playback modifiers:** Volume normalization (`normalizeVolume`), skip silence (`skipSilent`), playback speed (`playbackSpeed`), pitch (`pitch`), pause when muted (`pauseWhenMuted`), resume long tracks/podcasts (`resumeLongTracks`, `PlaybackPositionEntity`), save state/queue (`saveStateOfPlayback`, `saveRecentSongAndQueue`), kill service on exit (`killServiceOnExit`), endless queue (`endlessQueue`), radio audio-only (`radioAudioOnly`), skip AI-generated artists in radio via AiSList (`skipAiArtists`), skip disliked songs (`skipDislikedSongs`), sleep timer with fade-out (`SleepFadeAudioProcessor`).
- **10-band Built-in Equalizer** (`EqualizerAudioProcessor`, `BiquadFilter`):
  - ISO bands: 31, 62, 125, 250, 500 Hz, 1, 2, 4, 8, 16 kHz + preamp headroom calculation
  - **22 built-in presets**: Flat, Acoustic, Bass booster, Bass reducer, Classical, Dance, Deep, Electronic, HipHop, Jazz, Latin, Loudness, Lounge, Piano, Pop, RnB, Rock, Small speakers, Spoken word, Treble booster, Treble reducer, Vocal booster
  - Custom saved presets (`EqualizerPresetEntity`)
  - **Per-output EQ curves** (`EqualizerOutputEntity`, `equalizerPerOutput`)
  - **AutoEq headphone profiles** (`:autoEqService`, `AutoEqEntryEntity`, `AutoEqCurveEntity`, `AutoEqIndexMetaEntity`)
  - Android system equalizer toggle (`EQUALIZER_TYPE_BUILT_IN` vs `EQUALIZER_TYPE_SYSTEM`)
- **Audio Effects chain** (`AudioEffects`, `StereoEffectsAudioProcessor`):
  - **Delay/Echo** (`EchoAudioProcessor`, `EchoKernel`): `delayTimeMs`, `delayFeedback` (0..0.9), `delayMix` (0..1)
  - **Convolution Reverb** (`ConvolutionReverbAudioProcessor`, `PartitionedConvolver`): `ROOM` (600ms), `HALL` (2200ms), `PLATE` (1500ms), `CATHEDRAL` (4000ms) + `reverbMix`
  - **8D Audio** (`EightDAudioProcessor`, `EightDKernel`, `EightDOrbit`): direction + period (3..30s in 0.5s increments)
  - **Modulation** (`ModulationType`): `CHORUS`, `FLANGER` (speed 0.1..5Hz, depth, mix)
  - **Distortion/Overdrive**: `distortionAmount` (0..1)
  - **Crossfeed** (`CrossfeedLevel` — bs2b presets): `LIGHT` (650Hz, 9.5dB), `MEDIUM` (700Hz, 6.0dB), `STRONG` (700Hz, 4.5dB)
  - **Night Mode / Compressor** (`NightLevel` — ffmpeg `acompressor` params): `LIGHT` (-20dB, 1.5:1), `MEDIUM` (-26dB, 2.0:1), `STRONG` (-32dB, 3.0:1)
  - **Output Mix**: Mono toggle + L/R stereo balance (-1..1)
- **Waveforms:** `Fft`, `PlaybackWaveforms`, `WaveformAudioSink`, `WaveformReader` (drives `SoundCloudWaveform`).

---

## 5. Theme, Visual Language & Animations

- **Color & Theme** (`Theme.kt`, `Color.kt`):
  - Material 3 Expressive (`MaterialExpressiveTheme`, `MaterialKolor` `PaletteStyle.TonalSpot`).
  - Seed color: `#8ECAE6` (`seed`).
  - Theme modes: `SYSTEM`, `DARK`, `LIGHT` (neutral grey `#FAFAFA` page surface ramp via `withNeutralLightSurfaces()`), `AMOLED` (pure `#000000`).
  - Color sources: `DEFAULT`, `WALLPAPER` (Material You dynamic color), `CUSTOM` (arbitrary ARGB hex).
  - Immersive dark override via `ForceDarkContent` / `SheetTheme` (keeps player dark even in light mode while letting sheets follow app theme).
  - Brand typography: Poppins or system font (`LocalSystemFont`), configurable `TextSize` scale, optional marquee toggle (`LocalTitleMarquee`).
  - `ArtworkShape = RoundedCornerShape(4.dp)` for consistent cover art corners.
- **Liquid Glass**:
  - `LiquidGlassContainer`, `LiquidGlassAppBottomNavigationBar`, `GlassLuminance` (inspired by Kyant's `AndroidLiquidGlass`).
  - Global toggle `LocalLiquidGlassEnabled` (`enableLiquidGlass`).
- **Key Animations & Visual Effects**:
  - `AppleMusicMeshBackdrop`: dual-bitmap artwork mesh gradient with `tween(MESH_FADE_MS, easing = FastOutSlowInEasing)` crossfade and `Modifier.blur` / `softSigmaOf` scrim.
  - `LyricsFlowBackground`: continuous `withInfiniteAnimationFrameNanos` rotating/drifting blurred artwork backdrop reacting to playback pulse (`rememberSweepPlayhead`), guarded by `isLyricsBlurSupported`.
  - `NowPlayingContentM3Expressive`: `animateColorAsState(tween(800))` seed color transitions, `animateFloatAsState` controls alpha, `animateContentSize()` morphs, `WavySeekBar` animated wavy playback progress track.
  - `SoundCloudWaveform`: real-time scrubbed amplitude bar visualizer with `rememberSteadyPlayhead`.
  - `HeartBurstEffect`: linear-eased particle burst animation on like/double-tap.
  - `SearchBarTransition`, `CollapsingToolbar`, `YouTubeLikedGlyph` (animated like glyph).
  - `ArtworkPagerLogic`: horizontal swipe pager to skip tracks.

---

## 6. External Integrations & APIs

- **YouTube Music / InnerTube** (`:kotlinYtmusicScraper`): `Ytmusic.kt`, `YouTube.kt`, `YouTubeClient.kt`, `NativePlayback.kt`, full page parsers (Home, Explore, Moods & Genres, Album, Artist, Playlist, Search, Suggestions, Next/Watch, Comments, Radio Builder, Transcripts), multi-account auth, "Send back to Google" tracking API, dislike feedback.
- **SponsorBlock**: Toggle (`sponsorBlockEnabled`) + configurable `sponsorBlockCategories`; emits `SponsorBlockSkip` player event.
- **ReturnYouTubeDislike**: `ReturnYouTubeDislikeResponse` for like/dislike vote counts.
- **Spotify** (`:spotify`): `SpotifyAuth` + `SpotifyTotp`, `SpotifyClient` for Spotify Canvas (`spotifyCanvas`), Spotify Lyrics (`spotifyLyrics`), and playlist import by link (plus Apple Music playlist import).
- **Animated Album Artwork**: Hidden AM catalog (`AMHlsVariant`, `AMTokenManager`, `amAnimatedArtwork`) — no login required.
- **Tidal** (keys in `DataStoreManager`: `tidalClientId`, `tidalClientSecret`, `TidalSearchResponse`, `TidalStreamResponse`).
- **Discord Rich Presence**: `:kizzy` (token login on FOSS) & `:discord` (OAuth login on Full).
- **Scrobbling**: `:lastfm` (Full only), `:listenbrainz` (all builds, custom server + offline queue), `:librefm`, `:teal` (ATProto).
- **SimpMusic Chart**: `chart.simpmusic.org`.
- **Proxy Support**: HTTP / SOCKS proxy with host, port, username, password (`ProxyConfiguration`).
- **Cross-device Sync**: `:loginSync` (QR code transfer of YouTube/Spotify logins Android → Desktop) and Library Sync (`SyncChangeEntity`, `SyncDao`, `VACUUM INTO` backup before destructive merges).

---

## 7. Downloads, Cache & Backup

- **Downloads:** `MusicDownloadService`, `DownloadUtils`, `DownloadStatusCard`, `PendingDownloadEntity` (pause, resume, retry queue).
  - Audio & video download quality settings (`downloadQuality`, `videoDownloadQuality`).
  - `autoDownloadLikedSongs`: auto-queue newly liked songs.
  - `smartDownloadsEnabled` / `smartDownloadsCount` (25 / 50 / 100): refresh top-played songs once daily on unmetered network.
  - `keepYouTubePlaylistOffline`: auto-download new tracks added to downloaded playlists.
  - Play-only-downloaded mode.
- **Caching:** Configurable `maxSongCacheSize` (`CacheRepositoryImpl`).
- **Auto Backup:** `AutoBackupScheduler` / `AutoBackupWorker` with `daily`/`weekly`/`monthly` frequency, `autoBackupMaxFiles`, `backupDownloaded` option.

---

## 8. Room Database Schema (`MusicDatabase` v35, 35 entities)

Located at `core/data/src/commonMain/kotlin/com/maxrave/data/db/MusicDatabase.kt` (Room KMP, `exportSchema = true`, auto-migrations 1→35, explicit `vacuum()` and `backupTo(path)` via `VACUUM INTO` on writer connection):

| Domain | Entities |
|---|---|
| Catalog & Library | `SongEntity` (incl. `genres` added in v34), `SongInfoEntity`, `NewFormatEntity`, `ArtistEntity`, `AlbumEntity`, `PlaylistEntity`, `LocalPlaylistEntity` (with `syncId` in v28), `PairSongLocalPlaylist`, `SetVideoIdEntity`, `YourYouTubePlaylistList`, `FollowedArtistSingleAndAlbum`, `PodcastsEntity`, `EpisodeEntity` |
| Playback & Queue | `QueueEntity`, `PlaybackPositionEntity` (v31, resume long tracks/podcasts), `PendingDownloadEntity` (v33, pause/resume/retry) |
| Lyrics | `LyricsEntity` (with `pickedFrom` & `pickedId` in v30), `TranslatedLyricsEntity`, `DeletedLyricsEntity` (v29) |
| Analytics & Discovery | `PlaybackEventEntity` (with `syncId` & `deviceId` in v28), `EventArtistEntity`, `SearchHistory`, `NotificationEntity`, `RecognizedSongEntity` (v31) |
| Audio / DSP | `EqualizerPresetEntity` (v32), `EqualizerOutputEntity` (v32, per-output curves), `AutoEqEntryEntity` (v25), `AutoEqIndexMetaEntity` (v25), `AutoEqCurveEntity` (v25) |
| Filtering & Media | `BlockedSongEntity` (v31), `BlockedArtistEntity` (v31), `ArtistMotionEntity` (v27) |
| Accounts, Sync & Car | `GoogleAccountEntity` (with `authUser` in v26), `SyncChangeEntity` (v28), `CarPinnedPlaylistEntity` (v35) |
