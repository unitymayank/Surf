# Wave 3 Security Report

**Verifier:** Agent 5 (`@qa-build`)

## 1. Secrets & Credentials Scan
- Scanned `app/src/main/java/com/surf/music/experiences/**`, `core/experience/**`, `core/audio/**`, `core/data/**`, and `rust-core/src/**`.
- **Result:** **0** hardcoded API keys, OAuth client secrets, bearer tokens, or passwords.
- `SpotifySyncManager` operates strictly on user-imported CSV files (no embedded client secret).
- All app network traffic uses HTTPS; `android:usesCleartextTraffic="false"` is enforced in `AndroidManifest.xml:48`.

## 2. Manifest, Permissions & Exported Components
- Permissions are minimal and scoped-storage compliant:
  - `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`
  - `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `POST_NOTIFICATIONS`
  - `READ_MEDIA_AUDIO` (API 33+) and `READ_EXTERNAL_STORAGE` capped at `maxSdkVersion="32"`
  - `MODIFY_AUDIO_SETTINGS`, `BLUETOOTH_CONNECT`
  - No `MANAGE_EXTERNAL_STORAGE`, no `RECORD_AUDIO`, no location permissions.
- Exported components:
  - `MainActivity` (launcher, Leanback, `MEDIA_PLAY_FROM_SEARCH`, HTTPS/custom-scheme deep links)
  - `SurfPlaybackService` (`MediaLibraryService` / `MediaSessionService` / `MediaBrowserService`, `foregroundServiceType="mediaPlayback"`)
- `FileProvider` (`${applicationId}.fileprovider`) has `exported="false"` and `grantUriPermissions="true"`, exposing only scoped `cache-path` (`share_cards`, `shared_lyrics`) and `files-path` (`downloads`).

## 3. Input Validation & Safe Failure Handling
- `SettingsRepository` enforces `MAX_BACKUP_JSON_CHARS = 256_000` and `isFinite()` sanitization on EQ/crossfade/ReplayGain/cache fields during backup restore.
- `PlayerExperience.fromIdOrDefault()` safely falls back to `ECHO_MUSIC` on `null`, blank, or unrecognized IDs.
- `rust-core` (`src/backup.rs`, `src/json.rs`) enforces `MAX_BACKUP_JSON_BYTES = 256_000` and `MAX_JSON_DEPTH = 64` with **zero `unsafe`** blocks.

## 4. License Compliance
- **Resolved during Wave 3 QA:** `core/model/ExperienceModels.kt:62` originally labeled `WAVR` as `"GPL-3.0"`; Agent 1's `docs/v3/LICENCE_REPORT.md` found `wavr`'s actual `LICENSE` file is **AGPL-3.0** (contradicting its `NOTICE.md`). `@android-arch` updated `ExperienceModels.kt` to `"AGPL-3.0"` (#131).
- Zero upstream native `.so` binaries, SF Pro font files, or `AiSList` (CC BY-NC 4.0) assets are bundled.
