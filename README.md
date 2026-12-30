# Surf

Modern, adaptive Android music player built with Kotlin, Jetpack Compose (Material 3), Media3 ExoPlayer (`MediaLibraryService`), and Room, paired with a standalone zero-dependency Rust core crate (`rust-core/`).

## Architecture

- **`app/`** — Android application (`com.surf.music`, `minSdk 24`, `targetSdk 35`, `compileSdk 35`)
  - `core/model/` — Domain models (tracks, lyrics, audio fidelity, EQ, skins, settings, SponsorBlock, stats, downloads)
  - `core/rust/` — Pure Kotlin mirror of `rust-core` algorithms (runs without NDK)
  - `core/audio/` — `SurfPlaybackService` (`MediaLibraryService` with Android Auto browse tree, EQ, ReplayGain, SponsorBlock, sleep timer), `SurfPlayerController`, `SurfEqualizerController`, `AudioDeviceMonitor`
  - `core/data/` — Room database (`SurfDatabase`), DataStore settings, `LocalHiResScanner` (scoped storage Android 10–15+), `SpotifySyncManager` (CSV/JSON import, no embedded secrets), `InnerTubeClient`, `LyricsRepository`, `SponsorBlockClient`, `ReturnYouTubeDislikeClient`
  - `ui/` — Adaptive Material 3 Compose UI (phone, tablet, foldable, Android TV D-pad focus, Liquid Glass with API <31 fallback, 6 Now Playing skins, 5 lyrics styles, frequency visualizer)
- **`rust-core/`** — Standalone zero-dependency Rust crate (`surf-core`) implementing lyrics parsing/interpolation, audio fidelity scoring, DSP/EQ math, SponsorBlock segment merging, and fuzzy search ranking
- **`docs/`** — Reference inventories (`docs/refs/`) and feature audit (`docs/FEATURE_MATRIX.md`)

## Verification Commands

### Android

```bash
# Debug compile, unit tests, lint, and APK
gradle compileDebugKotlin testDebugUnitTest lintDebug assembleDebug --no-daemon

# Release R8 minification & resource shrinking check (unsigned unless signingConfig is added)
gradle assembleRelease --no-daemon
```

> **Note on Maven mirrors:** `settings.gradle.kts` lists Huawei Cloud and Tencent Cloud Maven Central mirrors ahead of `mavenCentral()` to avoid upstream rate limits (`429`). Review or remove those entries if your CI/release environment pulls directly from Maven Central.

### Rust Core (`rust-core/`)

```bash
cargo test --manifest-path rust-core/Cargo.toml
cargo clippy --manifest-path rust-core/Cargo.toml --all-targets -- -D warnings
```

## Security & Release Notes

- **Manifest & Permissions:** `android:usesCleartextTraffic="false"`, scoped storage (`READ_MEDIA_AUDIO` + `READ_EXTERNAL_STORAGE` capped at `maxSdkVersion="32"`), no `MANAGE_EXTERNAL_STORAGE` or `RECORD_AUDIO`, optional hardware features (`leanback`, `touchscreen`, `usb.host` with `required="false"`).
- **Exported Components:** Only `MainActivity` (launcher, Leanback launcher, deep links, `MEDIA_PLAY_FROM_SEARCH`) and `SurfPlaybackService` (`MediaLibraryService` / `MediaBrowserService` with `foregroundServiceType="mediaPlayback"`).
- **Secrets:** Zero hardcoded API keys, tokens, or client secrets. Spotify import uses user-provided CSV/JSON exports.
- **R8 / ProGuard (`app/proguard-rules.pro`):** Minimal keep rules scoped to `@Serializable` classes in `core.model`, `@Entity` classes in `core.data.db`, and `RoomDatabase` subclasses. Line numbers preserved for stack traces.
- **Signing:** Release builds are currently unsigned. Configure a `signingConfig` using environment variables or an untracked `keystore.properties` (already in `.gitignore`) before publishing a signed APK/AAB.
- **Repository Hygiene:** `.gitignore` excludes `.gradle/`, `.kotlin/`, `build/`, `app/build/`, `rust-core/target/`, `*.apk`, `*.aab`, `*.jks`, `*.keystore`, `keystore.properties`, `local.properties`, `google-services.json`, and `/tmp/`.