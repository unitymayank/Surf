# MeeTube — Complete Feature, UI & Animation Inventory

> Source inspected: `https://github.com/yashoncode/meetube` (shallow clone at `/tmp/refs/meetube`)
> Package: `io.yash.meetube` (Java sources under `com.newtube.mobile.*`)
> Upstream lineage: Phone-only fork of SmartTube (`yuliskov/SmartTube`) & NewTube (`aleixrodriala/newtube`)
> License: GPLv3

---

## 1. Architecture & Repository Overview

- **Single phone product flavor (`stmobile`)** targeting modern edge-to-edge Android (Android 7.0+ min, targetSdk 37).
- **Playback stack**: `androidx.media3 1.10.1` with **Cronet** HTTP/2 transport (`protocol=h2`), custom `sabr-media3` module for YouTube SABR streaming, and `doubletapplayerview-media3`.
- **Companion repositories** (linked from `README.md` / `CLAUDE.md`, **not** embedded in this repo):
  - **Android TV / Google TV**: `https://github.com/yashoncode/meetube-tv` (`io.yash.meetube.tv`) — same liquid glass aesthetic adapted for couch/D-pad navigation. The phone app retains `TvInstall.java` to install/update TV releases.
  - **Desktop (Windows, Linux, macOS)**: `https://github.com/yashoncode/meetube-desktop` — native desktop companion with ad-free playback.
- **Additional modules in repo**:
  - `:common` — shared presenters, models, utils, and 40+ locale string resources.
  - `:sabr-media3` — Media3 adapter for YouTube SABR streaming protocol.
  - `:discord-addon` — downloadable Discord Rich Presence add-on (excluded from main APK).
  - `:slidableactivity` — swipe-to-dismiss activity transitions.
  - `:filepicker-lib` — custom folder/file picker for downloads and local music.
  - `:macrobenchmark` — startup/scrolling benchmark suite.
  - `party-relay/` — Cloudflare Worker (`wrangler.jsonc`, `src/`, `test.mjs`) backing real-time Watch Party sync & chat.
  - `docs/karaoke/reference_sep.py` — reference vocal separation script for AI Karaoke.

---

## 2. Liquid Glass UI & Visual Design System

All core glass/chrome primitives live in `mobile/src/stmobile/java/com/newtube/mobile/ui/common/`:

| Component / Class | Capability |
|---|---|
| `Glass.java` | Central glass configuration & graceful degradation (`solid_ui`, `glass_blur`, `liquid_glass`, `BatterySaver.lite()`). `flat()` disables blur everywhere on slow devices or Lite mode. |
| `GlassView.java`, `GlassDrawable.java`, `GlassSource.java` | Live sampling & frosted blur surfaces over scrolling feeds and video frames. |
| `LiquidRod.java` (API 33+ AGSL) | Real-time **AGSL `RuntimeShader`** rendering solid clear glass capsules with **circular-profile refraction** (Kyant's lens math), **5-tap RGB chromatic dispersion** (`dispersion`), **top/bottom inner glow falloff**, and **1dp hairline rim**. Uniforms: `content`, `origin`, `size`, `amount`, `dispersion`, `light` (vec4), `dp`, `ink`. Optional chained `RenderEffect.createBlurEffect`. |
| `NavStyle.java` | **4 switchable bottom nav bar styles** (shared by MeeTube and MeeTune):<br>• `MEETUBE` (0): Classic frosted glass pill with radial glow on lit tab.<br>• `GLASSY` (1): Clear dark/light 40% tint pill (`0x66121212` / `0x66FAFAFA`), 3dp blur, outlined capsule on lit tab, lens swells big over bar.<br>• `JELLY` (2): Milky solid pill (`0xB81C1C1E` / `0xB8F4F4F6`) with soft sliding spotlight and bar wobble/squish (no lens).<br>• `LIQUID` (3): Pure clear `LiquidRod` AGSL refracting glass rod (API 33+, falls back to `GLASSY` on older Android or solid mode).<br>**Customization**: `size` (80–125%), `spacing` (0–40dp), `clear` (0–100% per style), `blur` (0–24dp per style), `lensSize` (90–115%), `lensZoom` (100–122%), `lensRefraction` (0–24dp), `lensFrost` (0–16%), `lensClear` (0–100%), `NavHider` (auto-hide on scroll, folds into Search/tab bubbles), `NavTabs` (reorderable tabs, show/hide labels, Shorts icon picker). |
| `YouTubeMode.java` | **OG / YouTube Mode**: docks a flat traditional bottom bar, puts Search at the top, uses YouTube-style text tabs instead of glass segments. |
| `SheetGlass.java` | Bottom sheet surface modes: **Glass**, **AMOLED**, and **Mist** (uses theme-level `bottomSheetDialogTheme`, `elevationOverlayEnabled=false` to prevent Material's white elevation wash). |
| `GlassChipTrack.java`, `GlassSlider.java`, `GlassSwitch.java` | Segmented glass chip track (`CHIPS_SEGMENT` vs `CHIPS_PILLS` + optional spread-to-fill-row), glass sliders, and glass switches. |
| `AmbientGlow.java` & `CoverGlow.java` | Dynamic color glow extracted from video frames (Shorts/Watch) or album artwork (MeeTune), with configurable `ambientSpeed`. |
| `HomeEffect.java` & `SnowCap.java` | Ambient drifting particles behind feeds: **Snow**, **Sakura**, or **Stars**. |
| `ThemeMode.java` & `Accent.java` | Light / Dark / AMOLED themes, custom accent color picker (`ColorPickerSheet`), progress bar color (`ProgressColorSheet`), rounded/sharp card corners, custom emoji/app font (`AppFont`), launch splash (`LaunchSplash`), app icon & background picker (`AppIcon`). |
| `SiriGlow.java` | Apple Intelligence-style sweeping rainbow edge glow (`0xFFFF6A88 → #FFB86B → #B45CFF → #5E9BFF → #4FD8FF`) rendered on the window decor when opening Search (optionally stays spinning until results arrive). |
| `WidgetGlass.java`, `QuickActionsWidget.java`, `NowPlayingWidget.java`, `MeeTuneWidget.java` | Frosted glass home screen widgets for MeeTune, Quick Actions, and Now Playing. App icon shortcuts: MeeTune, Shorts, Search, Subscriptions. |
| Tablet / Foldable Layout | `PanelLayout.java` — opens Comments and Live Chat in a right-hand pane while Up Next sits beneath the video. |

---

## 3. Dual Mode: YouTube + MeeTune (YouTube Music)

Tap the logo on Home to seamlessly toggle between **MeeTube** (YouTube videos) and **MeeTune** (YouTube Music), with a frosted blur-fade transition (`meetune_switch_enter.xml` + `Motion.frostIn`).

- **Strict separation**: MeeTune maintains its own **History**, **Downloads**, **Equalizer**, **Audio Quality** (Wi-Fi vs mobile data), **Playback Speed** (0.25x–4.00x in 0.01 steps, isolated from video speed), and **Mini-player** (`MeeTuneMiniPill`).
- **Seamless video↔music bridge**:
  - `MeeTubeSongPill.java` ("Open in MeeTune"): music videos show a pill that hands playback straight into MeeTune from the exact same timestamp.
  - Inside MeeTune's player, the song's official **Music Video** is one tap away (`startVideoSong()`).
  - Deep-link handling for `music.youtube.com` URLs (`/watch?v=`, `/playlist?list=`, `/browse/`, `/channel/`) with 2s metadata fetch timeout before playback.
- **MeeTune Screens & Discovery**:
  - **Home**: YouTube Music feed + "Find your mood" & "Because you played" rows built from local History (parallel `HOME_EXTRAS` pool with 1.5s cap so Home never stalls). Play reporting back to YTM so recommendations learn.
  - **Explore**: Charts, moods, genres, new releases + **Reels** (vertical swipe feed of song picks; like, save, flip card for lyrics, keeps playing in background).
  - **Library**: Liked songs, playlists, albums, artists, **Downloads**, **Cached songs** (offline playback via `MeeTuneSongCache`), and **Phone Music** (`MeeTuneLocal` local files).
  - **Spotify integration**: `MeeTuneSpotify.java` + `spotify/codes.json` for Spotify library/playlist import & matching.
  - **Search**: Instant YouTube Music search + `HumSearch.java` (hum/sing audio recording recognition).
- **8 Built-in Mini Games** (`ui/meetune/games/`):
  - `BlocksView` (Tetris-style), `BricksView` (Breakout), `FlappyView`, `MergeView` (2048), `MinesView` (Minesweeper), `PairsView` (Memory), `RunnerView`, `SnakeView`.
  - All tinted with the current album cover's extracted accent color, with the **live synced lyric line** displayed underneath the game board.
- **Custom MeeTune Lock Screen** (`MeeTuneLock*.java` — 8 classes):
  - Activated by long-pressing the audio format pill in the player.
  - Glass face, live synced lyrics (`MeeTuneLockLyrics`), optional passcode keypad (`MeeTuneLockCode`, `MeeTuneLockKeypad`), and customizable timing/settings.
- **MeeTune Watchtime / Stats**: `MeeTuneWatchtime.java` + `UsageStats.java` + yearly **YouTube Recap** (`RecapPill.java` — full-screen story with Share button on every card).

---

## 4. MeeTune Now Playing Skins & Cover Modes

Implemented in `MeeTunePlayerSkin.java` (~5,321 lines):

### Switchable Player Skins
1. **MeeTune** (default): Edge-to-edge feathered cover art merging into a beat-pulsing blurred backdrop (`MeeTunePulse`), frosted glass pills/controls.
2. **Glacier**: Restyled crisp card layout with solid fills and relocated "Best part" pill.
3. **Glastic Glacier**: Glacier's layout with translucent glass fills instead of solid backgrounds.
4. **Minimal**: Plain icons with no glass, full-width cover (optional **4:3 tall crop**), and switchable Player Themes (`THEME_SIMPLE`, `THEME_LEGACY` with slow animated cover-color **Blobs** behind the page).

### Cover Art Styles (`MeeTune.ART_*`)
- `ART_IMMERSIVE`: Full-width feathered cover (`FadeImage`).
- `ART_CARD`: Rounded card (20dp corner radius) with optional color-matched `CardGlow`.
- `ART_VINYL` / `ART_VINYL_LEGACY`: Spinning circular vinyl record disc.
- **Looping Canvas Covers** (`MeeTuneCanvas.java`): Muted looping `ExoPlayer` video clip over the cover (cached via `Media3PlayerCache`), auto-disabled when battery saver, thermal throttling, or Reduce Motion is active.
- **Video Song Mode**: Replaces the cover with the song's actual music video (`RESIZE_MODE_FIT`) using the same underlying player.

### Player Modes & Controls
- **Modes**: `NORMAL` (cover + controls), `LYRICS` (overlay above controls), `FULL` (full-screen lyrics), `QUEUE` (live searchable, drag-to-reorder queue), `GAMES`.
- **Interactions**:
  - Swipe cover left/right for previous/next song.
  - Double-tap left/right side of cover to seek backward/forward.
  - Long-press cover for detailed Song Info sheet (includes exact audio format).
  - Swipe down anywhere to minimize to `MeeTuneMiniPill`.
  - Tap remaining time to toggle total duration (for 10s, then reverts to countdown).
  - **Best part pill**: Jumps straight to the song's hook (peak from Most Replayed / hype data).
  - **Audio format glass pill**: Displays codec/bitrate/sample rate; tap to toggle output device panel, long-press for Lock Screen mode.
  - **Fine-grained volume slider**: Multiplied by `VOLUME_FINE` with subtle haptic detent ticks on each real system volume step.
  - **Play mode button**: Cycles Shuffle/Repeat with 3D-like spin-out/spring-in animation.
  - **Output device callback**: Live `AudioDeviceCallback` updates speaker/headset/BT/USB DAC label immediately.

---

## 5. Audio Engine, DSP & Fidelity

| Feature | Implementation |
|---|---|
| **Bit-Perfect USB DAC** | `MeeTuneBitPerfect.java` — On **Android 14+ (API 34+)**, wraps `AudioSink` via `ForwardingAudioSink` and requests `AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT` matching exact PCM encoding, sample rate, and channel mask via `AudioManager.setPreferredMixerAttributes`. Automatically disables volume boost (`sOwnVolume = 1f`) so samples stay untouched. |
| **Spatial Sound (HRTF)** | `MeeTuneSpatial.java`, `MeeTuneHrtf.java` — Convolves stereo audio using real **MIT KEMAR** head-related transfer function impulse responses (`MID_44100`, `SIDE_44100`, `MID_48000`, `SIDE_48000`, 16-sample lead delay; generated by `tools/kemar_hrtf.py`), plus a **Cinema** level with deeper bass. |
| **Head Tracking & Dolby** | Native Android 13+ Spatial Audio head tracking integration, Dolby support, and `MeeTuneEnhance.java` enhancement pill. |
| **Equalizer & AutoEq** | `MeeTuneEq.java`, `EqualizerSheet.java`, `HeadphonePicker.java` — Live multi-band EQ with presets, custom bands, and **AutoEq** headphone correction profiles (by `@jaakkopasanen`). Separate EQ profiles for MeeTube vs MeeTune. |
| **MeeTuneMix / Automix** | `MeeTuneCrossfade.java`, `MeeTuneBeats.java` — Smart DJ-style crossfade that prefetches the next song **60s ahead** (`sPrefetchLeadMs`), analyzes ending/opening, and blends cleanly without cutting vocals or causing volume jumps. |
| **Stable Volume** | `StableVolume.java` & `AudioEffects.java` — Automatic loudness leveling/normalization. |
| **Speed, Slowed + Reverb, Nightcore** | `MeeTuneSlowed.java` — Song speed 0.25x–4.00x (0.01 steps), one-tap **Slowed + Reverb** and **Nightcore** presets. |
| **On-Device AI Karaoke** | `MeeTuneKaraoke.java`, `KaraokeEngine.java`, `KaraokeModel.java`, `KaraokePack.java`, `KaraokeChip.java` — Runs `YkAI` vocal separation model locally via `AudioProcessor` / `ForwardingAudioSink`. Shows loading indicator while first chunk processes; falls back smoothly to original vocals if CPU falls behind. Nothing is uploaded. |
| **Audio Routing & Diagnostics** | `BassSwap.java`, `OpusPrerollAudioRenderer.java`, `PlaybackAudioFormats.java`, `MeeTunePulse.java` (bass-reactive cover pulse). |

---

## 6. Video Playback, Ad-Free & Social Watch Features

- **No Ads & SponsorBlock**: Full ad-blocking + SponsorBlock auto-skip (sponsors, intros, "like & subscribe" reminders) — works even offline on downloaded videos.
- **Return YouTube Dislike & DeArrow**: Real dislike counts + DeArrow replacement of clickbait titles and thumbnails.
- **PhoneSourcePlanner & SABR**: Custom `/player` client lane planner, HTTP/2 enforced on OkHttp/Cronet, `sabr-media3` adaptive streaming, `StartupFailoverDataSource`, `RouteRecovery`, `Media3NextPreloader`, and `DirectMpd`.
- **Compact Watch Page**: Actions sit beside Subscribe, top comments appear immediately below the video (`WatchLook.java`, `WatchRootLayout.java`).
- **Most Replayed & Seek Filmstrip**: `MostReplayed.java` heat-map graph above the seek bar + `SeekFilmstrip.java` real-frame scrubbing preview.
- **Gestures & Controls**: `PinchZoomLayout.java`, `SwipeLevels.java` (brightness/volume swipe), `doubletapplayerview-media3` double-tap seek, `FloatingLock.java`, `SpeedModeView.java`, `SleepTimer.java`, `BackgroundPlay.java`, `MiniPip.java` / `SystemPipBridge.java` (PiP for videos AND Shorts).
- **Shorts Player**: `ShortsOverlay.java`, `ShortsPeekPlayer.java` — full-screen vertical feed with reorderable/hideable glass buttons, nav bar directly underneath, ambient glow matching each Short's colors, and offline Shorts support.
- **Ask AI (Gemini)**: `AskSheet.java` — sparkle button next to Share; uses user's own Gemini API key to answer questions about the video with **tappable timestamp citations** (chunked around current position for long videos).
- **Dual Captions & Interactive Transcript**: `DualCaptions.java`, `TranscriptSheet.java` — shows secondary translated language below primary, frosted glass caption style, tap-to-translate words, line replay, spoken-word highlight.
- **Timed Comments & Live Chat**: `CommentsPanel.java`, `CommentTranslator.java`, `CommentComposer.java` (edit own comments), timestamped pop-up comments with **Timed** filter tab; `LiveChatSheet.java` (under video or beside it in fullscreen, switch account to chat).
- **Watch Party**: `ui/party/` (`Party.java`, `PartySync.java`, `PartyChat.java`, `PartySheet.java`, `PartyOutline.java`, `Meedot.java`) + Cloudflare Worker `party-relay/` — frame-accurate synced playback, live chat, and reactions across multiple phones.
- **Casting**: `casting/` — native **CastV2** discovery/sessions + **DIAL** discovery + embedded local HTTP proxy (`CastProxyServer.java`, `MpdRewriter.java`) + hardware volume key forwarding (`CastVolumeKeys.java`).

---

## 7. Synced Lyrics Engine

Implemented in `Lyrics.java`, `LyricsSources.java`, `LyricsLayout.java`, `LyricsSheet.java`, `LocalLyrics.java`, `Romanizer.java`, `CarLyrics.java`:

- **Two-stage resolution**:
  1. **Recording Identification**: `lrc.red` search (`IDENTIFY_MS = 2500ms`) resolves canonical **ISRC** and true duration (`SAME_LENGTH_S = 5s` slack prevents matching music-video intros to album audio timings).
  2. **Parallel Race (12 providers)**: First 10 raced concurrently with a `GRACE_MS = 1500ms` window so a faster lower-priority source never pre-empts a better ranked one; last 2 queried only if all miss.
     - **Priority Order**: `Lastwave` (`clashgram.org`, AMLL word-synced TTML + LRCLIB) → `lrc.red` (Apple Music TTML) → `BiniLyrics` (Apple TTML) → `BetterLyrics` → `BetterLyrics Portato` (QQ Music) → `LyricsPlus` (YouLy+ 6 community mirrors) → `Unison` → `YouTube Music` → `KuGou` (QRC, strong CJK) → `LRCLIB` → `PaxSenix` (Apple web token) → `Genius` (plain fallback).
     - **Local file lyrics (`OWN = -1`)**: Embedded tags read via `LocalLyrics.java`.
- **Timing & Data Model**:
  - `lines: List<String>`, `times: long[]` (ms, nullable for plain), `breaks: long[]` (instrumental breaks ≥ 3s gap or bare LRC stamp), `words: Word[][]` (`at`, `end`, `from`, `to` character offsets).
  - **Per-letter karaoke fill**: `Word.lit(t)` interpolates lit character count smoothly across `[at, end]`.
  - **Backing vocals (`isBg`)**: Appended in parentheses on the lead line with concatenated word timings.
  - **Chronological sort invariant**: Normalizes out-of-order provider arrays before playback follower runs.
  - **Lead offset**: `LEAD_MS = 120ms` so lines light on beat rather than lagging behind the 250ms tick.
  - **Manual pause on scroll**: `HANDS_OFF_MS = 4000ms` after user touch before auto-scroll resumes.
  - **Per-song lyrics offset**: User-adjustable timing shift stored per song.
  - **Minimum quality filter**: `MIN_LINES = 4` (rejects stub/vandalized entries).
- **Translation & Romanization**:
  - Batched translation via `DualCaptions.translateBatch(...)` (deduplicates repeated chorus lines).
  - Romanization (`Romanizer.java`) renders Latin transliteration underneath non-Latin lines at `0.68f` relative size.
- **Provider Chooser**: `LyricsSheet.Chooser` lets users inspect and switch between every provider that answered for the current track.
- **LRU Cache**: In-memory synchronized `LinkedHashMap` holding last 20 songs' `Song` results.

---

## 8. Offline & 4K Downloads Engine

Implemented in `mobile/src/stmobile/java/com/newtube/mobile/downloads/` (28 files):

- **Up to 4K Video & Audio**: `DownloadOptions.java`, `DownloadPicker.java`, `DownloadFolder.java` (custom SAF folder selection).
- **High-speed multi-connection downloads**: `ParallelFetch.java` splits segments across multiple concurrent HTTP connections; copies player's `MediaHttpClient` + HTTP 403 route recovery (`markCurrentPlaybackRouteForbidden` + re-resolve same itags).
- **Muxing, Encoding & Tagging**: `FastJoin.java`, `MediaMuxHelper.java`, `Mp3Encoder.java`, `OggOpus.java`, `SongTags.java` (embeds album art, metadata, and lyrics), `DownloadSubtitles.java`, `DownloadDescription.java`, `ClipRanges.java`.
- **Playlist Selective Download**: `PlaylistDownloads.java` — checkboxes to pick individual videos/songs from a playlist.
- **Smart Downloads**: Remembers last chosen quality so one tap starts downloading without prompting.
- **Auto Download**: `AutoDownload.java` & `AutoDownloadWorker.java` — periodic WorkManager job that automatically downloads new uploads from selected channels & playlists (Watch Later included), Wi-Fi only toggle, quality cap.
- **Smart Offline**: `SmartOffline.java` — keeps a fresh batch from Home, Shorts, Subscriptions, or playlists cached over Wi-Fi. When connectivity drops, MeeTube **automatically enters Offline Mode**: Home shows saved videos, Shorts plays downloaded Shorts, MeeTune plays downloaded/cached songs only, and **SponsorBlock still skips**.
- **Partial Play**: `PartialPlay.java` lets users start watching before a download finishes.

---

## 9. Android Auto

Implemented in `mobile/src/stmobile/java/com/newtube/mobile/car/` (3 files) + `CarMusic.java` + `CarLyrics.java`:

- `CarMediaService.java` extends `MediaLibraryService` with its **own dedicated `ExoPlayer` instance** (audio-only, never displays video on car screen; phone pauses automatically via audio focus).
- **Browse Tree Media IDs**:
  - `root` → `mix` (**Made for you**), `rec` (**Recents** / MeeTune History), `lib` (**Library** / Liked Music), `dl` (**Downloads**), `phone` (**Connect to car** handoff queue from phone).
  - `b|<browseId>|<params>` (YTM browse page), `<parentId>#<videoId>` (playable item queuing parent list), `<parentId>#*` (**Shuffle play** row), `r|<videoId>` (song radio), `s|` (search).
- **Custom Session Commands**: `LIKE`, `SHUFFLE`, `REPEAT`, `LYRICS` (live synced lyrics pushed every 250ms), `RADIO` (auto-extends queue when 1 song remains), `CLOSE`.
- **Voice Search**: Strips spoken filler words (`play`, `shuffle`, `my`, `some`, `the`, `on`, `in`, `from`, `meetune`, `songs`, `music`, `playlist`, etc.).
- **Artwork Provider**: `CarArtProvider.java` serves album art URIs to Android Auto.

---

## 10. Settings, Accounts, Notifications & Diagnostics

- **Dedicated Phone Settings** (`ui/settings/`, 33 files): Searchable (`SettingsSearch.java`), customizable tiles/cards, `BarEditor.java` (drag-reorder tabs), `WatchButtonsEditor.java` (drag-reorder player buttons on a live preview of the player), `YouSectionEditor.java`, `BatteryPage.java`, `StoragePage.java`, `EffectsTier.java`, `SettingsTransferActivity.java` (backup/restore).
- **Multi-profile Google Sign-In**: `AccountsSheet.java`, `ProfileSettings` (isolated prefs per profile for MeeTube, MeeTune, comments, live chat).
- **Notifications Inbox**: `ui/notifications/` — All, Comments, Mentions, plus missed new-upload history (`NewUploads.java`).
- **Discord Rich Presence**: `discord/` + `:discord-addon` downloadable module.
- **In-app Bug Reporting**: `ShakeReport.java` (shake phone) + `ReportForm.java` pre-fills a GitHub issue with device details and attached log file.
- **Localization**: 11+ languages in README (English, Spanish, Polish, Portuguese-BR, Romanian, Russian, Turkish, Vietnamese, Simplified/Traditional Chinese, Arabic) + 40+ inherited in `:common`.

---

## 11. Complete Motion, Animation & Haptics Inventory

### Motion Tokens (`Motion.java`)
- **Easing Curves** (Material 3 exact paths):
  - `EMPHASIZED`: 2-segment cubic path `(0.05, 0, 0.1333, 0.06) → (0.1667, 0.4) → (0.2083, 0.82) → (0.25, 1) → (1, 1)`
  - `EMPHASIZED_DECELERATE`: `(0.05, 0.7, 0.1, 1.0)` (also `res/interpolator/meetube_emphasized_decelerate.xml`)
  - `EMPHASIZED_ACCELERATE`: `(0.3, 0.0, 0.8, 0.15)` (also `res/interpolator/meetube_emphasized_accelerate.xml`)
  - `STANDARD`: `(0.2, 0.0, 0.0, 1.0)`
  - `STANDARD_DECELERATE`: `(0.0, 0.0, 0.0, 1.0)`
  - `STANDARD_ACCELERATE`: `(0.3, 0.0, 1.0, 1.0)`
- **Standard Durations**:
  - `FADE_IN_MS = 150ms` (content swap / skeleton reveal)
  - `FADE_OUT_MS = 90ms` (first half of fade-through)
  - `ENTER_MS = 250ms` (sheets arriving)
  - `EXIT_MS = 200ms` (sheets leaving)
  - `FROST_MS = 320ms` (page blur-reveal from `FROST_BLUR_DP = 14dp` → `0dp` on API 31+ `RenderEffect`, alpha-only fallback on older Android)
  - `POP_MS = 260ms` (like/action pop: keyframes `1.0 → 0.78 @35% → 1.12 @75% → 1.0`)
  - `nudge()`: subtle bar acknowledgement (`1.0 → 0.965 → 1.015 → 1.0`)

### Closed-Form Damped Spring Solver (`Motion.Spring`)
- Implements `Interpolator` solving underdamped (`zeta < 1`) and critically damped harmonic motion analytically from `(from, to, velocity, stiffness, dampingRatio, precision)`, computing exact `durationMs` (capped at 2000ms).

### Navigation & Lens Animations (`NavLens.java`, `NavStyle.java`, `NavBloom.java`, `NavFold.java`)
- **iOS 26 Liquid Glass Tab Switch**:
  - `GLIDE_DELAY_MS = 16ms` (swells in place before gliding)
  - `GROW_MS = 90ms`, `SETTLE_MS = 140ms`
  - Glide spring: `stiffness = 1000f`, `dampingRatio = 0.82f`
  - Lens swell: `+12dp` width, `+6dp` height; velocity stretch: `+26%` width (and flattened proportionally)
- **Tab Bar Jiggle / Jelly Wobble**:
  - Standard bar jiggle: `JIGGLE_MS = 700ms`, lean `6dp`
  - Jelly style wobble: `JELLY_JIGGLE_MS = 550ms`, lean `4dp`, stretch `3%`, squash `2%`
  - Preview glide: `420ms` with `Motion.STANDARD`
- **Hardware Tier Auto-Detection**: `lowEnd()` (<3.5GB RAM / <6 cores / <2.1GHz), `liquidCapable()` (API 33+, ≥5.5GB RAM, ≥2.6GHz), `highEnd()` (≥5.5GB RAM, ≥2.9GHz).

### Player & Window Transitions (`res/anim/*.xml` & `MeeTunePlayerSkin.java`)
| Transition | Details |
|---|---|
| `player_open_enter.xml` | Alpha `0 → 1` (200ms) + Scale `0.94 → 1.0` (220ms), decelerate |
| `player_open_exit.xml` | Alpha `1 → 0.85` (200ms), accelerate |
| `player_close_enter.xml` | Alpha `0.85 → 1` (220ms), decelerate |
| `player_close_exit.xml` | Alpha `1 → 0` + TranslateY `0 → 6%p` + Scale `1.0 → 0.96` (200ms), accelerate |
| `meetune_switch_enter.xml` | Alpha `0 → 1` (160ms), decelerate + `Motion.frostIn` |
| `browse_to_front_enter.xml` | Alpha `0 → 1` (160ms), decelerate |
| `mobile_fade_out.xml` | Alpha `1 → 0` (160ms), accelerate |
| Title Pop (Play/Pause) | Play: `1.0 → 1.08` (140ms Decel) → `1.0` (420ms Overshoot `2.6`); Pause: `1.0 → 0.94` |
| Play Mode Spin | Shrink + rotate `-120°` (140ms Accel) → swap icon → spring to `1.0`, rotate `120° → 0°` (420ms Overshoot `2.5`) |
| `frostInTogether()` | Co-animates small icon clusters (mini-player buttons) on **one shared `ValueAnimator`** with `6dp` `DECAL` blur after `FrameGate.afterNextFrame` (prevents stutter on resume). |

### Micro-Interactions & Surface Feedback
- `MeeTunePulse.java`: Bass-reactive breathing scale on blurred cover backdrop.
- `MeeTuneSeekTail.java`: Glowing trail behind seek bar thumb.
- `MiniCardSwipe.java`: Swipe-to-skip & drag physics on mini-player.
- `BounceOverscroll.java` & `Stretch.java`: Elastic overscroll physics.
- `SkeletonReveal.java` & `ShimmerLinearLayout.java`: Shimmer loading skeletons fading smoothly into content.
- `PopInItemAnimator.java`: Staggered RecyclerView item pop-in.
- `Burst.java`: Particle burst feedback on actions.
- `MagneticDrag.java`: Magnetic snap during drag-to-reorder.
- `BackPeek.java` & `BackFeed.java`: Predictive back peek preview.
- `HighRefresh.java`: Requests highest supported display refresh rate (90/120Hz).
- `Haptics.java` + `res/raw/{bell_ding,refresh_pop}.wav`: Tuned haptics for nav switches, volume detents, long presses, pull-to-refresh, and audio feedback.

---

## 12. Key Takeaways for Surf

1. **AGSL Liquid Glass (`LiquidRod`)** with `RenderEffect` blur fallback on API 31+ and alpha tint fallback on older Android is the gold-standard approach for Surf's Liquid Glass theme and floating mini-player / bottom nav.
2. **Dual-Mode Skinning** (`MeeTube`/`Glacier`/`Glastic`/`Minimal` + `Immersion`/`Card`/`Vinyl` + `Video Song` switcher) maps directly onto Surf's switchable Now Playing skins.
3. **Multi-Provider Parallel Lyrics Race** (ISRC identification + `1500ms` grace window + `±5s` duration guard + `Word.lit(t)` per-character interpolation + `breaks[]` + Romanization/Translation) ensures instant, accurately-synced word-level lyrics.
4. **Hardware-Aware Effects Tier** (`flat()` / `lowEnd()` / `liquidCapable()` / `highEnd()`) keeps animations silky smooth at 120Hz without choking mid-range devices.
5. **Android Auto `MediaLibraryService`** pattern (isolated browse tree, shuffle rows, voice filler stripping, live lyric ticker, Connect-to-car handoff) is a clean blueprint for Surf's playback service.
6. **Bit-Perfect USB DAC** (`AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT` on Android 14+) + **MIT KEMAR HRTF** spatial audio are standout audiophile features for Surf's Audio Lab.
7. **Frame-Gated Co-Animated Reveals** (`frostInTogether`) and **M3 + Damped Spring physics** (`stiffness=1000`, `damping=0.82`) eliminate jank on shared-element transitions.
