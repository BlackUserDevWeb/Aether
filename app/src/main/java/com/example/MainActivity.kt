package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.model.Track
import com.example.core.model.TrackMetadataEdit
import com.example.data.preferences.AccentPreset
import com.example.data.preferences.GlassIntensity
import com.example.player.PlaybackUiState
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.AetherArtworkImage
import com.example.ui.components.AetherTopNavigationHeader
import com.example.ui.components.AmbientBackdrop
import com.example.ui.components.CoverArtEditorSheet
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryDrillDown
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LyricsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShareScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.AetherTheme
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText
import com.example.ui.theme.SubtleViolet
import com.example.ui.viewmodel.AetherViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Accueil", Icons.Rounded.Home),
    LIBRARY("Bibliothèque", Icons.Rounded.LibraryMusic),
    SETTINGS("Paramètres", Icons.Rounded.Settings)
}

sealed interface OverlayDestination {
    data object None : OverlayDestination
    data object Player : OverlayDestination
    data object Lyrics : OverlayDestination
    data object Stats : OverlayDestination
    data class Share(val quote: String? = null) : OverlayDestination
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AetherViewModel = viewModel()
            AetherRootApp(viewModel)
        }
    }
}

@Composable
fun AetherRootApp(viewModel: AetherViewModel) {
    val context = LocalContext.current
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(2500)
        showLaunchSplash = false
    }
    val onboardingDone by viewModel.hasCompletedOnboarding.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val sortOption by viewModel.sortOption.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val statsPeriod by viewModel.statsPeriod.collectAsStateWithLifecycle()
    val totalListenMs by viewModel.totalListenMs.collectAsStateWithLifecycle()
    val totalPlays by viewModel.totalPlays.collectAsStateWithLifecycle()
    val topTracks by viewModel.topTracks.collectAsStateWithLifecycle()
    val topArtists by viewModel.topArtists.collectAsStateWithLifecycle()
    val topAlbums by viewModel.topAlbums.collectAsStateWithLifecycle()
    val recentHistory by viewModel.recentHistory.collectAsStateWithLifecycle()
    val artworkCacheSize by viewModel.artworkCacheSizeBytes.collectAsStateWithLifecycle()
    val cachedLyricsCount by viewModel.cachedLyricsCount.collectAsStateWithLifecycle()

    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = granted
        if (granted) {
            viewModel.scanLibrary()
        }
    }

    val requestPermissions = {
        val perms = buildList {
            add(audioPermission)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    LaunchedEffect(onboardingDone) {
        if (onboardingDone == true) {
            if (hasAudioPermission) {
                viewModel.scanLibrary()
            } else {
                requestPermissions()
            }
        }
    }

    val primaryAccent = when (preferences.accentPreset) {
        AccentPreset.DYNAMIC_COVER -> playbackState.dynamicColors.accent
        AccentPreset.ELECTRIC_CYAN -> ElectricCyan
        AccentPreset.GLACIER_BLUE -> GlacierBlue
        AccentPreset.SUBTLE_VIOLET -> SubtleViolet
    }

    var selectedTab by remember { mutableStateOf(MainTab.HOME) }
    var previousTab by remember { mutableStateOf(MainTab.HOME) }
    var librarySubTab by remember { mutableIntStateOf(0) }
    var libraryDrillDown by remember { mutableStateOf<LibraryDrillDown>(LibraryDrillDown.None) }
    var overlay by remember { mutableStateOf<OverlayDestination>(OverlayDestination.None) }
    var trackForPlaylistDialog by remember { mutableStateOf<Track?>(null) }
    var trackForArtworkEditor by remember { mutableStateOf<Track?>(null) }
    var pendingMetadataEdit by remember { mutableStateOf<Pair<Track, TrackMetadataEdit>?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val deleteTrackLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.scanLibrary()
        }
    }
    val metadataWriteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingMetadataEdit
        pendingMetadataEdit = null
        if (result.resultCode == android.app.Activity.RESULT_OK && pending != null) {
            viewModel.saveTrackMetadata(pending.first, pending.second)
        }
    }
    val requestMetadataEdit: (Track, TrackMetadataEdit) -> Unit = { track, metadata ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingMetadataEdit = track to metadata
            val request = android.provider.MediaStore.createWriteRequest(
                context.contentResolver,
                listOf(android.net.Uri.parse(track.contentUri))
            )
            metadataWriteLauncher.launch(
                androidx.activity.result.IntentSenderRequest.Builder(request.intentSender).build()
            )
        } else {
            viewModel.saveTrackMetadata(track, metadata)
        }
    }

    val requestDeleteTrack: (Track) -> Unit = { track ->
        val trackUri = android.net.Uri.parse(track.contentUri)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val request = android.provider.MediaStore.createDeleteRequest(
                context.contentResolver,
                listOf(trackUri)
            )
            deleteTrackLauncher.launch(
                androidx.activity.result.IntentSenderRequest.Builder(request.intentSender).build()
            )
        } else {
            try {
                val deleted = context.contentResolver.delete(trackUri, null, null)
                if (deleted > 0) viewModel.scanLibrary()
            } catch (recoverable: android.app.RecoverableSecurityException) {
                deleteTrackLauncher.launch(
                    androidx.activity.result.IntentSenderRequest.Builder(
                        recoverable.userAction.actionIntent.intentSender
                    ).build()
                )
            } catch (error: Exception) {
                uiScope.launch {
                    snackbarHostState.showSnackbar("Suppression impossible : ${error.message ?: "erreur"}")
                }
            }
        }
    }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    AetherTheme(
        primaryAccent = primaryAccent,
        secondaryAccent = GlacierBlue,
        tertiaryAccent = SubtleViolet
    ) {
        if (showLaunchSplash || (isScanning && allTracks.isEmpty())) {
            LaunchSplashScreen()
        } else when (onboardingDone) {
            null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBlack)
                )
            }

            false -> {
                OnboardingScreen(
                    onFinishOnboarding = viewModel::completeOnboarding
                )
            }

            true -> {
                BackHandler(
                    enabled = selectedTab != MainTab.HOME &&
                        overlay == OverlayDestination.None &&
                        libraryDrillDown == LibraryDrillDown.None
                ) {
                    selectedTab = MainTab.HOME
                }

                Scaffold(
                    containerColor = ObsidianBlack,
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.navigationBarsPadding()
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = innerPadding.calculateTopPadding())
                    ) {
                        AmbientBackdrop(
                            dominantColor = playbackState.dynamicColors.dominant,
                            accentColor = primaryAccent,
                            secondaryColor = playbackState.dynamicColors.secondary,
                            artworkPath = playbackState.currentTrack?.artworkPath,
                            artworkBlurAlpha = 0.22f
                        )

                        Column(modifier = Modifier.fillMaxSize()) {
                            val showTopHeader = selectedTab != MainTab.HOME && !(selectedTab == MainTab.LIBRARY && libraryDrillDown != LibraryDrillDown.None)
                            AnimatedVisibility(
                                visible = showTopHeader,
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(150))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AetherTopNavigationHeader(
                                        selectedTab = selectedTab,
                                        isStatsOpen = overlay is OverlayDestination.Stats,
                                        glassIntensity = preferences.glassIntensity,
                                        onSelectTab = { tab ->
                                            if (tab == MainTab.SETTINGS && selectedTab != MainTab.SETTINGS) previousTab = selectedTab
                                            selectedTab = tab
                                            overlay = OverlayDestination.None
                                        },
                                        onOpenStats = { overlay = OverlayDestination.Stats },
                                        modifier = Modifier.widthIn(max = 760.dp)
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                val bottomContentPadding = if (playbackState.currentTrack != null) {
                                    108.dp
                                } else {
                                    28.dp
                                }

                                AnimatedContent(
                                    targetState = selectedTab,
                                    transitionSpec = {
                                        fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                                    },
                                    label = "main_tab_transition"
                                ) { tab ->
                                    when (tab) {
                                        MainTab.HOME -> HomeScreen(
                                            hasAudioPermission = hasAudioPermission,
                                            onRequestAudioPermission = requestPermissions,
                                            allTracks = allTracks,
                                            recentlyPlayed = recentlyPlayed,
                                            mostPlayed = mostPlayed,
                                            playlists = playlists,
                                            albums = albums,
                                            artists = artists,
                                            favorites = favorites,
                                            folders = folders,
                                            selectedCategory = librarySubTab,
                                            drillDown = libraryDrillDown,
                                            onDrillDownChange = { libraryDrillDown = it },
                                            observePlaylistTracks = viewModel::observePlaylistTracks,
                                            searchQuery = searchQuery,
                                            isScanning = isScanning,
                                            currentTrackId = playbackState.currentTrack?.id,
                                            isPlaying = playbackState.isPlaying,
                                            glassIntensity = preferences.glassIntensity,
                                            sortOption = sortOption,
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onSortOptionChange = viewModel::updateSortOption,
                                            onOpenSettings = {
                                                previousTab = selectedTab
                                                selectedTab = MainTab.SETTINGS
                                                overlay = OverlayDestination.None
                                            },
                                            onScanLibrary = viewModel::scanLibrary,
                                            onPlayTracks = { list, idx ->
                                                viewModel.playbackController.playTracks(list, idx)
                                            },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onPlayNext = viewModel.playbackController::playNext,
                                            onAddToQueue = viewModel.playbackController::addToQueue,
                                            onAddToPlaylistClick = { trackForPlaylistDialog = it },
                                            onEditArtwork = { trackForArtworkEditor = it },
                                            onDeleteTrack = requestDeleteTrack,
                                            onEditMetadata = requestMetadataEdit,
                                            onCreatePlaylist = viewModel::createPlaylist,
                                            onDeletePlaylist = viewModel::deletePlaylist,
                                            onRemoveFromPlaylist = viewModel::removeTrackFromPlaylist,
                                            onOpenPlaylist = { playlist ->
                                                librarySubTab = 3
                                                libraryDrillDown = LibraryDrillDown.PlaylistDetail(playlist)
                                            },
                                            onOpenStats = { overlay = OverlayDestination.Stats },
                                            onOpenLibraryTab = { idx ->
                                                librarySubTab = idx
                                                libraryDrillDown = LibraryDrillDown.None
                                            },
                                            bottomPadding = bottomContentPadding
                                        )

                                        MainTab.LIBRARY -> LibraryScreen(
                                            selectedTab = librarySubTab,
                                            onSelectTab = { librarySubTab = it },
                                            drillDown = libraryDrillDown,
                                            onDrillDownChange = { libraryDrillDown = it },
                                            allTracks = allTracks,
                                            favorites = favorites,
                                            albums = albums,
                                            artists = artists,
                                            playlists = playlists,
                                            folders = folders,
                                            sortOption = sortOption,
                                            isScanning = isScanning,
                                            currentTrackId = playbackState.currentTrack?.id,
                                            isPlaying = playbackState.isPlaying,
                                            glassIntensity = preferences.glassIntensity,
                                            observePlaylistTracks = viewModel::observePlaylistTracks,
                                            onSortOptionChange = viewModel::updateSortOption,
                                            onScanLibrary = viewModel::scanLibrary,
                                            onPlayTracks = { list, idx ->
                                                viewModel.playbackController.playTracks(list, idx)
                                            },
                                            onToggleFavorite = viewModel::toggleFavorite,
                                            onPlayNext = viewModel.playbackController::playNext,
                                            onAddToQueue = viewModel.playbackController::addToQueue,
                                            onAddToPlaylistClick = { trackForPlaylistDialog = it },
                                            onEditArtwork = { trackForArtworkEditor = it },
                                            onDeleteTrack = requestDeleteTrack,
                                            onEditMetadata = requestMetadataEdit,
                                            onCreatePlaylist = viewModel::createPlaylist,
                                            onDeletePlaylist = viewModel::deletePlaylist,
                                            onRemoveFromPlaylist = viewModel::removeTrackFromPlaylist,
                                            bottomPadding = bottomContentPadding
                                        )

                                        MainTab.SETTINGS -> SettingsScreen(
                                            preferences = preferences,
                                            equalizerState = playbackState.equalizerState,
                                            artworkCacheSizeBytes = artworkCacheSize,
                                            cachedLyricsCount = cachedLyricsCount,
                                            providerStatuses = viewModel.providerStatuses,
                                            onAccentPresetChange = viewModel::setAccentPreset,
                                            onGlassIntensityChange = viewModel::setGlassIntensity,
                                            onEqualizerEnabledChange = viewModel.playbackController::setEqualizerEnabled,
                                            onEqualizerBandChange = viewModel.playbackController::setEqualizerBand,
                                            onEqualizerPresetSelect = viewModel.playbackController::selectEqualizerPreset,
                                            onAutoFetchArtworkChange = viewModel::setAutoFetchArtwork,
                                            onAutoFetchLyricsChange = viewModel::setAutoFetchLyrics,
                                            onPreferLocalLrcChange = viewModel::setPreferLocalLrc,
                                            onGaplessChange = viewModel::setGaplessPlayback,
                                            onCrossfadeChange = viewModel::setCrossfadeMs,
                                            onSkipSilenceChange = viewModel::setSkipSilence,
                                            onClearArtworkCache = viewModel::clearRemoteArtworkCache,
                                            onClearLyricsCache = viewModel::clearLyricsCache,
                                            onRescanLibrary = viewModel::scanLibrary,
                                            onBack = { selectedTab = previousTab },
                                            bottomPadding = bottomContentPadding
                                        )
                                    }
                                }

                                // Sleek Floating Mini-Player (no bottom navigation bar)
                                val currentTrack = playbackState.currentTrack
                                if (currentTrack != null) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .navigationBarsPadding()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        PersistentMiniPlayer(
                                            track = currentTrack,
                                            playbackState = playbackState,
                                            glassIntensity = preferences.glassIntensity,
                                            onOpenPlayer = { overlay = OverlayDestination.Player },
                                            onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                                            onSkipNext = viewModel.playbackController::skipNext,
                                            modifier = Modifier.widthIn(max = 680.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Overlay Screens (Stats, Player, Lyrics, Share)
                        AnimatedVisibility(
                            visible = overlay is OverlayDestination.Stats,
                            enter = fadeIn() + slideInVertically { it / 6 },
                            exit = fadeOut() + slideOutVertically { it / 6 }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(ObsidianBlack.copy(alpha = 0.92f))
                            ) {
                                AmbientBackdrop(
                                    dominantColor = playbackState.dynamicColors.dominant,
                                    accentColor = primaryAccent,
                                    secondaryColor = playbackState.dynamicColors.secondary,
                                    artworkPath = playbackState.currentTrack?.artworkPath,
                                    artworkBlurAlpha = 0.22f
                                )
                                StatsScreen(
                                    period = statsPeriod,
                                    totalListenMs = totalListenMs,
                                    totalPlays = totalPlays,
                                    topTracks = topTracks,
                                    topArtists = topArtists,
                                    topAlbums = topAlbums,
                                    recentHistory = recentHistory,
                                    glassIntensity = preferences.glassIntensity,
                                    onPeriodChange = viewModel::updateStatsPeriod,
                                    onBack = { overlay = OverlayDestination.None }
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = overlay is OverlayDestination.Player,
                            enter = fadeIn() + slideInVertically { it / 3 },
                            exit = fadeOut() + slideOutVertically { it / 3 }
                        ) {
                            PlayerScreen(
                                playbackState = playbackState,
                                glassIntensity = preferences.glassIntensity,
                                onCollapse = { overlay = OverlayDestination.None },
                                onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                                onSeekTo = viewModel.playbackController::seekTo,
                                onSkipPrevious = viewModel.playbackController::skipPrevious,
                                onSkipNext = viewModel.playbackController::skipNext,
                                onToggleShuffle = viewModel.playbackController::toggleShuffle,
                                onCycleRepeat = viewModel.playbackController::cycleRepeatMode,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onOpenLyrics = { overlay = OverlayDestination.Lyrics },
                                onOpenShare = { overlay = OverlayDestination.Share(null) },
                                onEditArtwork = { trackForArtworkEditor = it },
                                onAddToPlaylist = { trackForPlaylistDialog = it },
                                onFindInLibrary = {
                                    overlay = OverlayDestination.None
                                    selectedTab = MainTab.LIBRARY
                                    librarySubTab = 0
                                    libraryDrillDown = LibraryDrillDown.None
                                },
                                onJumpToQueueIndex = viewModel.playbackController::playTrackAtQueueIndex,
                                onRemoveFromQueue = viewModel.playbackController::removeFromQueue
                            )
                        }

                        AnimatedVisibility(
                            visible = overlay is OverlayDestination.Lyrics,
                            enter = fadeIn() + slideInVertically { it / 4 },
                            exit = fadeOut() + slideOutVertically { it / 4 }
                        ) {
                            LyricsScreen(
                                playbackState = playbackState,
                                lyricsState = lyricsState,
                                glassIntensity = preferences.glassIntensity,
                                onBack = { overlay = OverlayDestination.Player },
                                onTogglePlayPause = viewModel.playbackController::togglePlayPause,
                                onSeekTo = viewModel.playbackController::seekTo,
                                onRefreshLyrics = viewModel::refreshCurrentLyrics,
                                onAdjustOffset = viewModel::adjustLyricsOffset,
                                onShareQuote = { quote -> overlay = OverlayDestination.Share(quote) }
                            )
                        }

                        AnimatedVisibility(
                            visible = overlay is OverlayDestination.Share,
                            enter = fadeIn() + slideInVertically { it / 4 },
                            exit = fadeOut() + slideOutVertically { it / 4 }
                        ) {
                            val shareOverlay = overlay as? OverlayDestination.Share
                            ShareScreen(
                                track = playbackState.currentTrack,
                                colors = playbackState.dynamicColors,
                                lyricsState = lyricsState,
                                initialQuote = shareOverlay?.quote,
                                glassIntensity = preferences.glassIntensity,
                                onShowMessage = { msg ->
                                    uiScope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                onBack = { overlay = OverlayDestination.Player }
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingTrack = trackForPlaylistDialog
    if (pendingTrack != null) {
        AddToPlaylistDialog(
            playlists = playlists,
            onDismiss = { trackForPlaylistDialog = null },
            onSelectPlaylist = { playlist ->
                viewModel.addTrackToPlaylist(playlist.id, pendingTrack)
            },
            onCreateNew = { newName ->
                viewModel.createPlaylist(newName)
            }
        )
    }

    val pendingArtworkTrack = trackForArtworkEditor
    if (pendingArtworkTrack != null) {
        val latestTrack = allTracks.firstOrNull { it.id == pendingArtworkTrack.id } ?: pendingArtworkTrack
        CoverArtEditorSheet(
            track = latestTrack,
            glassIntensity = preferences.glassIntensity,
            onDismiss = { trackForArtworkEditor = null },
            onApplyArtwork = viewModel::applyCustomArtwork,
            onRemoveCustomArtwork = viewModel::removeCustomArtwork
        )
    }
}

@Composable
private fun PersistentMiniPlayer(
    track: Track,
    playbackState: PlaybackUiState,
    glassIntensity: GlassIntensity,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current
    val progress = if (playbackState.durationMs > 0) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    LiquidGlassSurface(
        glassIntensity = glassIntensity,
        highlighted = true,
        shape = RoundedCornerShape(22.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .pointerInput(Unit) {
                var dragY = 0f
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        dragY += dragAmount
                        if (dragY < -60f) {
                            onOpenPlayer()
                            dragY = 0f
                        }
                    }
                )
            }
            .clickable(onClick = onOpenPlayer)
            .testTag("mini_player_bar")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AetherArtworkImage(
                    artworkPath = track.artworkPath,
                    artworkUri = track.artworkUri,
                    contentDescription = track.album,
                    modifier = Modifier.size(44.dp),
                    cornerRadius = 11.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = OffWhiteText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftGrayText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.isPlaying) "Pause" else "Lire",
                        tint = palette.primaryAccent
                    )
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Morceau suivant",
                        tint = OffWhiteText
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                color = palette.primaryAccent,
                trackColor = Color.White.copy(alpha = 0.08f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }
    }
}
