# Wave 3 Testing Report

**Verifier:** Agent 5 (`@qa-build`)

## Test Results Summary

| Suite | Command | Result | Details |
|---|---|---|---|
| **Android Compile** | `gradle compileDebugKotlin --no-daemon` | **PASS** | 0 errors (9 minor deprecation warnings) |
| **Android Unit Tests** | `gradle testDebugUnitTest --no-daemon` | **PASS** | **20/20 passed**, 0 failed, 0 skipped (`BUILD SUCCESSFUL in 31s`) |
| **Android Lint** | `gradle lintDebug --no-daemon` | **PASS** | **0 errors, 81 warnings** (`app/build/reports/lint-results-debug.html`) |
| **Android Debug APK** | `gradle assembleDebug --no-daemon` | **PASS** | `app/build/outputs/apk/debug/app-debug.apk` (**24M**) |
| **Rust Unit Tests** | `cargo test --manifest-path rust-core/Cargo.toml` | **PASS** | **31/31 passed**, 0 failed, 0 ignored (`0.02s`) |
| **Rust Clippy** | `cargo clippy --manifest-path rust-core/Cargo.toml --all-targets -- -D warnings` | **PASS** | **0 warnings** |

## New Automated Tests Added (`app/src/test/java/com/surf/music/experience/ExperienceRegistryTest.kt`)
1. `defaultExperience_isEchoMusic` — verifies `PlayerExperience.DEFAULT`, `ExperienceRegistry.activeExperience`, `AppSettings().selectedExperience`, and descriptor `isDefault`.
2. `allSevenExperiences_haveUniqueIdsAndNonEmptyMetadata` — verifies all 7 experiences have unique IDs, display names, non-empty metadata, and capabilities.
3. `allSevenExperiences_haveDistinctAudioProfiles` — verifies all 7 `AudioExperienceProfile` entries exist with distinct labels and expected personality hints.
4. `switchForwardAndBackThroughAllSeven_invokesBeforeSwitchAndPreservesOrder` — verifies clean forward/back switching through all 7 modules with zero errors and accurate `previousExperience`.
5. `switchToMissingModule_fallsBackSafelyToEchoMusicWithError` — verifies missing module fallback to `ECHO_MUSIC`, error message emission, and `clearError()`.
6. `fallbackToDefault_recordsPreviousExperienceAndReason` — verifies runtime failure recovery state.
7. `experienceIdParsing_roundTripsAndFallsBackOnInvalidInput` — verifies case-insensitive/whitespace-tolerant round-trip and fallback on `null`, blank, or unknown IDs.
8. `backupRestoreJson_preservesSelectedExperienceAcrossRestart` — verifies JSON encode/decode round-trip and legacy backup default to `ECHO_MUSIC`.
9. `audioAdapter_replayGainPolicyAndNonDestructiveHints` — verifies USB DAC ReplayGain bypass, non-destructive `applyProfileHints(overrideUserPreferences = false)` returning `currentSettings` unchanged, and explicit override mode.

## Defects Caught & Resolved During Wave 3 QA
1. `ExperienceModels.kt:62` — `WAVR` license updated from `GPL-3.0` to `AGPL-3.0` per `docs/v3/LICENCE_REPORT.md`.
2. `EchoExperience.kt` — parameter names aligned to `NowPlayingSheet`, `ArtworkCard`, and `FidelityBadge`.
3. `SettingsScreen.kt:262` — `liquidGlass(cornerRadius = ...)` updated to `liquidGlass(shape = RoundedCornerShape(20.dp))`.
4. `BitChordExperience.kt:171` — hoisted `remember(...)` above `LazyColumn` scope.
5. `WavrExperience.kt:192-193` — replaced `subList(...)` with `copyOfRange(...)` on `FloatArray`.
6. `ExperienceRegistryTest.kt` — aligned test assertions with `AppSettings` field names (`gaplessEnabled`, `HI_RES`, `videoDownloadQuality`) and verified `applyProfileHints(overrideUserPreferences = false)` non-destructive contract.
