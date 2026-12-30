# Dependency & Compatibility Map

Comparison of build toolchains, DI frameworks, media engines, networking, and native dependencies across the 7 reference repos vs Surf.

## 1. Core Stack Comparison

| Concern | Echo-Music | SimpMusic | meetube | BitChord / Auris / ReChord / wavr | **Surf (Unified)** |
|---|---|---|---|---|---|
| Build DSL | Kotlin DSL | Kotlin DSL (KMP) | Groovy DSL | Kotlin DSL (KMP) | Kotlin DSL |
| Kotlin | `2.5.0` | `2.5.0` | Java + Kotlin | KMP Kotlin | Kotlin (Compose) |
| DI | Hilt `2.61` | Koin | Manual / legacy | KMP manual/DI | Explicit `SurfDataContainer` + `ExperienceContext` |
| UI | Jetpack Compose `1.10.2` | Compose Multiplatform | XML/Leanback + Compose | Compose + `:sharedUi` (Convx backdrop) | Jetpack Compose + Material 3 + Liquid Glass |
| Media Engine | Media3 `1.7.1` | Media3 `1.11.1` (+ `media-jvm`) | `sabr-media3` + `MediaServiceCore` | Media3 + `native/ffmpeg` + `analyzer` | **Single Media3 `ExoPlayer` + `SurfPlaybackService`** |
| Persistence | Room `2.8.5` | Room KMP `2.8.5` (v35, 35 entities) | SQLite / legacy | Local DB + DataStore | Room + DataStore + JSON backup/restore |
| Networking | Ktor `3.6.3` | Ktor `3.6.2` | OkHttp / SmartTube | Ktor / InnerTubeX (`compileSdk 37`) | OkHttp + Kotlinx Serialization (`InnerTubeClient`) |
| Native / Extra | `dsp-core`, `audio-dsp` | `desktopRust` (optional) | None | C/C++ `analyzer`, `ffmpeg`, `loopmix` (ReChord/wavr), `onnxruntime` (BitChord/wavr), Go `backend/` | Pure-Rust `rust-core/` (0 deps, 0 `unsafe`, standalone `surf` CLI) |
| Targets | Android (+ vivo) | Android, iOS, Desktop (+ vivo) | Android / TV | Android, TV, WearOS (Auris: Desktop) | Phone, Tablet, Foldable, TV, Auto |

## 2. Incompatible Combinations (Must NOT Coexist in One APK)

| Conflict | Repos Involved | Reason | Surf Mitigation |
|---|---|---|---|
| **Duplicate `com.music.bitchord` namespace** | BitChord, Auris, ReChord | Identical Kotlin package & `applicationId` heritage | Never vendor raw modules; isolate under `experiences/{bitchord,auris,rechord,wavr}` |
| **Multiple DI containers** | Echo (Hilt) vs SimpMusic (Koin) | Conflicting codegen, graph lifecycles, APK bloat | Use explicit `ExperienceContext` injection |
| **Multiple `MediaSessionService` / `ExoPlayer` instances** | All 7 repos | Breaks Android audio focus, BT buttons, lock screen, Auto | Single `SurfPlaybackService` + `ExperienceAudioAdapter` |
| **Groovy/Java `MediaServiceCore` vs Kotlin Media3** | meetube | Build mismatch & duplicate YouTube extractors | Implement dual Video↔Audio + SABR/4K metadata cleanly in `InnerTubeClient` |
| **Native `.so` collisions** | BitChord, Auris, ReChord, wavr | Duplicate `ffmpeg` / `analyzer` / `onnxruntime` ABIs | Use Android Media3 decoders + Kotlin DSP + pure-Rust `rust-core` |
| **`compileSdk = 37` AAR lock-in** | BitChord family (InnerTubeX) | Requires preview/37 SDK to compile | Keep Surf's own clean `InnerTubeClient` multi-client fallback (`ANDROID_VR`, `IOS`, `ANDROID_MUSIC`, `TVHTML5`, `WEB_REMIX`) |
