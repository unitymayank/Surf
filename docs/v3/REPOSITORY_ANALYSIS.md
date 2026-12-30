# Repository Analysis — All 7 Reference Music Clients

Source-level inspection performed directly against shallow clones in `/tmp/refs/{SimpMusic,Echo-Music,meetube,ReChord,wavr,BitChord,Auris}`.

## 1. Executive Summary

| Repo | `rootProject.name` | `namespace` | `applicationId` | Build System | SDK (`compile`/`min`/`target`) | Primary Stack |
|---|---|---|---|---|---|---|
| **Echo-Music** | `echomusic` | `echo.music.iad1tya` | `echo.music.iad1tya` | Gradle Kotlin DSL | `37 / 26 / 36` | Native Android, Compose `1.10.2`, Hilt `2.61`, Media3 `1.7.1`, Room `2.8.5`, Ktor `3.6.3` |
| **SimpMusic** | `SimpMusic` | `com.maxrave.simpmusic` | `com.maxrave.simpmusic` | Gradle Kotlin DSL (KMP) | `— / 26 / 36` | Compose Multiplatform (Android/iOS/Desktop), Koin, Media3 `1.11.1`, Room KMP `2.8.5`, Ktor `3.6.2`, optional `desktopRust` |
| **meetube** | Groovy build | `com.liskovsoft.smartyoutubetv2.tv` | `app.smarttube` | Gradle Groovy | SmartTube base | SmartTube / `MediaServiceCore` fork, `sabr-media3`, `doubletapplayerview-media3`, `discord-addon` |
| **BitChord** | `BitChord` | `com.music.bitchord` | `com.music.bitchord` | Gradle Kotlin DSL (KMP) | `37 / 26 / 36` | `:shared`, `:sharedUi`, `:app`, `:tv`, `:wearos`, Go `backend/`, `native/{analyzer,ffmpeg,onnxruntime}` |
| **Auris** | `BitChord` | `com.music.bitchord` | `com.music.bitchord` | Gradle Kotlin DSL (KMP) | `37 / 26 / 36` | `:shared`, `:sharedUi`, `:app`, `:desktopApp`, Go `backend/`, `native/{analyzer,ffmpeg}` |
| **ReChord** | `BitChord` | `com.music.bitchord` | `com.music.rechord` | Gradle Kotlin DSL (KMP) | `37 / 26 / 36` | `:shared`, `:sharedUi`, `:app`, `:tv`, `:wearos`, Go `backend/`, `native/{analyzer,ffmpeg,loopmix}` |
| **wavr** | `Wavr` | `com.music.wavr` | `com.music.wavr` | Gradle Kotlin DSL (KMP) | `37 / 26 / 36` | `:shared`, `:sharedUi`, `:app`, `:tv`, `:wearos`, Go `backend/`, `native/{analyzer,ffmpeg,loopmix,onnxruntime}` |

## 2. Per-Repository Architecture Breakdown

### 2.1 Echo-Music (Default Surf Experience Foundation)
- Modular native Android architecture: `:app`, `:core`, `:domain`, `:dsp-core`, `:audio-dsp`, `:canvas`, `:applecanvas`, `:echomusiccanvas`, `:artistvideo`, `:betterlyrics`, `:kugou`, `:paxsenixlyrics`, `:unison`.
- Also includes `AGENT.md` and `DESIGN.md` codifying design tokens and UI philosophy.
- Flavors support standard (`echo.music.iad1tya`) and optional vivo Origin Island package override (`vivoIslandPackage`).
- Best suited as Surf's default experience (`ECHO_MUSIC`): clean modular Kotlin/Compose, Hilt-friendly architecture, Crossmix DJ/DSP core, Apple/Spotify Canvas hooks, and strong lyrics provider separation.

### 2.2 SimpMusic
- Compose Multiplatform monorepo with external git submodule `core` (`maxrave-dev/core`, commit `f818736`).
- Modules: `:androidApp`, `:vivoAndroidApp`, `:composeApp`, `:desktopApp`, `:desktopServer`, `:iosFramework` (opt-in), plus `core/{common,data,domain}`, `core/media/{media3,media3-ui,media-jvm,media-jvm-ui}`, and 14 service modules (`:kotlinYtmusicScraper`, `:lyricsService`, `:spotify`, `:aiService`, `:autoEqService`, `:ktorExt`, `:kizzy`, `:discord`, `:listenTogether`, `:loginSync`, `:listenbrainz`, `:librefm`, `:teal`, `:lanCast`).
- Build-variant shims: `:cast`/`:cast-empty`, `:crashlytics`/`:crashlytics-empty`, `:lastfm`/`:lastfm-empty` for FOSS vs Full APK separation.
- Standout strengths: Room DB v35 (35 entities), 20-language on-device romanization, 13 AI providers (incl. free Kilo), AutoEq + 10-band EQ + 22 presets, per-output EQ curves, 8D/reverb/delay/chorus/flanger/crossfeed/night compressor, Android Auto CarAppService, 3 Glance widgets.

### 2.3 meetube
- Fork of SmartTube (`com.liskovsoft.smartyoutubetv2.tv` / `app.smarttube`) adapted with mobile + music capabilities.
- Modules: `:mobile`, `:common`, `:MediaServiceCore`, `:sabr-media3`, `:doubletapplayerview-media3`, `:slidableactivity`, `:discord-addon`, `:filepicker-lib`, `:macrobenchmark`.
- Standout strengths: Dual YouTube video + music streaming model, SABR streaming support in Media3, double-tap seek gestures, 4K video playback, SponsorBlock + ReturnYouTubeDislike integration.
- Incompatibility warning: Uses legacy **Groovy** Gradle and SmartTube `MediaServiceCore` Java codebase — incompatible for direct module merge into Surf's Kotlin/Compose/Media3 app.

### 2.4 BitChord Family (`BitChord`, `Auris`, `ReChord`, `wavr`)
All 4 repos share the exact same KMP foundation (`:shared`, `:sharedUi`, `:app`), the same Go-based `backend/` Listen-Together party server (`clock`, `codes`, `config`, `hub`, `party`, `presence`, `protocol`), the same `native/analyzer` + `native/ffmpeg` C/C++ layer, and the exact same SDK constraint (`compileSdk = 37` for InnerTubeX AAR, `minSdk = 26`, `targetSdk = 36`).
- **BitChord**: Original upstream shell featuring Apple Music-inspired UI, Convx/Kyant0 Liquid Glass backdrop (`42` files), `:tv`, `:wearos`, and `native/onnxruntime`.
- **Auris**: Desktop-focused fork adding `:desktopApp` and dropping `:tv`/`:wearos` and `onnxruntime`. Emphasizes honest lossless telemetry, decoder signal-path inspection, and route-aware PCM output.
- **ReChord**: Audiophile & visual-player fork rebranding `applicationId` to `com.music.rechord`, adding `native/loopmix`, Mochy-inspired Vinyl/Poster player styles, and explicit `docs/RECHORD-STANDARDS.md`.
- **wavr**: Feature-rich fork rebranding both `namespace` and `applicationId` to `com.music.wavr`, adding `native/loopmix`, Classipod (click-wheel) UI, Spotify login/import, Laya-ported lock-screen player & "Hide AI songs" filter (AiSList runtime fetch), Lyricify-inspired live album art approach, and LastWave Discord AIDL IPC.

## 3. Structural Duplication & Incompatibilities

- **Massive duplication inside BitChord family:** `BitChord`, `Auris`, `ReChord`, and `wavr` duplicate `shared/`, `sharedUi/`, Go `backend/`, `native/analyzer`, and `native/ffmpeg`. Merging them as separate libraries into one APK would cause immediate class/symbol collisions on `com.music.bitchord.*` and duplicate native `.so` binaries.
- **Incompatible DI / build systems:** Echo uses **Hilt**, SimpMusic uses **Koin**, meetube uses **Groovy + Java MediaServiceCore**, BitChord family uses **custom KMP + InnerTubeX (compileSdk 37)**.
- **Incompatible playback engines:** Running 7 separate `ExoPlayer` / `MediaSessionService` instances would break Android audio focus, notifications, lock screen, and Android Auto.
- **Surf's Solution:** Unified single `SurfPlaybackService` + single `SurfPlayerController` + `ExperienceRegistry` + `ExperienceAudioAdapter`, with each of the 7 players implemented as a clean, isolated Compose `ExperienceModule` under `com.surf.music.experiences.<name>`.
