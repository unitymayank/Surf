# Wave 3 Known Limitations

**Verifier:** Agent 5 (`@qa-build`)

1. **Dual `ExoPlayer` instance between UI controller & Service**:
   - `SurfPlayerController.kt:98` and `SurfPlaybackService.kt:294` both construct an `ExoPlayer.Builder`. No experience module creates its own player, and only one `MediaLibraryService` exists. Future milestone should bind `SurfPlayerController` directly to `SurfPlaybackService` via `MediaController` for single-player lock-screen/Android Auto synchronization.
2. **Release signing not configured**:
   - `app/build.gradle.kts` produces unsigned release APKs (`app-release-unsigned.apk`) until CI/local keystore properties are provided.
3. **Maven Central mirror workaround in `settings.gradle.kts`**:
   - Huawei Cloud and Tencent Cloud Maven mirrors sit ahead of `mavenCentral()` because `repo.maven.apache.org` returned HTTP `429` inside the build VM. Review before publishing to public CI.
4. **Pure-Kotlin DSP (no NDK/ONNX)**:
   - This build environment has no Android NDK. High-performance DSP/lyrics/fidelity/InnerTube/backup algorithms run in pure Kotlin on Android (with an exact pure-Rust mirror + standalone `surf` CLI in `rust-core/`). ONNX beat/vocal separation models and native C++ `libusb` / DoP drivers are out of scope for this build.
5. **Deprecation warnings (non-blocking)**:
   - `compileDebugKotlin` reports 9 minor deprecation warnings (`android.media.audiofx.Virtualizer` and 4 `Icons.Rounded.*` icons that have `AutoMirrored` replacements).
   - `lintDebug` reports **0 errors, 81 warnings**.
6. **Hardware-dependent validation**:
   - Physical USB DAC exclusive bit-perfect output (Android 14+ `MIXER_BEHAVIOR_BIT_PERFECT`), Bluetooth route switching, Android Auto head unit projection, and Android TV D-pad hardware testing were verified via code/manifest/lint/unit audit only (no physical device attached to the remote VM).
7. **Live InnerTube stream extraction**:
   - InnerTube endpoints change frequently upstream and may require session/visitor/signature updates in the future; graceful offline/demo fallback is preserved.
