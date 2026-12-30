# BitChord Feature, UI & Animation Reference Inventory

> Source snapshot: shallow clone of [`TeamBitChord/BitChord`](https://github.com/TeamBitChord/BitChord) (`GPLv3`) at `/tmp/refs/BitChord`.  
> Multi-module Kotlin + Jetpack Compose / Compose Multiplatform project (`:shared`, `:sharedUi`, `:app`, `:tv`, `:wearos`, plus `backend/` and `native/`).

---

## 1. Visual Identity & Apple Music–Inspired Aesthetics

### 1.1 Color Tokens & Theme (`app/src/main/java/com/music/bitchord/ui/theme/Theme.kt`)
- **Theme modes (`ThemeMode`)**: Light, Dark (default: `DARK`), System.
- **Signature brand color**: `AccentRed = Color(0xFFFA2D48)` (Apple Music red; kept for badges such as Replay rank).
- **Dark color scheme**:
  - `primary`: `#FFFFFF`, `onPrimary`: `#000000`
  - `background`: `#000000`, `onBackground`: `#FFFFFF`
  - `surface`: `#0D0D0F`, `surfaceVariant`: `#1C1C1E`
  - `onSurfaceVariant`: `#8E8E93`, `outline`: `#2C2C2E`
- **Light color scheme**:
  - `primary`: `#000000`, `onPrimary`: `#FFFFFF`
  - `background`: `#FFFFFF`, `onBackground`: `#000000`
  - `surface`: `#F7F7F9`, `surfaceVariant`: `#F2F2F7`
  - `onSurfaceVariant`: `#6E6E73`, `outline`: `#E5E5EA`

### 1.2 Typography (`Theme.kt`)
- **Default family (`SFProDisplay`)**: Bundled SF Pro Display, **intentionally shifted one weight lighter** than Material weight requests to match Apple Music's visual weight:
  - `W400` → regular, `W500` → regular, `W600` → medium, `W700` → semibold, `W800` → bold.
- **Legacy option (`AppFont.LEGACY` / `SFProDisplayLegacy`)**: Original unshifted mapping including `sf_pro_display_heavy` at `W800` and tighter tracking.
- **RTL/Persian fallback (`Vazirmatn`)**: Used automatically when locale is `fa`; letter spacing set to `0` so cursive glyphs stay joined.
- **Type scale (`BitChordTypography`)**:
  - `displayLarge`: 34sp / W800 / `-0.5sp`
  - `headlineLarge`: 30sp / W800 / `-0.4sp`
  - `headlineMedium`: 22sp / W700 / `-0.25sp`
  - `titleLarge`: 20sp / W700 / `-0.2sp`
  - `titleMedium`: 16sp / W600 / `+0.05sp`
  - `bodyLarge`: 16sp / W400 / `+0.2sp`
  - `bodyMedium`: 14sp / W400 / `+0.3sp`
  - `labelMedium`: 12sp / W600 / `+0.25sp`
  - `labelSmall`: 11sp / W600 / `+0.3sp`

### 1.3 Artwork-Driven Dynamic Theming (`sharedUi/.../ui/theme/ArtworkPalette.kt`)
Every album, playlist, and artist page derives its complete palette from the artwork (or server-supplied `ArtworkKeyColors`):
- `ArtworkPalette`: `background`, `wash`, `elevated`, `accent`, `onBackground`, `onBackgroundVariant`, `divider`.
- **Extraction**: Decodes `PALETTE_PX = 128` thumbnail, quantizes `SWATCH_COUNT = 24` swatches:
  - `dominant`: highest population from unfiltered swatches (avoids turning monochrome/dark covers maroon).
  - `vibrant`: highest `saturation * sqrt(population)` from filtered swatches (falls back to all).
  - `edge`: flat RGB mean of the bottom `18%` (`EDGE_BAND = 0.18f`) for seamless blur-to-page handoff.
  - `topBandLuminance`: WCAG linear-light relative luminance of top `10%` (`TOP_BAND = 0.10f`) to drive status-bar scrim opacity (`0.16f..0.65f`).
- **Neutral guard**: `CHROMATIC_SATURATION_THRESHOLD = 0.12f` prevents boosting grey quantization noise into red/brown tints.
- **Caching & fade**: LRU `seedCache` (128 entries). Known URLs paint on frame 1 (`snap()`); new sleeves crossfade in `TINT_FADE_MS = 260ms`.
- **Dark mode HSL targets**: `background` L=`0.13`, `wash` L=`0.14..0.24`, `elevated` L=`0.22`, `accent` L=`0.62..0.78`, `onBackgroundVariant` L=`0.80` (hue-tinted secondary text, not translucent white), `divider` white `12%`.
- **Light mode HSL targets**: `background` L=`0.91`, `wash` L=`0.78..0.90`, `elevated` L=`0.83`, `accent` L=`0.30..0.44`, `onBackgroundVariant` L=`0.34`, `divider` black `10%`.

### 1.4 Frosted Glass, Liquid Glass & Chrome
- **Haze-backed frosted bars**: `OptimizedHaze.kt`, `FrostedTopBar.kt`, `TopFadeBlur.kt`, `BottomFadeScrim.kt`.
- **Liquid Glass (`app/.../ui/components/LiquidGlass.kt` + `backdrop/` runtime shaders)**:
  - Opt-in via `liquidGlass` setting (`false` default) with `glassPerformance` toggle and `reduceDynamicBlur` / `disableBlendEffects` / `progressiveBlur` toggles.
  - Constants: `VIBRANCY = 1f`, `BLUR_RADIUS_DP = 8f`, `LENS_HEIGHT = 0.5f`, `LENS_AMOUNT = 0.5f`, `LENS_MAX_DP = 48f`, `SURFACE_OPACITY = 0.4f`, `GLASS_RESOLUTION_SCALE = 0.33f`.
  - Frost fallback: `FROST_BLUR_RADIUS_DP = 16f`, `FROST_RESOLUTION_SCALE = 0.25f`, `DARK_INDICATOR_OPACITY = 0.14f`.
- **Floating Bottom Tab Bar (`FloatingBottomBar.kt`, `floatingtabbar/FloatingTabBar.kt`, `GlassSelectionPill.kt`, `GlassNavBar.kt`)**:
  - Jelly/pill stretch deformation constants: `STRETCH = 0.16f`, `SQUASH = 0.5f`.
  - Selection pill settles with `spring(stiffness = Spring.StiffnessMediumLow)`.
- **iOS 26 Capsule Switch (`IosSwitch.kt`)**:
  - Dimensions: track `64×28dp`, thumb `40×24dp`, padding `2dp`.
  - Colors: on `#30D158` (dark) / `#34C759` (light); off `#8E8E93` at `36%` / `22%`.
  - Thumb travel: `spring(dampingRatio = 0.78f, stiffness = 700f)`.
  - Press stretch: `1.18f` from trailing edge using `spring(dampingRatio = 0.7f, stiffness = 900f)`.
  - Plays `Haptic.ToggleOn` / `Haptic.ToggleOff` on value flip.
- **iOS Rubber-Band Overscroll (`app/.../ui/utils/IosOverscroll.kt`)**:
  - Replaces Android stretch/glow with UIKit-style formula: `rubberBand(d, dim) = (1 - 1 / (|d| * 0.55 / dim + 1)) * dim / 0.55 * sign(d)`.
  - Settle spring: `DampingRatioNoBouncy`, `normalBounceStiffness = 247f` (or `fastBounceStiffness = 130f` when `|v| > 5000f`), velocity clamped to `±10_000f`.
- **Other polished primitives**: `ContinuousCornerShape.kt`, `SquirclePillShape.kt`, `PillSegmentedControl.kt`, `HeldContextMenu.kt` + `IosMenu.kt`, `LongPressOrigin.kt`, `Skeletons.kt`.

---

## 2. Mesh Gradients & Player Backdrops

Three selectable `PlayerTheme` modes (`shared/.../data/settings/PlayerEnums.kt`):

| Mode | File | Technique | Cost / Behavior |
|---|---|---|---|
| `DEFAULT` | `ArtworkMeshBackdrop.kt` | **Seam-anchored 6×6 artwork mesh** | Pre-blurred 32×32 CPU texture, 1 bilinear draw, **zero live `RenderEffect`** |
| `LEGACY` | `MeshGradient.kt` | **4-blob quantised radial mesh** | 4 radial gradients + `64dp` layer blur, drifts on track change then rests |
| `SIMPLE` | `ArtworkMeshBackdrop.kt` | **Full artwork CPU box-blur** | 128px decode, 3 box-blur passes, 320ms crossfade; also used on Lyrics/Queue/Tablet |

### 2.1 `DEFAULT`: Seam-Anchored Artwork Mesh (`ArtworkMeshBackdrop.kt`)
- **Why**: Avoids turning a cover that is 90% black + 10% red into an all-red screen, and removes the 60 Hz full-screen `RenderEffect` blur cost.
- **Pipeline**:
  1. Decodes still sleeve at `MESH_PX = 120` (exact multiple of `MESH_GRID = 6`), or strides live canvas frames at `MESH_SAMPLE = 128`.
  2. Averages into a `6×6` grid, **flipped vertically** so row 0 is the artwork's bottom edge.
  3. Applies `lifted()` per cell: `saturation *= 1.12f` (`MESH_VIBRANCE`), `lightness >= 0.045f` (`MESH_FLOOR`).
  4. `rotatedBelowSeam()`: keeps row 0 untouched so the mesh meets the sleeve bottom seamlessly; cyclically shifts (and 50% mirrors) rows `1..5` with a deterministic seed (`url.hashCode()`) so faces/logos don't mirror directly below the sleeve while preserving neighbor color gradients.
  5. Smoothstep-resamples `6×6` → `MESH_TEX = 32×32`.
  6. Bakes softness via `MESH_BLUR_PASSES = 3` separable box-blur passes of `MESH_BLUR_RADIUS = 1` (~1.4 texels Gaussian, ≈32dp live blur on phone).
  7. Draws row 0 stretched above `seamY` and the full grid below `seamY`, plus a light scrim (`Black 0.06 → 0.30`).
- **Crossfades & caches**:
  - LRU `meshCache`: 64 entries. Retry policy: `MESH_ATTEMPTS = 4`, `MESH_RETRY_DELAY_MS = 1_500L`.
  - Track skip crossfade: `MESH_FADE_MS = 900ms` (`FastOutSlowInEasing`).
  - Live motion canvas follow: `MESH_LIVE_FADE_MS = 100ms` (`LinearEasing`); interrupted fades bake the current blend into a single mesh via `blendedMesh()` so rapid frames never flicker.
  - Rejects near-black initial decoder frames via `isLikelyBlackFrame()`.

### 2.2 `LEGACY`: 4-Blob Radial Mesh (`MeshGradient.kt`)
- 4 anchor points: `(0.20, 0.25)`, `(0.80, 0.20)`, `(0.75, 0.80)`, `(0.25, 0.75)` with irrational-multiple speeds `[1f, -0.7f, 0.85f, -1.15f]` and orbit amplitude `0.16`.
- Blob radius `0.62 * maxDimension`, center opacity `BLOB_ALPHA = 0.85f`, radial falloff uses `smootherStep` stops (`FADE_CURVE_STOPS`) to eliminate ring artifacts.
- `scaleX = scaleY = 1.3f` inside `.clipToBounds()` before `.blur(64.dp)` so clamped blur edges never show.
- Palette tuning: `saturation *= 1.35f`, `lightness in [0.28, 0.58]`; base color dimmed to `L = 0.12`.
- Track skip color crossfade: `colorFadeMillis = 1400ms` (Oklab via Compose `lerp`).
- Orbit drift: `DRIFT_RADIANS = PI * 0.45f` over `driftMillis = 8_000ms` (`FastOutSlowInEasing`), then rests to save battery. `continuous = true` orbits indefinitely (used on Replay cards) at `4 * driftMillis` linear.
- Scrim overlay: `Black 0.10 → 0.38`.
- **Welcome/Onboarding cycling palettes (`WelcomeMeshPalettes`)**: 6 curated 4-color palettes (Apple red/violet/ember, Sunset, Ocean, Aurora, Grape/Rose, Gold) stepping every `MESH_CYCLE_MILLIS = 3_600ms`.

### 2.3 `SIMPLE` / Secondary Surface Blur (`FullArtworkBlurBackdrop`)
- Decodes `128px` copy, runs `3` box-blur passes (`radius = max(2, min(w,h)/12)`), LRU cache of 8 entries (64 KiB each).
- Crossfades on track change over `320ms` (`FastOutSlowInEasing`).
- Scrim: `Black 0.34 (0%) → 0.48 (55%) → 0.64 (100%)`.

---

## 3. Now Playing Screen, Transitions & Motion Choreography

### 3.1 Mini-Player → Full Player Sheet Motion (`PlayerSheetMotion.kt` & `PlayerDock.kt`)
- **Docking illusion**: `PlayerDock` shares the mini-player artwork's screen `Rect` and corner radius (`8.dp` default) via `localToScreen` (accounting for glass-bar scaling). Portrait artwork flies smoothly between the mini bar and hero slot while chrome fades (`DOCK_FADE_LEAD = 0.15f`).
- **Open/close spring**: Critically damped (no bounce), ~0.45s response:
  - `dampingRatio = Spring.DampingRatioNoBouncy`
  - `stiffness = 195f` (`SLIDE_STIFFNESS`)
  - `visibilityThreshold = 0.5f` px (`SLIDE_SETTLED_PX`)
- **Gesture handoff**: Captures real-time touch velocity (`0.4 * prev + 0.6 * instant`) and average pull velocity (handles short fast flicks with zero terminal velocity); passes initial velocity into the spring. Disables Material sheet window animations during programmatic open/close (`setWindowAnimations(0)`), restores after `600ms`, and sets `FLAG_NOT_TOUCHABLE` immediately on close so touches pass straight through to the underlying page.
- **Mini-player pull**: `MiniPlayer.kt` uses `PULL_BIAS = 1.5f` and `PULL_LIFT_RATE = 0.5f`.

### 3.2 Artwork Scaling, Canvas & Deck (`NowPlayingScreen.kt`)
- **Play/pause artwork scale**: `ARTWORK_EXPANDED_SCALE = 1f`, `ARTWORK_PAUSE_SHRINK_SCALE = 0.88f`, `ARTWORK_DRAG_SHRINK_SCALE = 0.94f`, duration `ARTWORK_SCALE_DURATION_MS = 500`.
- **Artwork modes**:
  - Standard rounded sleeve, `fullBleedArtwork` (default `true`), `portraitCoverArt` (`4:3` ratio, `PORTRAIT_COVER_HEIGHT_RATIO = 4f / 3f`).
  - **Animated album canvas / Spotify Canvas**: `CanvasArtworkPlayer.kt`, `SpotifyCanvasAuthScreen.kt`, `SPOTIFY_CANVAS_RESUME_DELAY_MS = 1_000L`, `SPOTIFY_CANVAS_CONTROLS_IDLE_MS = 5_000L`, `SPOTIFY_CANVAS_CONTROLS_ANIMATION_MS = 420`, `SPOTIFY_DECK_TOP_FADE_FRACTION = 0.28f`, `MESH_REFRESH_MS = 3_000L`, `MESH_LIVE_REFRESH_MS = 100L`, `MESH_LIVE_CAPTURE_PX = 64`, `MESH_SEAM_MOVE_MS = 320`.
  - **Music video mode**: `MusicVideoPlayer.kt`, `MusicVideoLayout.kt`.
  - **AutoMix visual blend**: `AutoMixCanvas.kt`, `AutoMixAmbient.kt`, `AutoMixCover.kt`, `AutoMixRevealClock.kt`, `AndroidAutoMixReveal.kt`, `AUTOMIX_CANVAS_RETIRE_MS = 700`.
- **Queue/lyrics swipe transitions**: `QUEUE_TRAVEL_MS = 420`, `QUEUE_CARRY_FRACTION = 0.3f`, `QUEUE_FLICK_VELOCITY = 450f`, `PLAYER_DECK_FADE_IN_MS = 700`, `LYRICS_CONTROLS_IDLE_MS = 5_000L`.
- **Seek settle tolerance**: `SEEK_SETTLE_TOLERANCE_MS = 1_500L`, `SEEK_SETTLE_TIMEOUT_MS = 4_000L`.
- **Horizontal song-info swipe (`SongInfoTransition.kt`)**:
  - Drags title/artist/explicit badge horizontally in viewport-width units (stationary action buttons stay fixed).
  - Previews actual neighbour (respects shuffle order & repeat-all wrap).
  - Settle tween: `SONG_INFO_SLIDE_MS = 280ms` (`LinearOutSlowInEasing`), `SONG_INFO_CONFIRM_MS = 1_000L` safety timeout.
- **Landscape / Tablet player (`LandscapePlayer.kt`)**: 3-pane layout (`PlayerPane`: `Main`, `Lyrics`, `Queue`) with `PlayerSidePanels.kt` and `PlayerDrawer.kt`.

### 3.3 Transport Controls & Micro-Interactions
- **Play/Pause Contour Morph (`PlayerPlayPauseMotion.kt`)**:
  - Genuine vector outline morph between Play triangle (split at `50%` width into two chains) and Pause bars (`1024` outline samples, resampled to `256` outer-chain points, cached globally in `ConcurrentHashMap`).
  - Morph spring: `DampingRatioLowBouncy`, `StiffnessLow`.
  - Pinch-and-pop scale pulse: dips to `DipScale = 0.12f` (`stiffness = 2500f`, `damping = 1f`), returns once within `0.03f` to `1f` (`stiffness = 322f`, `damping = 0.68f`, peak ~`1.05`).
  - Press circle hold: `85ms`, releases when morph is within `20%` remaining.
- **Skip Next/Previous Conveyor Choreography (`PlayerSkipMotion.kt`)**:
  - 3-part conveyor using the drawable's actual two arrowhead contours over `600ms`:
    - `FRONT` arrowhead contracts/fades out in first `35%` (`210ms`) via smoothstep.
    - `SURVIVOR` (back) arrowhead translates forward along cubic Hermite curve (`t + t²(1-t)`) settling at `90%`.
    - `NEW` arrowhead grows/fades in from `28%` → `90%`.
  - Rapid taps coalesce into at most one pending cycle using Hermite velocity continuation (no backlog, no overshoot).
  - Press feedback disc: diameter `1.7×` glyph size, `8%` alpha with outer `8%` radial feather, `45ms` in / `125ms` hold / `100ms` out.
- **Apple Music Hairline Scrubber (`ThinSlider.kt`)**:
  - No thumb knob; capsule thickens on drag from `idleHeight = 7.dp` → `activeHeight = 12.dp` with `spring(DampingRatioMediumBouncy, StiffnessMediumLow)`.
  - Supports `loading` travelling sheen (`SHEEN_BAND_FRACTION = 0.34f`, `LOADING_MIN_MS = 600L`), `mixing` crossfade sheen, `transitionWindow` bright region showing planned Automix overlap (`WINDOW_FADE_MS = 500`, `WINDOW_FEATHER_SHARE = 0.4f`), and `mixPulse` beat-synced breathing (`BREATH_NANOS = 1.8s`).
  - Supports `vibrant` colour-dodge ink mode.
- **Additional Now Playing controls/sheets**:
  - `ArtistCredits.kt` (tappable multi-artist credits / picker)
  - `AudioOutputSheet.kt` + `AudioOutputLabels.kt` + `DacVolumeHud.kt` (Bluetooth/USB DAC/Cast routing, live bit-perfect indicator)
  - `SourceQualityBadge.kt` (Lossless, Hi-Res, Dolby Atmos, DSD, codec/sample rate/bit depth)
  - Stats for nerds overlay (`showNerdStats`)
  - `KaraokeControl.kt` / `KaraokeMix.kt` / `KaraokeStatus.kt` (vocal removal/mixing slider)
  - `MixViewPopup.kt` (Automix transition timeline popup)
  - `ListenTogetherMembersSheet.kt` (live jam participants)
  - `hideVolumeBar`, `hidePlayerHandle`, `hideStatusBarInPlayer`, `hideSongStatus`, `hideLyricsPreview`, `showTotalDuration`, `keepScreenOn` toggles.

---

## 4. Lyrics System & Animation Styles

### 4.1 Sync Granularity & Structure
Supports all three sync levels plus rich Apple Music metadata (`shared/.../data/lyrics/`):
1. **Syllable / Word-synced** (`TtmlLyrics.kt`, `EnhancedLrc.kt`, `SyllableRuns.kt`): Continuous GPU-smooth horizontal gradient wipe (`WIPE_FEATHER = 30.dp`) across characters, **not** abrupt word-by-word color snapping.
2. **Line-synced** (`LrcLib.kt`, `KuGou.kt`, `YouTubeLyrics.kt`, `Megalobiz.kt`): Whole-line highlight transitions.
3. **Plain text fallback** (`Genius.kt`).
4. **Duet / multi-voice alignment** (`LyricAlignments.kt`): Opposite-side alignment with reserved `DUET_LANE = 44.dp` clear lane so voices never collide.
5. **Backing / answering vocals** (`BackgroundVocals.kt`): Smaller secondary voice (`23sp / 29sp`, `BACKING_ALPHA = 0.72f`, `BACKING_REST_SCALE = 0.94f`, `BACKING_RISE = 6.dp`) opening `BACKING_LEAD_MS = 250L` early over `400ms` and closing over `450ms`.
6. **Overlapping vocals** (`LyricFocus.kt`): `activeLyricRows()` keeps *every* unfinished vocal active simultaneously.
7. **Instrumental gaps / interlude dots** (`LyricGaps.kt`): Collapsible `40dp` break row (`16dp` spacing) with `GAP_DOTS = 3` (`13dp`, `5dp` gap, rest alpha `0.25f`, rest scale `0.76f`) counting down the interlude.

### 4.2 Self-Steering Lyric Playhead (`LyricClock.kt`)
Modeled after `am-lyrics` compositor clock:
- Every reading carries its own `System.nanoTime()` sample stamp (`PlaybackPosition`).
- Never moves backwards unless an explicit `discontinuity` (seek/skip/restart) arrives.
- Learns true playback rate continuously over a `900ms–4000ms` window (handles `0.5×–2.0×` speed and Automix tempo stretching).
- Smooth error correction: `CORRECTION_MS = 600ms`, max slew `+25%`, max slow `-50%` (never freezes).
- Small gaps (`300ms..2000ms`) glide over `GLIDE_MS = 260ms` with smoothstep; large jumps (`> 3000ms`) snap immediately.

### 4.3 Signature Lyrics Visual Effects (`PlayerLyrics.kt`)
- **Unsung / sung contrast**: `UNSUNG_ALPHA = 0.45f` in full panel, `UNSUNG_ALPHA_STRIP = 0.55f` in compact strip.
- **Per-letter held-note bloom (glow)**: Attached only to letters of `growingWords` (carried notes, not patter). `GLOW_ALPHA = 0.62f`, `GLOW_RADIUS = 6.dp`, `GLOW_ROOM = 10.dp` outset (`alphaLayerWithOutset` avoids clipping halo).
- **Word lift & letter swell**: Active words rise `WORD_RISE = 2.dp` off the baseline; rows with growing words reserve `GROW_HEADROOM = 3f` × `WORD_RISE`.
- **Distance falloff & focus blur**:
  - Centered/tablet alpha: `[1.0, 0.80, 0.70, 0.58, 0.46]`
  - Phone top-focused alpha: `[1.0, 0.74, 0.60, 0.48, 0.40, 0.34]`
  - Per-line blur (`lyricsBlur` toggle): `[0.dp, 1.dp, 1.dp, 1.7.dp, 2.4.dp]`
  - Browsing alpha (manual scroll): `0.8f`; inactive scale `0.98f`; pressed scale `0.96f`.
- **Scroll handover & stagger**:
  - Single shared curve: `LYRIC_EASING = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)`.
  - Run-up lead: `gap.coerceIn(350ms, 500ms)`, settle `400ms`.
  - Staggered wave: `STAGGER_STEPS = 3`, `STAGGER_FRACTION = 0.06f` per trailing row.
- **Sub-lyrics (Romanization & Translation)** (`LyricsDisplayMode`: `Original`, `Romanized`, `Translated`):
  - Font: `20sp / 25sp` (lead), `16sp / 21sp` (backing), alpha `0.85f`, tucked `6.dp` up into glow inset.
  - Open `460ms` / close `260ms`.
  - **Particle dissolve transition (`LyricsTranslationMotion`)**: On language switch, `PARTICLES_PER_VOICE = 18` glyph-anchored particles drift and fade with soft double-circle halos over `TRANSLATION_MOTION_MS = 540ms` (draw-only, zero list scroll or reflow).
- **Loading skeleton**: Realistic wrapped-line blocks (`SKELETON_BLOCKS`) matching `34sp` cap height (`26dp` bar, `15dp` leading, `35dp` gap), `1400ms` shimmer period.
- **Lyrics tools & sharing**:
  - `LyricsOffsetSheet.kt` (manual sync timing offset `lyricsOffsetMs`)
  - `LyricsProviderSheet.kt` / `LyricsSourcesDialog.kt` (switch/reorder providers per track)
  - `TranslationLanguageDialog.kt`
  - `LyricsShare.kt` / `AndroidLyricsShareSheet.kt` / `LyricsShareCard.kt` / `LyricsShareVideo.kt` (shareable image cards & **video clips** with optional logo toggle `lyricsCardLogo`).
- **11 Offered Lyrics Providers (`LyricsSource`, default priority order)**:
  1. `LRC_RED` (syllable/word-synced, Apple timings by recording)
  2. `BINI_LYRICS` (syllable/word-synced, matched on recording/ISRC)
  3. `BETTER_LYRICS` (word-synced, Apple Music)
  4. `BETTER_LYRICS_PORTATO` (word-synced, QQ Music karaoke)
  5. `LYRICS_PLUS` (syllable-synced, community mirrors)
  6. `UNISON` (word-synced, community)
  7. `YOUTUBE_TRANSCRIPT` (line-synced captions)
  8. `YOUTUBE_MUSIC` (line-synced official tab)
  9. `KUGOU` (line-synced)
  10. `LRCLIB` (line-synced)
  11. `GENIUS` (plain text fallback)
  - *(Hidden in code: `SIMP_MUSIC`, `MEGALOBIZ`)*
  - Plus `EmbeddedLyrics.kt` (local file embedded tags) and `prioritizeSyllableSync` setting.

---

## 5. Queue (`PlayerQueue.kt`, `QueueSwipeRow.kt`, `QueueSelection.kt`, `QueueHeadingMotion.kt`)

- **3 logical sections (`QueueSection`)**: `USER` (manually queued / play next), `CONTEXT` (album/playlist), `AUTOPLAY` (infinite radio/suggestions).
- **History toggle**: `showQueueHistory` reveals previously played tracks.
- **Drag-to-reorder**: Direct handle drag within queue.
- **Swipe-row gestures (`QueueSwipeRow.kt`)**:
  - LTR swipe-left = `REMOVE` (`#E35B67` trash icon); swipe-right = `QUEUE` (Add to Queue or Play Next depending on `swipeToPlayNext`).
  - Commit threshold: `45%` of row width; haptic `Haptic.Tick` on arm with `36%` hysteresis disarm.
  - Animations: `180ms` slide out + height collapse (`FastOutSlowInEasing`), `160ms` fade-in arrival for same-section moves, `220ms` snap-back on cancel.
  - TalkBack/Switch Access exposes equivalent `customActions`.
- **Multi-select / bulk actions**: `QueueSelection.kt` + `QueuePlaylistPicker.kt` (save selection/queue to playlist).
- **Inline notices**: `QueueActionNotice.kt`.
- **Playback modes**: Shuffle, Repeat Off/All/One, Autoplay, `dontRepeatSuggestions`.

---

## 6. Search (`sharedUi/.../ui/screens/SearchScreen.kt`)

- **Unified search field**: `SearchField.kt` with instant typeahead dropdown (`searchTypeaheadDropdown`, `TypeaheadSongRow`).
- **Search suggestions**: `searchSuggestions` / `SuggestionRow`.
- **Recent history**: `SearchHistory.kt` supporting both text queries (`recentSearches`) and entity rows (`recentAddonSearches`, `RecentSearchEntityRow`).
- **Category filters (`SearchFilter`)**: Structured `searchSections` with featured `TopResultCard`.
- **Local/Library search**: `librarySearchResults` searches inside user's saved library.
- **Browse / Explore**: `ExploreScreen.kt`, `BrowseRow`, `MixesScreen.kt`.

---

## 7. Home & Library (`HomeScreen.kt`, `LibraryScreen.kt`, `SpotifyStyleLibraryPage.kt`, `TopPicksShelf.kt`, `SpeedDialShelf.kt`)

- **Home feed**:
  - Fully customizable & reorderable sections via `HomeLayout` / `HomeLayoutDialog.kt`.
  - Optional toggles: `hideRecents`, `hideHomeVideos`, `hideTopPicks`, `homeSpeedDial`, `hideHomeChips`, `hideHomeMoods`, `squareVideoThumbnails`, `preferMusicOnly`.
  - Embedded `ReplayCard` / `ReplayYearButton` for listening recaps.
- **Library**:
  - Quick links (`LibraryLinkList`), pinned playlists (`pinnedPlaylists`), drag-reorderable playlists (`ReorderPlaylistPage.kt`), playlist filtering (`PlaylistFilter.kt`).
  - Dual layout styles: Apple Music–style `LibraryScreen` (List/Grid shelves, `LibraryGridPage`, `LibrarySort`) and `SpotifyStyleLibraryPage` (`SpotifyLibraryScreen.kt`).
  - Local music browser (`LocalFolder.kt`, `LocalMusicSort`, `LibraryViewType.LIST/GRID`, `filterNonMusicAudio`).
  - Downloads manager (`DownloadManagerSheet.kt`, embedded metadata/lyrics, auto-sync playlists, liked songs auto-download).
  - History screen (`HistoryScreen.kt`).
  - Replay / Wrapped-style stories (`ReplayScreen.kt`, `ReplayStories.kt`, `ReplayPoster.kt`, `ReplayShareSheet.kt`, and full year recap `replay/year/*` with audio & motion).

---

## 8. Settings Taxonomy (`SettingsSheet.kt` & `AppSettings.kt`)

Searchable category-based iOS-style settings (`SettingsCategory`, 12 groups):

1. **Downloads**: `downloadQuality` (`LOW`/`MEDIUM`/`HIGH`/`LOSSLESS`), `wifiOnlyDownloads`, `exportDownloads`, `syncDownloadedPlaylists`, `downloadLikedSongs`.
2. **Playback**:
   - Network-tiered quality: `audioQualityWifi`, `audioQualityCellular` (`LOW` ~64kbps, `MEDIUM` ~171kbps Opus, `HIGH` JioSaavn 320kbps, `LOSSLESS` FLAC/ALAC addons + fallback).
   - Transitions: `crossfadeSeconds` (0–12s), `smartFadeEnabled` (Automix DJ beat-match & tempo stretch), `automixPerformanceMode`, `automixSameAlbum`, `autoMixArtwork`, `smartVersionAlignment`.
   - Audio engine & DAC: `outputPcmMode`, `preferUsbDac`, `bitPerfectMode`, `usbAllowFixedVolume`, `convertForLimitedDac`, `loudnessNormalization`, `loudnessOffOnSpeaker`, `dolbyAtmos`, `spatialAudio`, `directSourceStream`, `youtubePremiumAudio`, `skipSilence`, `smartTrackBuffering`, `playbackSpeed` (0.5×–2.0×).
   - Equalizer (`EqualizerScreen.kt`, `EqualizerMode.DYNAMIC` with XY tone pad `equalizerToneX/Y`, focus, balance, presets, manual bands).
   - Karaoke mode (`karaokeEnabled`, `karaokeMix`).
   - Queue/Lyrics: `autoplay`, `autoPlayOnBluetoothConnection`, `showQueueHistory`, `swipeToPlayNext`, `dontRepeatSuggestions`, `syncedLyrics`, `lyricsSources`, `lyricsSourceOrder`, `prioritizeSyllableSync`, `lyricsOffsetMs`, `translationLanguage`, `sleepTimerFadeOut`.
3. **Content Preferences**: `homeLayout` reorder, `hideRecents`, `hideHomeVideos`, `hideTopPicks`, `homeSpeedDial`, `hideHomeChips`, `hideHomeMoods`, `preferMusicOnly`, `squareVideoThumbnails`, `replayGenres`, `filterNonMusicAudio`.
4. **Appearance**:
   - `themeMode` (Dark/Light/System), `appFont` (Default SF Pro Display / Legacy heavy).
   - `playerTheme` (`DEFAULT` seam mesh / `LEGACY` 4-blob / `SIMPLE` blurred cover).
   - `fullBleedArtwork`, `fullBleedDetailArtwork`, `portraitCoverArt`.
   - `liquidGlass`, `glassPerformance`, `progressiveBlur`, `reduceDynamicBlur`, `disableBlendEffects`, `lyricsBlur`.
   - Canvas: `animatedCanvas`, `disableArtistVideo`, `canvasOverCellular`, `disableSpotifyCanvas`, `spotifyCanvasAutoHide`, `prioritizeSpotifyCanvas`.
   - Player UI toggles: `hideVolumeBar`, `hidePlayerHandle`, `hideStatusBarInPlayer`, `hideSongStatus`, `hideLyricsPreview`, `lyricsCardLogo`, `showTotalDuration`, `showNerdStats`, `showBestPart`, `showListenTogetherButton`, `hapticFeedbackEnabled`, `keepScreenOn`.
5. **Lock Screen** (`ui/lockscreen/`): `lockScreenPlayer`, `lockScreenWhenPaused`, `lockScreenLargeClock`, `lockScreenAnimatedArtwork`, `lockScreenTallArtwork`, `lockScreenQuickActions`, `lockScreenKeepAwake`.
6. **Performance**: `highPerformanceMode`, `performanceRefreshRate` (`DisplayRefreshRates.kt`), `reduceAnimation`.
7. **Local Music**: `localMusicFolderUri`, `localMusicSort`, `localMusicViewType`, `downloadedMusicSort`, `downloadedMusicViewType`, SMB (`smbHost`, `smbShare`, `smbBasePath`, auth), WebDAV (`webdavUrl`, auth).
8. **Storage**: `audioCacheLimitBytes`, `showCacheFolder`, cache clearing.
9. **Network**: HTTP/SOCKS5 proxy (`proxyEnabled`, `proxyProtocol`, `proxyHost`, `proxyPort`, auth + per-source overrides), `signatureApiEnabled` / `signatureApiUrl`, `meteredConnection`.
10. **Your Data**: Google Drive backup & devices (`DriveBackupScreen.kt`, `DriveDevicesScreen.kt`, `DriveBackupAlerts.kt`), Account & Scrobbling (`AccountAndScrobblingScreen.kt`: Google, Spotify, Last.fm, ListenBrainz, Resonance), Discord Rich Presence (`DiscordScreen.kt`).
11. **Miscellaneous**: `stopOnTaskRemoved`, `onboardingComplete`, Listen Together (`ListenTogetherScreen.kt`, `PartyServerEditor.kt`), Connect (`ConnectSettings.kt`), Sources/Addons (`SourcesScreen.kt`), Wear OS companion (`WearOsSettings.kt`, `WatchInstaller.kt`, `WearBridge.kt`), Updates (`UpdateAvailableDialog.kt`).
12. **Language**: In-app localization across 21+ languages (`sharedUi/src/commonMain/composeResources/values-*/strings.xml`), `AppLanguageDialog.kt`.

---

## 9. Multi-Platform & Ecosystem Extras

- **Widgets & Quick Settings Tile**: `MediaWidget.kt`, `MediaWidgetPill.kt`, `MediaWidgetArt.kt`, `MediaWidgetSnapshot.kt`, `PlaybackTile.kt`.
- **Android TV (`:tv`)**: TV UI reusing `SyncedLyricsPanel` with `centerFocus = true`.
- **Wear OS (`:wearos`)**: Watch app receiving pre-quantised 4-color `artworkMeshColors()` from the phone.
- **Listen Together / Jam**: Synchronized party server (`data/listentogether/`, `ServerClock.kt`, `JamInvite.kt`, QR code invites via `QrCode.kt`).
- **Casting**: `CastDialog.kt`, `playback/cast/`.
- **DSD / Native Audio**: `native/`, `playback/dsd/`, `playback/audio/`.
- **Onboarding**: `OnboardingScreen.kt` over cycling `WelcomeMeshPalettes`.
