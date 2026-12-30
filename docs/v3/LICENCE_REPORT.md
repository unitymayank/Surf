# License & Attribution Report

Summary of actual license files and `NOTICE` disclosures inspected directly from `/tmp/refs/`.

> **Disclaimer:** Engineering inventory only — not formal legal advice.

## 1. License Matrix

| Repository | `LICENSE` File Header | Additional Terms / Discrepancies | Risk Level for Surf |
|---|---|---|---|
| **Echo-Music** | **GNU GPL-3.0** | Standard GPL-3.0 | Medium (copyleft if code is copied) |
| **SimpMusic** | **GNU GPL-3.0** | **Section 7 additional terms** (`README.md` & source headers): must keep copyright notices, show `"Based on SimpMusic by maxrave-dev"` in About/Credits if code included, must use different name/appId/icon, **no AI training/fine-tuning/evaluation**. | High (do NOT copy code) |
| **meetube** | **GNU GPL-3.0** | SmartTube derivative (`app.smarttube`) | Medium (copyleft if code is copied) |
| **BitChord** | **GNU GPL-3.0** | Vendors Convx / Kyant0 Liquid Glass backdrop (`ui/components/backdrop/**`, 42 files, GPL-3.0). | Medium (copyleft if code is copied) |
| **Auris** | **GNU GPL-3.0** | Direct BitChord fork; retains BitChord `NOTICE` (Convx / Kyant0 GPL-3.0). | Medium (copyleft if code is copied) |
| **ReChord** | **GNU GPL-3.0** | Direct BitChord fork; credits Mochy Music (`@realidkroo`, GPL-3.0) for Poster design concept. | Medium (copyleft if code is copied) |
| **wavr** | **GNU AGPL-3.0** | **CRITICAL DISCREPANCY:** `LICENSE` file is **AGPL-3.0**, while `NOTICE.md` states **GPL-3.0**! Also references: Laya (GPL-3.0), Lyricify-App (CC BY-SA 4.0 concept), Lyricify-Backgrounds (Apache-2.0 idea), AiSList (CC BY-NC 4.0, runtime fetch — **non-commercial**!), LastWave Discord AIDL. | **High** (AGPL-3.0 + CC BY-NC runtime list) |

## 2. Compliance & Clean-Room Rules for Surf

1. **Clean-room UI/engine architecture:** Surf implements all 7 experiences (`ECHO_MUSIC`, `SIMPMUSIC`, `MEETUBE`, `RECHORD`, `WAVR`, `BITCHORD`, `AURIS`) using its own original Kotlin/Compose + pure-Rust codebase (`com.surf.music.*`). Zero source files are vendored from the 7 repos.
2. **Avoid `wavr` AGPL-3.0 & `AiSList` CC BY-NC 4.0 contamination:** Do not copy source from `wavr`, and do not bundle the `AiSList` dataset in Surf.
3. **Respect SimpMusic Section 7 terms:** Do not copy SimpMusic source code or use its name/logo/icon as Surf's brand identity.
4. **No proprietary fonts:** Do not bundle SF Pro fonts (explicitly avoided by ReChord/wavr notes too).
5. **Recommended Surf `About` / `Credits` attribution:** Explicitly note that Surf's multi-experience concepts are inspired by Echo-Music, SimpMusic, meetube/SmartTube, BitChord, Auris, ReChord, Mochy Music, and wavr, and display each experience's source repository and license badge inside `ExperienceDescriptor` in Settings → Player Experience.
6. **Runtime third-party APIs:** SponsorBlock (CC BY-NC-SA 4.0 data), ReturnYouTubeDislike, LRCLib, and BetterLyrics are queried at runtime over HTTPS with no bundled datasets.
