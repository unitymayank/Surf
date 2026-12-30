# Wave 3 Feature Verification Report

**Verifier:** Agent 5 (`@qa-build`)  
**Scope:** Unified Surf shell, `ExperienceRegistry`, all 7 switchable `ExperienceModule` implementations, shared `ExperienceAudioAdapter`, Settings switcher, and pure-Rust `surf-core`.

## Verification Summary

| Experience | Module File | Registered | Switcher Entry (`onOpenExperienceSettings`) | Distinct Features Verified | Status |
|---|---|---|---|---|---|
| **Echo Music** (Default) | `experiences/echo/EchoExperience.kt` | Yes (`DEFAULT`) | Yes (`EchoExperience.kt:239,315`) | Obsidian dot-matrix backdrop, `#D71921` crimson accents, Crossmix DJ equal-power curve, Audio Lab, Library, `NowPlayingSheet` | **PASS** |
| **SimpMusic** | `experiences/simpmusic/SimpMusicExperience.kt` | Yes | Yes (`SimpMusicExperience.kt:182`) | M3 Expressive layout, `WavySeekBar`, waveform preview, SponsorBlock + RYD spotlight, `SyncedLyricsPanel`, EQ presets | **PASS** |
| **MeeTube** | `experiences/meetube/MeeTubeExperience.kt` | Yes | Yes (`MeeTubeExperience.kt:138`) | Dual YouTube Video ↔ MeeTune Music toggle, Liquid Glass rod nav, live Media3 `PlayerView` (`onRelease` detaches surface), 4K quality picker, SponsorBlock, Dual Captions | **PASS** |
| **ReChord** | `experiences/rechord/ReChordExperience.kt` | Yes | Yes (`ReChordExperience.kt:168`) | Interactive Vinyl turntable (6 finishes + polar tonearm), Poster editorial skin, dual-reel Tape Deck, Speaker cone, USB DAC toggle, local Hi-Res scanner | **PASS** |
| **Wavr** | `experiences/wavr/WavrExperience.kt` | Yes | Yes (`WavrExperience.kt:115`) | Obsidian silver glass, Dial rotary ring, Dot Matrix progress bar, 3-band crossover waveform, Spotify Sync hub, Replay card | **PASS** |
| **BitChord** | `experiences/bitchord/BitChordExperience.kt` | Yes | Yes (`BitChordExperience.kt:129`) | Apple Music-inspired clean layout, `MeshGradientBackground`, spring artwork, thin scrubber, held-note glow lyrics preview, Play/Pause morph | **PASS** |
| **Auris** | `experiences/auris/AurisExperience.kt` | Yes | Yes (`AurisExperience.kt:116`) | Honest Lossless / NerdStats telemetry, 5-stage `AudioFidelityDialog`, interactive Classipod Click-Wheel, Cover Flow deck | **PASS** |

## Contract & Integration Checks
- **Default experience:** `PlayerExperience.ECHO_MUSIC` (`ExperienceModels.kt:84`, `AppSettings.kt:42`, `ExperienceRegistry.kt:22`). Verified by JUnit test.
- **Restartless switching:** `SurfRoot.kt` hosts `ExperienceRegistry` and invokes `ExperienceAudioAdapter.onExperienceSwitched(from, to, player)` on `onBeforeSwitch` without recreating the audio session.
- **Safe fallback:** Missing or failing experience falls back cleanly to `ECHO_MUSIC` with a dismissible recovery banner (`lastSwitchError`).
- **Settings entry point:** Prominent `PLAYER EXPERIENCE` section at the top of `SettingsScreen.kt` plus `ExperienceSwitcherSheet.kt` modal accessible from all 7 experiences.
- **Persistence:** `selectedExperience` is persisted in DataStore (`SettingsRepository.kt`) and round-trips through JSON backup/restore. Verified by JUnit test.
- **Pure-Rust parity:** `rust-core` passes `31/31` unit tests and `0` clippy warnings (`-D warnings`).
