# Surf v3 Multi-Experience Architecture

Surf v3 unifies **7 distinct music-player experiences** inside a single Android application with **zero duplicate audio services or `ExoPlayer` instances**. **Echo Music** is the default foundation experience.

## 1. Core Design Principles

1. **Single Audio Engine, Multiple Experiences**  
   All 7 experiences share the application-scoped `SurfPlayerController` (live `Media3 ExoPlayer` + `MergingMediaSource` for adaptive A/V + `OkHttpDataSource` dynamic headers + offline fallback) and `SurfDataContainer` (Room `SurfDatabase`, `SettingsRepository`, `InnerTubeClient`, `LyricsRepository`, `SurfDownloadManager`, `LocalHiResScanner`, `SpotifySyncManager`).
2. **Echo Music Default Foundation**  
   `PlayerExperience.DEFAULT == PlayerExperience.ECHO_MUSIC`. On first launch, reset, invalid persisted ID, or runtime experience failure, Surf automatically selects or recovers to `ECHO_MUSIC`.
3. **Instant Restartless Switching**  
   Switching experiences updates `ExperienceRegistry.activeExperience` and persists `AppSettings.selectedExperience` to DataStore without restarting the process, dropping the queue, or interrupting playback.
4. **Strict Module Contract**  
   Every experience implements `ExperienceModule` and receives a `@Stable ExperienceContext`.

## 2. Package Layout

```text
com.surf.music/
├── core/
│   ├── model/
│   │   ├── ExperienceModels.kt      # PlayerExperience, ExperienceDescriptor, ExperienceCapability
│   │   ├── SettingsModels.kt        # AppSettings.selectedExperience (default = ECHO_MUSIC)
│   │   ├── StreamingModels.kt       # StreamInfo, ExploreFeed, DetailPage, LyricsRaceResult
│   │   └── ...                      # Track, Album, Artist, Playlist, Lyrics, Audio, Feature models
│   ├── experience/
│   │   ├── ExperienceContract.kt    # ExperienceContext, ExperienceModule
│   │   └── ExperienceRegistry.kt    # Registry, switching, safe fallback to ECHO_MUSIC
│   ├── audio/
│   │   ├── SurfPlayerController.kt  # Live Media3 ExoPlayer controller (single instance)
│   │   ├── SurfPlaybackService.kt   # MediaLibraryService / Android Auto
│   │   ├── ExperienceAudioAdapter.kt # Per-experience audio profiles (Agent 3)
│   │   ├── AudioDeviceMonitor.kt    # Speaker / Wired / BT / USB DAC
│   │   └── SurfEqualizerController.kt
│   └── data/                        # Room DB, InnerTube, Lyrics race, Downloads, Settings, Spotify
├── experiences/
│   ├── echo/EchoExperience.kt       # Default foundation (Agent 2)
│   ├── simpmusic/                   # SimpMusic experience (Agent 4)
│   ├── meetube/                     # MeeTube dual video/music experience (Agent 4)
│   ├── rechord/                     # ReChord Vinyl/Poster/DAC experience (Agent 4)
│   ├── wavr/                        # Wavr Dot Matrix/Dial/Spotify experience (Agent 4)
│   ├── bitchord/                    # BitChord Apple Music-style experience (Agent 4)
│   └── auris/                       # Auris NerdStats/Classipod experience (Agent 4)
└── ui/
    ├── SurfRoot.kt                  # Hosts ExperienceRegistry + switcher sheet + fallback banner
    ├── player/, lyrics/, screens/, theme/, components/, navigation/
```

## 3. Experience Contract

```kotlin
@Stable
data class ExperienceContext(
    val app: SurfApp,
    val data: SurfDataContainer,
    val player: SurfPlayerController,
    val settings: AppSettings,
    val pendingDeepLink: Uri? = null,
    val onConsumeDeepLink: () -> Unit = {},
    val onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    val onOpenExperienceSettings: () -> Unit,
    val onSwitchExperience: (PlayerExperience) -> Unit
)

interface ExperienceModule {
    val descriptor: ExperienceDescriptor
    @Composable fun Content(context: ExperienceContext)
}
```

## 4. Lifecycle & Failure Recovery

- On app startup, `SurfRoot` registers `EchoExperience` (and any additional modules provided by Agent 4) into `ExperienceRegistry`.
- `AppSettings.selectedExperience` is persisted in DataStore (`surf_settings`) and included in JSON backup/restore (`SettingsRepository.exportBackupJson()` / `importBackupJson()`).
- If a requested module is missing or unregistered, `ExperienceRegistry.switchExperience()` logs a user-visible `lastSwitchError`, falls back cleanly to `ECHO_MUSIC`, and displays a dismissible recovery banner in `SurfRoot`.
- All 7 experiences expose `context.onOpenExperienceSettings()` which opens the dedicated **Player Experience** switcher modal directly over the active experience without interrupting playback.
