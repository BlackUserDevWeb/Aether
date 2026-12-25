package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AetherApplication
import com.example.core.model.Album
import com.example.core.model.Artist
import com.example.core.model.FolderGroup
import com.example.core.model.LibrarySortOption
import com.example.core.model.ListenHistoryItem
import com.example.core.model.Playlist
import com.example.core.model.StatsPeriod
import com.example.core.model.TopAlbumStat
import com.example.core.model.TopArtistStat
import com.example.core.model.TopTrackStat
import com.example.core.model.Track
import com.example.core.model.TrackMetadataEdit
import com.example.data.artwork.ArtworkLookupResult
import com.example.data.lyrics.LyricsSyncState
import com.example.data.metadata.AudioMetadataWriter
import com.example.data.preferences.AccentPreset
import com.example.data.preferences.GlassIntensity
import com.example.data.preferences.UserPreferences
import com.example.player.PlaybackUiState
import com.example.worker.LibraryEnrichmentWorker
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AetherViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as AetherApplication).container
    private val libraryRepo = container.libraryRepository
    private val statsRepo = container.statsRepository
    private val lyricsRepo = container.lyricsRepository
    private val artworkRepo = container.artworkRepository
    private val prefsRepo = container.preferencesRepository
    private val scanner = container.mediaStoreScanner
    val playbackController = container.playbackController

    val playbackState: StateFlow<PlaybackUiState> = playbackController.state

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences()
    )

    val hasCompletedOnboarding: StateFlow<Boolean?> = prefsRepo.preferencesFlow
        .map<UserPreferences, Boolean?> { it.hasCompletedOnboarding }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(LibrarySortOption.DATE_ADDED)
    val sortOption: StateFlow<LibrarySortOption> = _sortOption.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val allTracks: StateFlow<List<Track>> = combine(
        libraryRepo.allTracks,
        _sortOption
    ) { tracks, sort ->
        when (sort) {
            LibrarySortOption.TITLE -> tracks.sortedBy { it.title.lowercase() }
            LibrarySortOption.ARTIST -> tracks.sortedBy { it.artist.lowercase() }
            LibrarySortOption.DATE_ADDED -> tracks.sortedByDescending { it.dateAddedSec }
            LibrarySortOption.DURATION -> tracks.sortedByDescending { it.durationMs }
            LibrarySortOption.PLAY_COUNT -> tracks.sortedByDescending { it.playCount }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<Track>> = libraryRepo.favorites.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val recentlyPlayed: StateFlow<List<Track>> = libraryRepo.recentlyPlayed.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val mostPlayed: StateFlow<List<Track>> = libraryRepo.mostPlayed.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val albums: StateFlow<List<Album>> = libraryRepo.albums.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val artists: StateFlow<List<Artist>> = libraryRepo.artists.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val folders: StateFlow<List<FolderGroup>> = libraryRepo.folders.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val playlists: StateFlow<List<Playlist>> = libraryRepo.playlists.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    private val _lyricsState = MutableStateFlow<LyricsSyncState>(LyricsSyncState.Idle)
    val lyricsState: StateFlow<LyricsSyncState> = _lyricsState.asStateFlow()

    private val _statsPeriod = MutableStateFlow(StatsPeriod.THIRTY_DAYS)
    val statsPeriod: StateFlow<StatsPeriod> = _statsPeriod.asStateFlow()

    val totalListenMs: StateFlow<Long> = _statsPeriod.flatMapLatest { period ->
        statsRepo.observeTotalListenMs(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val totalPlays: StateFlow<Int> = _statsPeriod.flatMapLatest { period ->
        statsRepo.observeTotalPlays(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val topTracks: StateFlow<List<TopTrackStat>> = _statsPeriod.flatMapLatest { period ->
        statsRepo.observeTopTracks(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topArtists: StateFlow<List<TopArtistStat>> = _statsPeriod.flatMapLatest { period ->
        statsRepo.observeTopArtists(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val topAlbums: StateFlow<List<TopAlbumStat>> = _statsPeriod.flatMapLatest { period ->
        statsRepo.observeTopAlbums(period)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentHistory: StateFlow<List<ListenHistoryItem>> = statsRepo.observeRecentHistory(40)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cachedLyricsCount: StateFlow<Int> = lyricsRepo.observeCachedLyricsCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _artworkCacheSizeBytes = MutableStateFlow(0L)
    val artworkCacheSizeBytes: StateFlow<Long> = _artworkCacheSizeBytes.asStateFlow()

    val providerStatuses: List<Pair<String, Boolean>> = lyricsRepo.getProviderStatuses()

    private val attemptedAutoArtworkKeys = mutableSetOf<String>()

    init {
        refreshCacheMetrics()
        observeCurrentTrackForEnrichment()
        observeMissingArtworkInLibrary()
        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.librarySortOption }
                .distinctUntilChanged()
                .collect { _sortOption.value = it }
        }
    }

    private fun observeCurrentTrackForEnrichment() {
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { track ->
                    if (track != null) {
                        loadLyricsForTrack(track, forceRefresh = false)
                        val prefs = prefsRepo.getSnapshot()
                        if (prefs.autoFetchArtwork &&
                            track.artworkPath.isNullOrBlank() &&
                            track.artworkSource != com.example.core.model.ArtworkSource.CUSTOM
                        ) {
                            val res = artworkRepo.fetchMissingArtworkIfNeeded(track)
                            if (res is ArtworkLookupResult.Success) {
                                playbackController.refreshDynamicColors()
                                refreshCacheMetrics()
                            }
                        }
                    } else {
                        _lyricsState.value = LyricsSyncState.Idle
                    }
                }
        }
    }

    private fun observeMissingArtworkInLibrary() {
        viewModelScope.launch {
            combine(
                libraryRepo.allTracks,
                preferences.map { it.autoFetchArtwork }.distinctUntilChanged()
            ) { tracks, autoFetch -> tracks to autoFetch }
                .collect { (tracks, autoFetch) ->
                    if (!autoFetch) return@collect
                    val missing = tracks
                        .filter { track ->
                            track.artworkPath.isNullOrBlank() &&
                                track.artworkSource != com.example.core.model.ArtworkSource.CUSTOM &&
                                track.artworkSource != com.example.core.model.ArtworkSource.EMBEDDED
                        }
                        .distinctBy { track ->
                            if (track.albumId > 0L && !track.album.equals("Album inconnu", ignoreCase = true)) {
                                "album_${track.albumId}"
                            } else {
                                "track_${track.id}"
                            }
                        }
                        .filter { track ->
                            val key = if (track.albumId > 0L && !track.album.equals("Album inconnu", ignoreCase = true)) {
                                "album_${track.albumId}"
                            } else {
                                "track_${track.id}"
                            }
                            attemptedAutoArtworkKeys.add(key)
                        }
                        .take(16)

                    for (track in missing) {
                        val res = artworkRepo.fetchMissingArtworkIfNeeded(track)
                        if (res is ArtworkLookupResult.Success) {
                            if (playbackState.value.currentTrack?.albumId == track.albumId ||
                                playbackState.value.currentTrack?.id == track.id
                            ) {
                                playbackController.refreshDynamicColors()
                            }
                            refreshCacheMetrics()
                        }
                    }
                }
        }
    }

    fun scanLibrary() {
        if (_isScanning.value) return
        viewModelScope.launch {
            _isScanning.value = true
            try {
                val result = scanner.scanLibrary()
                prefsRepo.setLastScanTimestamp(System.currentTimeMillis())
                if (prefsRepo.getSnapshot().autoFetchArtwork) {
                    LibraryEnrichmentWorker.enqueueImmediateEnrichment(getApplication())
                }
                refreshCacheMetrics()
            } catch (e: Exception) {
            } finally {
                _isScanning.value = false
            }
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            prefsRepo.setOnboardingCompleted(true)
        }
    }

    fun applyCustomArtwork(track: Track, imageUri: Uri) {
        viewModelScope.launch {
            artworkRepo.saveCustomArtwork(track.id, imageUri)
                .onSuccess {
                    if (playbackState.value.currentTrack?.id == track.id) {
                        playbackController.refreshDynamicColors()
                    }
                    refreshCacheMetrics()
                    _statusMessage.value = "Pochette personnalisée appliquée"
                }
                .onFailure { err ->
                    _statusMessage.value = "Impossible d'appliquer l'image : ${err.message ?: "erreur"}"
                }
        }
    }

    fun removeCustomArtwork(track: Track) {
        viewModelScope.launch {
            artworkRepo.removeCustomArtwork(track.id)
                .onSuccess { restoredSource ->
                    if (playbackState.value.currentTrack?.id == track.id) {
                        playbackController.refreshDynamicColors()
                    }
                    refreshCacheMetrics()
                    _statusMessage.value = if (restoredSource == com.example.core.model.ArtworkSource.EMBEDDED) {
                        "Pochette personnalisée supprimée (pochette d'origine restaurée)"
                    } else {
                        "Pochette personnalisée supprimée"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = "Impossible de supprimer la pochette : ${err.message ?: "erreur"}"
                }
        }
    }

    fun loadLyricsForTrack(track: Track, forceRefresh: Boolean) {
        viewModelScope.launch {
            _lyricsState.value = LyricsSyncState.Loading
            val prefs = prefsRepo.getSnapshot()
            _lyricsState.value = lyricsRepo.getOrFetchLyrics(
                track = track,
                preferLocalLrc = prefs.preferLocalLrc,
                autoFetchRemote = prefs.autoFetchLyrics,
                forceRefresh = forceRefresh
            )
        }
    }

    fun refreshCurrentLyrics() {
        val track = playbackState.value.currentTrack ?: return
        loadLyricsForTrack(track, forceRefresh = true)
    }

    fun adjustLyricsOffset(deltaMs: Long, reset: Boolean = false) {
        val track = playbackState.value.currentTrack ?: return
        val currentOffset = (lyricsState.value as? LyricsSyncState.Available)?.content?.offsetMs
            ?: track.customLyricsOffsetMs
        val newOffset = if (reset) 0L else (currentOffset + deltaMs).coerceIn(-15_000L, 15_000L)
        viewModelScope.launch {
            lyricsRepo.updateManualOffset(track.id, newOffset)
            val currentState = _lyricsState.value
            if (currentState is LyricsSyncState.Available) {
                _lyricsState.value = LyricsSyncState.Available(
                    currentState.content.copy(offsetMs = newOffset)
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateSortOption(option: LibrarySortOption) {
        _sortOption.value = option
        viewModelScope.launch { prefsRepo.setLibrarySortOption(option) }
    }

    fun updateStatsPeriod(period: StatsPeriod) {
        _statsPeriod.value = period
    }

    fun saveTrackMetadata(track: Track, metadata: TrackMetadataEdit) {
        viewModelScope.launch {
            AudioMetadataWriter.update(getApplication<Application>(), track, metadata)
                .onSuccess {
                    libraryRepo.updateTrackMetadata(
                        trackId = track.id,
                        title = metadata.title.trim().ifBlank { track.title },
                        artist = metadata.artist.trim().ifBlank { track.artist },
                        album = metadata.album.trim().ifBlank { track.album },
                        year = metadata.year.toIntOrNull() ?: track.year,
                        trackNumber = metadata.trackNumber.toIntOrNull() ?: track.trackNumber
                    )
                    if (playbackState.value.currentTrack?.id == track.id) {
                        playbackController.refreshDynamicColors()
                    }
                    scanLibrary()
                    _statusMessage.value = "Métadonnées du fichier audio mises à jour"
                }
                .onFailure { error ->
                    _statusMessage.value = "Échec de l'édition des métadonnées : ${error.message ?: "format non pris en charge"}"
                }
        }
    }

    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            libraryRepo.toggleFavorite(track.id, !track.isFavorite)
        }
    }

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        libraryRepo.observePlaylistTracks(playlistId)

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepo.createPlaylist(name)
            _statusMessage.value = "Playlist « ${name.trim()} » créée"
        }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepo.renamePlaylist(playlistId, name)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            libraryRepo.deletePlaylist(playlistId)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            libraryRepo.addTrackToPlaylist(playlistId, track.id)
            _statusMessage.value = "Ajouté à la playlist"
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        viewModelScope.launch {
            libraryRepo.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun setAccentPreset(preset: AccentPreset) {
        viewModelScope.launch { prefsRepo.setAccentPreset(preset) }
    }

    fun setGlassIntensity(intensity: GlassIntensity) {
        viewModelScope.launch { prefsRepo.setGlassIntensity(intensity) }
    }

    fun setAutoFetchArtwork(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoFetchArtwork(enabled) }
    }

    fun setAutoFetchLyrics(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoFetchLyrics(enabled) }
    }

    fun setPreferLocalLrc(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPreferLocalLrc(enabled) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setGaplessPlayback(enabled) }
    }

    fun setCrossfadeMs(ms: Int) {
        viewModelScope.launch { prefsRepo.setCrossfadeMs(ms) }
    }

    fun setSkipSilence(enabled: Boolean) {
        playbackController.setSkipSilence(enabled)
    }

    fun clearRemoteArtworkCache() {
        viewModelScope.launch {
            artworkRepo.clearRemoteArtworkCache()
            refreshCacheMetrics()
            _statusMessage.value = "Cache des pochettes distantes vidé"
        }
    }

    fun clearLyricsCache() {
        viewModelScope.launch {
            lyricsRepo.clearAllCachedLyrics()
            _lyricsState.value = LyricsSyncState.Idle
            _statusMessage.value = "Cache des paroles vidé"
        }
    }

    fun refreshCacheMetrics() {
        _artworkCacheSizeBytes.value = artworkRepo.getCacheSizeBytes()
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun getArtworkModel(track: Track): Any {
        return track.artworkPath?.takeIf { java.io.File(it).exists() }
            ?: track.artworkUri?.let { Uri.parse(it) }
            ?: com.example.R.drawable.img_default_cover
    }
}
