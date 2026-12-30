# Wave 3 Performance Report

**Verifier:** Agent 5 (`@qa-build`)  
**Build Profile:** Debug APK (`app-debug.apk`: **24M**), pure-Rust CLI release binary (`rust-core/target/release/surf`: **925K**).

## Findings

### 1. Duplicate Audio Engine / Service Audit
- **Services:** **1** `MediaLibraryService` (`SurfPlaybackService.kt:55`). Zero duplicate services declared in `AndroidManifest.xml` or registered by any experience module.
- **Experience Modules:** **0** `ExoPlayer.Builder` calls inside `app/src/main/java/com/surf/music/experiences/**`. All 7 experiences consume the single shared `context.player` (`SurfPlayerController`).
- **Pre-existing split (tracked):** `SurfPlayerController.kt:98` and `SurfPlaybackService.kt:294` each construct an `ExoPlayer.Builder`. This is a known Wave 1/2 architectural item (see `KNOWN_LIMITATIONS.md`) and was not duplicated further by Wave 3.

### 2. Surface & Memory Leak Audit
- `MeeTubeExperience.kt:173-176` uses `AndroidView` + `PlayerView` with explicit `onRelease = { view -> view.player = null }`, preventing detached-view surface leaks when leaving `VIDEO_MODE` or switching experiences.
- `NowPlayingSheet.kt` likewise detaches `PlayerView.player = null` in `onRelease`.
- `SurfPlayerController.release()` cancels its `CoroutineScope` and all async fetch jobs (`SponsorBlock`, `Lyrics`, `RYD`).
- `ExperienceRegistry` keeps a bounded `LinkedHashMap` of 7 stateless `ExperienceModule` objects (no `Activity` or `Context` references stored in the singleton).

### 3. Rendering & Recomposition
- `MeshGradientBackground` reads animation phase strictly inside `Canvas` draw scope (no per-frame recomposition).
- `FrequencyVisualizer` and `WavySeekBar` reuse remembered `Path`/`Brush` objects and guard amplitudes/progress with `isFinite()`.
- All 7 experiences use `rememberSaveable` for tab/view state, preventing full state loss on rotation/fold.
- Minor non-blocking note: `AudioFidelityDialog` `pulseIndex` animates in composition scope while open (low impact, dialog-scoped).
- Build note: `SettingsRepository` reuses a shared `prettyJson` instance (previous redundant `Json {}` creation warning cleared).

### 4. Artifact Sizes & Build Time
- `app/build/outputs/apk/debug/app-debug.apk`: **24M**
- `rust-core/target/release/surf`: **925K**
- Incremental `gradle testDebugUnitTest --no-daemon`: **31s**
- `cargo test` (`rust-core`): **0.02s** execution
