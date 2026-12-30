# Complete Feature Matrix — All 7 Reference Repos vs Surf Wave 3

Consolidated cross-repo matrix mapping features from all 7 reference apps into Surf's unified architecture (`core/` + 7 `ExperienceModule`s + `rust-core/`).

| Feature Category | Echo-Music | SimpMusic | meetube | BitChord | Auris | ReChord | wavr | Surf Architecture Target |
|---|---|---|---|---|---|---|---|---|
| **YouTube Music InnerTube Streaming** | Yes | Yes | Yes | Yes | Yes | Yes | Yes | Shared `core/data/network/InnerTubeClient` (5-client fallback) |
| **Live Media3 ExoPlayer + Background Service** | Yes | Yes | Yes | Yes | Yes | Yes | Yes | Shared single `SurfPlaybackService` + `SurfPlayerController` |
| **Audio ↔ Video Toggle / 4K PlayerView** | Artist Video | 1080p + Subs | **Core (4K/SABR)** | Canvas | Canvas | Canvas | Live Art | `VIDEO_MODE` + `MEETUBE` experience |
| **SponsorBlock Auto-Skip** | Yes | Yes | **Core** | Optional | Optional | Optional | Optional | Shared `SponsorBlock` engine + loop-safe clamp |
| **ReturnYouTubeDislike Ratio** | Yes | Yes | **Core** | — | — | — | — | Shared `RYD` client + `MEETUBE` / `SIMPMUSIC` |
| **Word / Syllable-Synced Lyrics** | Yes (BetterLyrics/KuGou) | Yes (8 sources) | Captions | Yes | Yes | Yes | Yes | Shared `LyricsRepository` race + `ui/lyrics/LyricsEngineUi.kt` |
| **Backing Vocals / Duets & Interlude Dots** | Yes | Yes | — | Yes | Yes | Yes | Yes | `ui/lyrics/LyricsEngineUi.kt` (`isBackground`, `agent`, `LyricGaps`) |
| **Lyrics Romanization & Translation** | Yes | Yes (20 langs + 13 AI) | Dual Captions | Yes | Yes | Yes | Yes | `LyricsEngineUi.kt` (`TRANSLATION_DUAL` + romanization) |
| **Lyrics Timing Offset & Tap-to-Sync** | Yes | Yes | — | Yes | Yes | Yes | Yes | `LyricsEngineUi.kt` (`-2000ms..+2000ms` + Reset + Tap sync) |
| **PNG Lyric Share Card Export** | Yes | Yes | — | Yes | Yes | Yes | Yes | `LyricsShareCard.kt` (`cacheDir/share_cards/` + `FileProvider`) |
| **Liquid Glass UI / Mesh Backdrop** | Yes | Yes (Kyant0) | Rod Nav | **Core (Convx)** | Yes | Yes | Glass | `ui/theme/LiquidGlass` + API 31+ blur + fallback |
| **Now Playing — Apple / BitChord Clean** | — | Apple Style | — | **Core** | Yes | Yes | — | `BITCHORD` experience |
| **Now Playing — Vinyl Turntable & Tonearm** | — | Widget | — | — | — | **Core (Mochy)** | — | `RECHORD` experience (6 finishes + polar tonearm) |
| **Now Playing — Poster Editorial** | — | — | — | — | — | **Core (Mochy)** | Subset | `RECHORD` experience |
| **Now Playing — WavySeekBar / Waveform** | — | **Core** | — | — | — | — | Dot Matrix | `SIMPMUSIC` (`WavySeekBar`) & `WAVR` (Dot Matrix + Dial) |
| **Classipod Click-Wheel & Cover Flow** | — | — | — | — | — | — | **Core** | `AURIS` experience |
| **Honest Lossless / 5-Stage Signal Path** | — | NerdStats | Stats | Basic | **Core** | Fidelity | Fidelity | `AURIS` + `AudioLabScreen` + `AudioPipelineDialog` |
| **10/12-Band Parametric EQ & Presets** | Yes | **22 presets + AutoEq** | — | Basic | SVF EQ | Yes | Yes | `AudioLabScreen` + `rust-core/src/dsp.rs` (22 presets) |
| **DSP: Crossfade / Crossmix DJ** | **Core** | DJ Crossfade | — | Crossfade | Crossfade | Loopmix | Automix | `ECHO_MUSIC` + `ExperienceAudioAdapter` |
| **DSP: 8D / Reverb / Delay / Chorus / bs2b / Night** | Spatial | **Full Chain** | — | Basic | Route-aware | Spatial | Spatial | `AudioLabScreen` + `rust-core/src/dsp.rs` |
| **USB DAC Bit-Perfect Mode** | — | — | — | — | Route-aware | **Core** | — | `RECHORD` + `OutputDeviceSheet` + `AudioLabScreen` |
| **Offline Downloads (Audio + Video)** | Yes | Smart/Auto | Yes | Yes | Yes | Yes | Yes | Shared `SurfDownloadManager` (`filesDir/downloads/` + `.part`) |
| **Spotify Playlist / CSV Import & Canvas** | Canvas | Canvas + Link | — | — | — | — | **Login/Import** | `LibraryScreen` Spotify Sync + `rust-core/src/library.rs` |
| **Stats / Wrapped / Replay Stories** | **Wrapped** | **Analytics + Receipt** | — | Basic | — | — | Wrapped | `StatsScreen` horizontal story pager |
| **Search (Live YTM + Local Fuzzy + Voice)** | Yes | Yes | Yes | Yes | Yes | Yes | Yes | `SearchScreen` (8 filter chips + typeahead) |
| **12-Category Searchable Settings** | Yes | **Searchable** | Yes | Yes | Yes | Yes | Yes | `SettingsScreen` (incl. `PLAYER EXPERIENCE` switcher) |
| **Multi-Experience Live Switcher (7 Players)** | — | — | — | — | — | — | — | **Surf Wave 3 Core (`ExperienceRegistry`)** |
| **Android Auto / TV / Foldables** | Auto | Auto + 3 Widgets | TV | TV + Wear | Desktop | TV + Wear | TV + Wear | Adaptive Nav Rail + TV D-pad + `MediaLibraryService` |
| **Pure-Rust Portable Core & CLI** | — | `desktopRust` UI | — | — | — | — | — | `rust-core/` (31 unit tests, 0 deps, `surf` CLI binary) |
