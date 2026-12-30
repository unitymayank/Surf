# Repository Lineage — BitChord → Auris / ReChord / wavr & Others

This report traces exact source-level forks, shared modules, and upstream inspirations observed in `/tmp/refs/`.

## 1. Lineage Diagram

```mermaid
flowchart TD
    BC["BitChord (kushagrasinghx)<br/>rootProject: BitChord<br/>namespace/appId: com.music.bitchord<br/>GPL-3.0"]
    AU["Auris<br/>rootProject: BitChord<br/>namespace/appId: com.music.bitchord<br/>GPL-3.0 (+ desktopApp)"]
    RC["ReChord (dabestakoh)<br/>rootProject: BitChord<br/>namespace: com.music.bitchord<br/>appId: com.music.rechord<br/>GPL-3.0 (+ loopmix)"]
    WV["wavr (flamex111)<br/>rootProject: Wavr<br/>namespace/appId: com.music.wavr<br/>LICENSE: AGPL-3.0 / NOTICE: GPL-3.0"]

    CV["Convx / Kyant0 backdrop<br/>Liquid Glass (42 files, GPL-3.0)"]
    MM["Mochy Music (@realidkroo)<br/>Poster style concept (GPL-3.0)"]
    LY["Laya (@impin2rex)<br/>Lock screen & Hide AI songs (GPL-3.0)"]
    LF["Lyricify (WXRIW)<br/>Live album cover concept (CC BY-SA 4.0)"]
    LW["LastWave (Discord AIDL IPC)"]

    ST["SmartTube (yuliskov)<br/>app.smarttube (GPL-3.0)"]
    MT["meetube<br/>namespace: com.liskovsoft.smartyoutubetv2.tv<br/>GPL-3.0"]

    EM["Echo-Music (iad1tya)<br/>Independent native Android<br/>echo.music.iad1tya (GPL-3.0)"]
    SM["SimpMusic (maxrave-dev)<br/>Independent KMP + core submodule<br/>com.maxrave.simpmusic (GPL-3.0 + Sec 7)"]

    BC --> AU
    BC --> RC
    BC --> WV
    CV --> BC
    MM --> RC
    RC -->|"Poster concept subset"| WV
    LY --> WV
    LF --> WV
    LW --> WV
    ST --> MT
```

## 2. Shared Identifiers & Source-Level Proof

| Artifact | BitChord | Auris | ReChord | wavr |
|---|---|---|---|---|
| `rootProject.name` | `BitChord` | `BitChord` | `BitChord` | `Wavr` |
| `app/build.gradle.kts` `namespace` | `com.music.bitchord` | `com.music.bitchord` | `com.music.bitchord` | `com.music.wavr` |
| `app/build.gradle.kts` `applicationId` | `com.music.bitchord` | `com.music.bitchord` | `com.music.rechord` | `com.music.wavr` |
| Dev `applicationId` | `com.dev.bitchord` | `com.dev.bitchord` | `com.rechord.preview` | `com.music.wavr.dev` |
| `InnerTubeX` `compileSdk = 37` comment | Identical | Identical | Identical | Identical |
| KMP `:shared` + `:sharedUi` | Yes | Yes | Yes | Yes |
| `:tv` & `:wearos` modules | Yes | Removed | Yes | Yes |
| `:desktopApp` module | No | **Added** | No | Separate branch |
| Go `backend/` (party server) | Yes | Yes | Yes | Yes |
| `native/analyzer` & `native/ffmpeg` | Yes | Yes | Yes | Yes |
| `native/onnxruntime` | Yes | Removed | Removed | Yes |
| `native/loopmix` | No | No | **Added** | **Added** |
| `ADDITIONAL.md` boilerplate | Identical | Identical | Extended | Identical |

## 3. Architectural Implications for Surf

1. **Zero direct copy/vendor from `com.music.bitchord.*`**: Because 4 of the 7 repos share the same package namespace and native layer, vendoring any two of them would collide instantly.
2. **Independent clean-room reimplementation**: Surf implements each experience as its own Kotlin package (`experiences/{echo,simpmusic,meetube,rechord,wavr,bitchord,auris}`) atop Surf's unified `core/` engine, avoiding all namespace collisions and keeping GPL/AGPL exposure strictly documented.
3. **Attribution hygiene**: Any design inspiration credited in Surf's About / Credits screen should reference BitChord, Auris, ReChord, wavr, Mochy Music, Echo-Music, SimpMusic, and meetube transparently.
