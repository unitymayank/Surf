package com.surf.music.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.surf.music.SurfApp
import com.surf.music.core.audio.ExperienceAudioAdapter
import com.surf.music.core.experience.ExperienceContext
import com.surf.music.core.experience.ExperienceRegistry
import com.surf.music.core.model.AppSettings
import com.surf.music.core.model.DownloadType
import com.surf.music.core.model.ListeningStats
import com.surf.music.core.model.PlayerExperience
import com.surf.music.core.model.Track
import com.surf.music.experiences.auris.AurisExperience
import com.surf.music.experiences.bitchord.BitChordExperience
import com.surf.music.experiences.echo.EchoExperience
import com.surf.music.experiences.meetube.MeeTubeExperience
import com.surf.music.experiences.rechord.ReChordExperience
import com.surf.music.experiences.simpmusic.SimpMusicExperience
import com.surf.music.experiences.wavr.WavrExperience
import com.surf.music.ui.components.ExperienceSwitcherSheet
import com.surf.music.ui.navigation.FloatingLiquidBottomBar
import com.surf.music.ui.navigation.SurfDestination
import com.surf.music.ui.navigation.SurfNavigationRail
import com.surf.music.ui.player.FloatingMiniPlayer
import com.surf.music.ui.player.NowPlayingSheet
import com.surf.music.ui.screens.AudioLabScreen
import com.surf.music.ui.screens.DetailPayload
import com.surf.music.ui.screens.DetailScreen
import com.surf.music.ui.screens.DownloadsScreen
import com.surf.music.ui.screens.ExploreScreen
import com.surf.music.ui.screens.HomeScreen
import com.surf.music.ui.screens.LibraryScreen
import com.surf.music.ui.screens.SearchScreen
import com.surf.music.ui.screens.SettingsScreen
import com.surf.music.ui.screens.StatsScreen
import com.surf.music.ui.theme.MeshGradientBackground
import com.surf.music.ui.theme.SurfTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Composable
fun SurfRoot(
    app: SurfApp,
    pendingDeepLink: Uri? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val data = app.dataContainer
    val player = app.playerController
    val scope = rememberCoroutineScope()

    val settings by data.settingsRepository.settings.collectAsState(initial = AppSettings())
    val activeExperience by ExperienceRegistry.activeExperience.collectAsState()
    val switchError by ExperienceRegistry.lastSwitchError.collectAsState()
    var showExperienceSheet by rememberSaveable { mutableStateOf(false) }

    // Register all 7 Surf player experiences once (Echo Music is default)
    LaunchedEffect(Unit) {
        ExperienceRegistry.registerAll(
            listOf(
                EchoExperience,
                SimpMusicExperience,
                MeeTubeExperience,
                ReChordExperience,
                WavrExperience,
                BitChordExperience,
                AurisExperience
            )
        )
    }

    // Keep ExperienceRegistry synchronized with persisted DataStore preference
    LaunchedEffect(settings.selectedExperience) {
        if (ExperienceRegistry.activeExperience.value != settings.selectedExperience) {
            ExperienceRegistry.switchExperience(settings.selectedExperience) { from, to ->
                ExperienceAudioAdapter.onExperienceSwitched(from, to, player)
            }
        }
    }

    val updateSettings: ((AppSettings) -> AppSettings) -> Unit = remember(data, scope) {
        { transform ->
            scope.launch(Dispatchers.IO) {
                data.settingsRepository.update(transform)
            }
        }
    }

    val switchExperience: (PlayerExperience) -> Unit = remember(data, player, scope) {
        { target ->
            val resolved = ExperienceRegistry.switchExperience(target) { from, to ->
                ExperienceAudioAdapter.onExperienceSwitched(from, to, player)
            }
            scope.launch(Dispatchers.IO) {
                data.settingsRepository.setSelectedExperience(resolved)
            }
        }
    }

    val expContext = remember(app, data, player, settings, pendingDeepLink) {
        ExperienceContext(
            app = app,
            data = data,
            player = player,
            settings = settings,
            pendingDeepLink = pendingDeepLink,
            onConsumeDeepLink = onConsumeDeepLink,
            onUpdateSettings = updateSettings,
            onOpenExperienceSettings = { showExperienceSheet = true },
            onSwitchExperience = switchExperience
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = activeExperience,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "experience_switch"
        ) { targetExp ->
            val module = ExperienceRegistry.getModule(targetExp)
            if (module != null) {
                module.Content(expContext)
            } else {
                SurfClassicHost(
                    app = app,
                    pendingDeepLink = pendingDeepLink,
                    onConsumeDeepLink = onConsumeDeepLink
                )
            }
        }

        // Failure recovery banner if a module falls back to Echo Music
        AnimatedVisibility(
            visible = switchError != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp)
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xE67F1D1D))
                    .clickable { ExperienceRegistry.clearError() }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = switchError.orEmpty(),
                    color = Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "DISMISS",
                    color = Color(0xFFFCA5A5),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (showExperienceSheet) {
            ExperienceSwitcherSheet(
                activeExperience = activeExperience,
                onSelect = switchExperience,
                onDismiss = { showExperienceSheet = false }
            )
        }
    }
}

@Composable
fun SurfClassicHost(
    app: SurfApp,
    pendingDeepLink: Uri? = null,
    onConsumeDeepLink: () -> Unit = {}
) {
    val data = app.dataContainer
    val player = app.playerController
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by data.settingsRepository.settings.collectAsState(initial = AppSettings())
    val playbackState by player.playbackState.collectAsState()
    val lyrics by player.lyrics.collectAsState()
    val sponsorSegments by player.sponsorSegments.collectAsState()
    val voteInfo by player.voteInfo.collectAsState()
    val visualizerBands by player.visualizerBands.collectAsState()
    val equalizerState by player.equalizerState.collectAsState()
    val usbDacState by player.usbDacState.collectAsState()
    val outputDevices by player.outputDevices.collectAsState()

    val allTracks by data.libraryRepository.allTracks.collectAsState(initial = data.demoTracks)
    val likedTracks by data.libraryRepository.likedTracks.collectAsState(initial = emptyList())
    val playlists by data.libraryRepository.playlists.collectAsState(initial = emptyList())
    val downloads by data.libraryRepository.downloads.collectAsState(initial = emptyList())
    val stats by data.libraryRepository.listeningStats.collectAsState(initial = ListeningStats())
    val spotifySync by data.spotifySyncManager.state.collectAsState()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: SurfDestination.HOME.route

    var isNowPlayingOpen by rememberSaveable { mutableStateOf(false) }
    var activeDetail by remember { mutableStateOf<DetailPayload?>(null) }
    var activeDetailId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = isNowPlayingOpen) {
        isNowPlayingOpen = false
    }

    val navigateTo: (SurfDestination) -> Unit = remember(navController, currentRoute) {
        { dest ->
            if (currentRoute != dest.route) {
                navController.navigate(dest.route) {
                    popUpTo(SurfDestination.HOME.route) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }

    val openDetail: (DetailPayload) -> Unit = remember(navController) {
        { payload ->
            activeDetail = payload
            activeDetailId = payload.id
            navController.navigate(SurfDestination.DETAIL.route) {
                launchSingleTop = true
            }
        }
    }

    val shareText: (String) -> Unit = remember(context) {
        { text ->
            runCatching {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                context.startActivity(Intent.createChooser(intent, "Share"))
            }
        }
    }

    LaunchedEffect(pendingDeepLink) {
        val uri = pendingDeepLink ?: return@LaunchedEffect
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        when {
            uri.scheme == "surf" && host == "search" -> navigateTo(SurfDestination.SEARCH)
            uri.scheme == "surf" && host == "library" -> navigateTo(SurfDestination.LIBRARY)
            uri.scheme == "surf" && host == "settings" -> navigateTo(SurfDestination.SETTINGS)
            uri.scheme == "surf" && host == "player" -> isNowPlayingOpen = true
            host.contains("youtu.be") || host.contains("youtube.com") || path.contains("watch") -> {
                isNowPlayingOpen = true
            }
            else -> navigateTo(SurfDestination.HOME)
        }
        onConsumeDeepLink()
    }

    val toggleLike: (Track) -> Unit = remember(scope, data) {
        { track ->
            scope.launch(Dispatchers.IO) {
                data.libraryRepository.toggleLike(track)
            }
        }
    }

    val updateSettings: ((AppSettings) -> AppSettings) -> Unit = remember(scope, data) {
        { transform ->
            scope.launch(Dispatchers.IO) {
                data.settingsRepository.update(transform)
            }
        }
    }

    SurfTheme(
        settings = settings,
        currentTrack = playbackState.currentTrack
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val navBarInset = WindowInsets.navigationBars
                .asPaddingValues()
                .calculateBottomPadding()
            val bottomContentPadding = PaddingValues(bottom = (if (useRail) 104.dp else 178.dp) + navBarInset)

            MeshGradientBackground(intensity = 0.45f)

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    SurfNavigationRail(
                        currentRoute = currentRoute,
                        onNavigate = navigateTo
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = SurfDestination.HOME.route,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(SurfDestination.HOME.route) {
                            HomeScreen(
                                sections = data.initialHomeSections,
                                moods = data.defaultMoods,
                                playbackState = playbackState,
                                onPlayTrack = { track, q -> player.playTrack(track, q) },
                                onToggleLike = toggleLike,
                                onOpenDownloads = { navigateTo(SurfDestination.DOWNLOADS) },
                                onOpenStats = { navigateTo(SurfDestination.STATS) },
                                onOpenSettings = { navigateTo(SurfDestination.SETTINGS) },
                                onOpenSearch = { navigateTo(SurfDestination.SEARCH) },
                                onOpenDetail = openDetail,
                                libraryPlaylists = playlists,
                                onLoadLiveHome = {
                                    data.innerTubeClient.getHomeFeed().getOrDefault(emptyList())
                                },
                                bottomPadding = bottomContentPadding
                            )
                        }
                        composable(SurfDestination.EXPLORE.route) {
                            ExploreScreen(
                                tracks = allTracks.ifEmpty { data.demoTracks },
                                playbackState = playbackState,
                                onPlayTrack = { track, q -> player.playTrack(track, q) },
                                onToggleLike = toggleLike,
                                onOpenDetail = openDetail,
                                bottomPadding = bottomContentPadding
                            )
                        }
                        composable(SurfDestination.DETAIL.route) {
                            val detail = activeDetail ?: remember(activeDetailId, playlists, allTracks) {
                                val key = activeDetailId ?: return@remember null
                                when {
                                    key.startsWith("playlist_") -> {
                                        val plId = key.removePrefix("playlist_")
                                        playlists.firstOrNull { it.id == plId }?.let { DetailPayload.PlaylistDetail(it) }
                                    }
                                    key.startsWith("album_") -> {
                                        val albId = key.removePrefix("album_")
                                        val matching = allTracks.filter { (it.albumId ?: "alb_${it.id}") == albId }
                                        matching.firstOrNull()?.let { lead ->
                                            DetailPayload.AlbumDetail(
                                                com.surf.music.core.model.Album(
                                                    id = albId,
                                                    title = lead.album ?: lead.title,
                                                    artist = lead.artist,
                                                    artistId = lead.artistId,
                                                    artworkUrl = lead.artworkUrl,
                                                    year = lead.year,
                                                    trackCount = matching.size,
                                                    totalDurationMs = matching.sumOf { it.durationMs },
                                                    tracks = matching
                                                )
                                            )
                                        }
                                    }
                                    key.startsWith("artist_") -> {
                                        val artId = key.removePrefix("artist_")
                                        val matching = allTracks.filter { (it.artistId ?: "art_${it.id}") == artId }
                                        matching.firstOrNull()?.let { lead ->
                                            DetailPayload.ArtistDetail(
                                                com.surf.music.core.model.Artist(
                                                    id = artId,
                                                    name = lead.artist,
                                                    imageUrl = lead.artworkUrl,
                                                    topTracks = matching
                                                )
                                            )
                                        }
                                    }
                                    else -> null
                                }
                            }
                            if (detail != null) {
                                DetailScreen(
                                    payload = detail,
                                    relatedTracks = allTracks.ifEmpty { data.demoTracks },
                                    playbackState = playbackState,
                                    onBack = { navController.popBackStack() },
                                    onPlayTrack = { track, q -> player.playTrack(track, q) },
                                    onToggleLike = toggleLike,
                                    onDownloadAll = { tracksToDownload ->
                                        tracksToDownload.forEach { t ->
                                            data.downloadManager.startDownload(t, DownloadType.AUDIO)
                                        }
                                    },
                                    onShare = shareText,
                                    bottomPadding = bottomContentPadding
                                )
                            } else {
                                HomeScreen(
                                    sections = data.initialHomeSections,
                                    moods = data.defaultMoods,
                                    playbackState = playbackState,
                                    onPlayTrack = { track, q -> player.playTrack(track, q) },
                                    onToggleLike = toggleLike,
                                    onOpenDownloads = { navigateTo(SurfDestination.DOWNLOADS) },
                                    onOpenStats = { navigateTo(SurfDestination.STATS) },
                                    onOpenSettings = { navigateTo(SurfDestination.SETTINGS) },
                                    onOpenSearch = { navigateTo(SurfDestination.SEARCH) },
                                    onOpenDetail = openDetail,
                                    libraryPlaylists = playlists,
                                    bottomPadding = bottomContentPadding
                                )
                            }
                        }
                        composable(SurfDestination.SEARCH.route) {
                            SearchScreen(
                                allTracks = allTracks.ifEmpty { data.demoTracks },
                                playbackState = playbackState,
                                onPlayTrack = { track, q -> player.playTrack(track, q) },
                                onToggleLike = toggleLike,
                                bottomPadding = bottomContentPadding
                            )
                        }
                        composable(SurfDestination.LIBRARY.route) {
                            LibraryScreen(
                                allTracks = allTracks.ifEmpty { data.demoTracks },
                                likedTracks = likedTracks,
                                playlists = playlists,
                                spotifySyncState = spotifySync,
                                playbackState = playbackState,
                                onPlayTrack = { track, q -> player.playTrack(track, q) },
                                onToggleLike = toggleLike,
                                onCreatePlaylist = { name ->
                                    scope.launch(Dispatchers.IO) {
                                        data.libraryRepository.createPlaylist(name)
                                    }
                                },
                                onScanLocalHiRes = {
                                    scope.launch(Dispatchers.IO) {
                                        val scanned = data.localHiResScanner.scan()
                                        if (scanned.isNotEmpty()) {
                                            data.libraryRepository.upsertTracks(scanned)
                                        }
                                    }
                                },
                                bottomPadding = bottomContentPadding
                            )
                        }
                        composable(SurfDestination.AUDIO_LAB.route) {
                            AudioLabScreen(
                                equalizerState = equalizerState,
                                usbDacState = usbDacState,
                                fidelityScore = playbackState.audioFidelity,
                                settings = settings,
                                onToggleEq = player::setEqEnabled,
                                onSelectPreset = player::selectEqPreset,
                                onBandChange = player::setEqBand,
                                onToggleBitPerfect = player::setBitPerfectEnabled,
                                onUpdateSettings = updateSettings,
                                bottomPadding = bottomContentPadding
                            )
                        }
                        composable(SurfDestination.DOWNLOADS.route) {
                            DownloadsScreen(
                                downloads = downloads,
                                cacheSizeMb = settings.cacheSizeMb,
                                onPauseDownload = { item -> data.downloadManager.pauseDownload(item) },
                                onRetryDownload = { item ->
                                    data.downloadManager.startDownload(item.track, item.type, item.videoQuality)
                                },
                                onCancelDownload = { item -> data.downloadManager.cancelAndDelete(item) },
                                onDeleteDownload = { item -> data.downloadManager.cancelAndDelete(item) },
                                bottomPadding = bottomContentPadding
                            )
                        }
                        composable(SurfDestination.STATS.route) {
                            StatsScreen(
                                stats = stats,
                                bottomPadding = bottomContentPadding
                            )
                        }
                        composable(SurfDestination.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                onUpdateSettings = updateSettings,
                                bottomPadding = bottomContentPadding
                            )
                        }
                    }

                    // Persistent Floating Mini-Player with smooth reveal/hide
                    androidx.compose.animation.AnimatedVisibility(
                        visible = playbackState.currentTrack != null && !isNowPlayingOpen,
                        enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 320f)) { it / 2 } + fadeIn(),
                        exit = slideOutVertically(spring(dampingRatio = 0.9f, stiffness = 380f)) { it / 2 } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .widthIn(max = 560.dp)
                            .padding(bottom = if (useRail) 18.dp else 94.dp)
                    ) {
                        FloatingMiniPlayer(
                            playbackState = playbackState,
                            onExpand = { isNowPlayingOpen = true },
                            onTogglePlayPause = player::togglePlayPause,
                            onSkipNext = player::skipNext,
                            onSkipPrevious = player::skipPrevious
                        )
                    }

                    // Adaptive Floating Bottom Bar (compact phone only)
                    if (!useRail && !isNowPlayingOpen) {
                        FloatingLiquidBottomBar(
                            currentRoute = currentRoute,
                            onNavigate = navigateTo,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }

            // Full-Screen Now Playing Suite overlay with critically-damped PlayerSheetMotion spring
            androidx.compose.animation.AnimatedVisibility(
                visible = isNowPlayingOpen && playbackState.currentTrack != null,
                enter = slideInVertically(spring(dampingRatio = 1.0f, stiffness = 195f)) { it } + fadeIn(),
                exit = slideOutVertically(spring(dampingRatio = 1.0f, stiffness = 240f)) { it } + fadeOut()
            ) {
                NowPlayingSheet(
                    playbackState = playbackState,
                    lyrics = lyrics,
                    sponsorSegments = sponsorSegments,
                    voteInfo = voteInfo,
                    visualizerBands = visualizerBands,
                    settings = settings,
                    outputDevices = outputDevices,
                    usbDacState = usbDacState,
                    onDismiss = { isNowPlayingOpen = false },
                    onTogglePlayPause = player::togglePlayPause,
                    onSkipNext = player::skipNext,
                    onSkipPrevious = player::skipPrevious,
                    onSeekTo = player::seekTo,
                    onToggleShuffle = player::toggleShuffle,
                    onCycleRepeat = player::cycleRepeatMode,
                    onToggleLike = player::toggleLikeCurrent,
                    onSelectSkin = { skin -> updateSettings { it.copy(skinType = skin) } },
                    onSelectLyricsStyle = { ls -> updateSettings { it.copy(lyricsStyle = ls) } },
                    onToggleTranslation = { updateSettings { it.copy(showTranslations = !it.showTranslations) } },
                    onRefreshLyrics = { player.refreshLyrics(force = true) },
                    onToggleVideoMode = player::toggleVideoMode,
                    onSelectVideoQuality = player::setVideoQuality,
                    onSpeedChange = player::setPlaybackSpeed,
                    onPitchChange = player::setPlaybackPitch,
                    onSetSleepMinutes = player::setSleepTimerMinutes,
                    onSetSleepEndOfTrack = player::setSleepTimerEndOfTrack,
                    onCancelSleep = player::cancelSleepTimer,
                    onToggleBitPerfect = player::setBitPerfectEnabled,
                    onPlayQueueTrack = { track -> player.playTrack(track) },
                    onRemoveFromQueue = player::removeFromQueue,
                    activePlayer = player.activePlayer,
                    onDownload = {
                        playbackState.currentTrack?.let { t ->
                            data.downloadManager.startDownload(t, DownloadType.AUDIO)
                        }
                    },
                    onStartRadio = {
                        playbackState.currentTrack?.let { t -> player.startRadio(t) }
                    }
                )
            }
        }
    }
}
