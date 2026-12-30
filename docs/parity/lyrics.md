# Surf Lyrics Engine UI — Wave 2 Parity Checklist

References inspected: SimpMusic (`docs/refs/simpmusic.md`), Echo-Music, BitChord, wavr, MeeTube, Auris.

## Implemented in `app/src/main/java/com/surf/music/ui/lyrics/`

- [x] **5 Seamless Lyrics Styles** (`LyricsEngineUi.kt`):
  - `KARAOKE_WORD` — word-by-word highlight with glowing shadow
  - `SYLLABLE_FLUID` — liquid interpolated fill + dynamic held-note glow
  - `APPLE_BLUR` — distance-based Gaussian blur on API 31+ (`Modifier.blur`) with smooth scale/alpha fallback on API < 31
  - `CENTERED_EDITORIAL` — bold centered poster typography
  - `TRANSLATION_DUAL` — side-by-side original + translation & romanization
- [x] **Backing Vocal & Duet Alignment**:
  - `LyricsLine.isBackground` / `LyricsWord.isBackground` and parenthesized `(ooh)` / `(yeah)` fallback styled smaller, dimmed, italic, indented
  - Secondary `agent` lines (`agent != "v1"`) right-aligned for duets
- [x] **Interlude / Instrumental Pulsing Dots (`LyricGaps`)**:
  - Automatically inserts 3-dot breathing wave when intro `>= 3000ms` or inter-line gap `>= 3000ms` (plus explicit `isInstrumental` lines), tap-to-seek enabled
- [x] **Provider Picker / Manual Refresh Sheet (`LyricsProviderSheet`)**:
  - Shows active source (`BETTER_LYRICS`, `LRCLIB`, `YTM_TIMED`, `NETEASE`, `EMBEDDED`), line count, language, embedded offset, selectable provider list, and Refresh button
- [x] **Timing Offset Adjuster (`-2000ms..+2000ms`)**:
  - `-250ms`, `-100ms`, `+100ms`, `+250ms` stepper controls, **Reset**, and **Tap sync** aligning the next line to the current playback position
  - Uses `effectivePosMs = (positionMs - localOffsetMs).coerceAtLeast(0L)` consistently while preserving `lyrics.offsetMs` for word/syllable lookup
- [x] **Real PNG Share Card Generator (`LyricsShareCard.kt`)**:
  - Renders `Bitmap` via Android `Canvas` + `StaticLayout` with 6 theme gradients (`Artwork`, `Obsidian`, `Sunset`, `Ocean`, `Emerald`, `Rose`), selectable multi-line excerpt (up to 4 lines), optional translation & Surf watermark
  - Saves PNG to `cacheDir/share_cards/` and shares via `FileProvider` (`${packageName}.fileprovider`, `Intent.ACTION_SEND` `image/png`) with automatic fallback to `text/plain` when `FileProvider` is not registered
- [x] **UX & Performance Invariants**:
  - 4s hands-off scroll cooldown (`HANDS_OFF_COOLDOWN_MS = 4000L`)
  - `rememberSaveable` across rotation/config changes
  - Syllable-safe joining (`append(word.text)`)
