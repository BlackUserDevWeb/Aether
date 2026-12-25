package com.example.player

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.os.bundleOf
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.core.model.ExtractedColors
import com.example.core.model.RepeatModeOption
import com.example.core.model.Track
import com.example.data.artwork.ArtworkRepository
import com.example.data.artwork.ColorExtractor
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.MusicLibraryRepository
import com.example.player.PlaybackService.Companion.toMediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class EqualizerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bandLevelsMb: List<Int> = emptyList(),
    val centerFreqsMhz: List<Int> = emptyList(),
    val presets: List<String> = emptyList(),
    val selectedPresetIndex: Int = 0
)

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val currentQueueIndex: Int = -1,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val dynamicColors: ExtractedColors = ColorExtractor.DefaultColors,
    val equalizerState: EqualizerState = EqualizerState()
)

class PlaybackController(
    private val context: Context,
    private val libraryRepository: MusicLibraryRepository,
    private val artworkRepository: ArtworkRepository,
    private val preferencesRepository: UserPreferencesRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var trackObserverJob: Job? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val trackCache = mutableMapOf<Long, Track>()
    private var originalQueue: List<Track> = emptyList()
    private var manualShuffleEnabled: Boolean = false

    init {
        scope.launch {
            libraryRepository.allTracks.collect { list ->
                list.forEach { trackCache[it.id] = it }
                syncQueueFromController()
            }
        }
        connect()
    }

    fun connect() {
        if (mediaController != null) return
        scope.launch {
            runCatching {
                val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
                val controller = MediaController.Builder(context, token)
                    .setListener(controllerListener)
                    .buildAsync()
                    .await()
                mediaController = controller
                manualShuffleEnabled = preferencesRepository.getSnapshot().shuffleEnabled
                controller.addListener(playerListener)
                syncFullState()
                if (controller.mediaItemCount == 0) {
                    restoreLastSessionIfAvailable()
                }
                controller.sendCustomCommand(
                    SessionCommand(PlaybackService.CMD_REQUEST_EQ_STATE, Bundle.EMPTY),
                    Bundle.EMPTY
                )
            }
        }
    }

    private suspend fun restoreLastSessionIfAvailable() {
        val prefs = preferencesRepository.getSnapshot()
        if (prefs.lastQueueIds.isEmpty()) return
        val tracks = prefs.lastQueueIds.mapNotNull { id ->
            trackCache[id] ?: libraryRepository.getTrackById(id)
        }.filter { it.isAvailable }
        if (tracks.isEmpty()) return
        originalQueue = tracks.toList()
        val startIndex = tracks.indexOfFirst { it.id == prefs.lastTrackId }.coerceAtLeast(0)
        manualShuffleEnabled = prefs.shuffleEnabled
        val orderedTracks = if (manualShuffleEnabled) {
            tracks.take(startIndex + 1) + tracks.drop(startIndex + 1).shuffled()
        } else tracks
        val controller = mediaController ?: return
        controller.setMediaItems(orderedTracks.map { it.toMediaItem() }, startIndex, prefs.lastPositionMs)
        controller.prepare()
        syncFullState()
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val controller = mediaController ?: return
        tracks.forEach { trackCache[it.id] = it }
        originalQueue = tracks.toList()
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val orderedTracks = if (manualShuffleEnabled) {
            tracks.take(safeIndex + 1) + tracks.drop(safeIndex + 1).shuffled()
        } else tracks
        controller.setMediaItems(orderedTracks.map { it.toMediaItem() }, safeIndex, 0L)
        controller.prepare()
        controller.play()
        syncFullState()
    }

    fun playTrackAtQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.play()
        }
    }

    fun playNext(track: Track) {
        val controller = mediaController ?: return
        trackCache[track.id] = track
        if (controller.mediaItemCount == 0) {
            playTracks(listOf(track), 0)
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, track.toMediaItem())
        val currentId = controller.currentMediaItem?.mediaId?.toLongOrNull()
        val originalInsertIndex = originalQueue.indexOfFirst { it.id == currentId }
            .let { if (it >= 0) it + 1 else originalQueue.size }
        originalQueue = originalQueue.toMutableList().apply {
            add(originalInsertIndex.coerceIn(0, size), track)
        }
        syncQueueFromController()
    }

    fun addToQueue(track: Track) {
        val controller = mediaController ?: return
        trackCache[track.id] = track
        if (controller.mediaItemCount == 0) {
            playTracks(listOf(track), 0)
            return
        }
        controller.addMediaItem(track.toMediaItem())
        originalQueue = originalQueue + track
        syncQueueFromController()
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount && index != controller.currentMediaItemIndex) {
            val removedId = controller.getMediaItemAt(index).mediaId.toLongOrNull()
            controller.removeMediaItem(index)
            if (removedId != null) {
                val originalIndex = originalQueue.indexOfFirst { it.id == removedId }
                if (originalIndex >= 0) {
                    originalQueue = originalQueue.toMutableList().apply { removeAt(originalIndex) }
                }
            }
            syncQueueFromController()
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs.coerceAtLeast(0L))
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekRelative(deltaMs: Long) {
        val controller = mediaController ?: return
        val target = (controller.currentPosition + deltaMs).coerceIn(0L, controller.duration.coerceAtLeast(0L))
        seekTo(target)
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val next = !manualShuffleEnabled
        manualShuffleEnabled = next
        val currentIndex = controller.currentMediaItemIndex
        val currentPosition = controller.currentPosition.coerceAtLeast(0L)
        val wasPlaying = controller.isPlaying
        val currentItems = (0 until controller.mediaItemCount).mapNotNull { index ->
            controller.getMediaItemAt(index).mediaId.toLongOrNull()?.let { trackCache[it] }
        }
        if (currentItems.isNotEmpty() && currentIndex in currentItems.indices) {
            val current = currentItems[currentIndex]
            val previous = currentItems.take(currentIndex)
            val upcoming = if (next) {
                currentItems.drop(currentIndex + 1).shuffled()
            } else {
                val playedIds = (previous + current).map { it.id }.toSet()
                originalQueue.filter { it.id !in playedIds }
            }
            val reordered = previous + current + upcoming
            controller.setMediaItems(reordered.map { it.toMediaItem() }, currentIndex, currentPosition)
            controller.prepare()
            if (wasPlaying) controller.play()
        }
        _state.update { it.copy(shuffleEnabled = next) }
        syncFullState()
        scope.launch { preferencesRepository.setShuffleEnabled(next) }
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val nextOption = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> RepeatModeOption.ALL
            Player.REPEAT_MODE_ALL -> RepeatModeOption.ONE
            else -> RepeatModeOption.OFF
        }
        controller.repeatMode = when (nextOption) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        }
        _state.update { it.copy(repeatMode = nextOption) }
        scope.launch { preferencesRepository.setRepeatMode(nextOption) }
    }

    fun setSkipSilence(enabled: Boolean) {
        scope.launch { preferencesRepository.setSkipSilence(enabled) }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_SKIP_SILENCE, Bundle.EMPTY),
            bundleOf(PlaybackService.ARG_ENABLED to enabled)
        )
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        scope.launch { preferencesRepository.setEqualizerEnabled(enabled) }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_EQ_ENABLED, Bundle.EMPTY),
            bundleOf(PlaybackService.ARG_ENABLED to enabled)
        )
    }

    fun setEqualizerBand(bandIndex: Int, levelMb: Int) {
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_EQ_BAND, Bundle.EMPTY),
            bundleOf(
                PlaybackService.ARG_BAND_INDEX to bandIndex,
                PlaybackService.ARG_BAND_LEVEL to levelMb
            )
        )
    }

    fun selectEqualizerPreset(presetIndex: Int) {
        scope.launch { preferencesRepository.setEqualizerPreset(presetIndex) }
        _state.update {
            it.copy(equalizerState = it.equalizerState.copy(selectedPresetIndex = presetIndex))
        }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_EQ_PRESET, Bundle.EMPTY),
            bundleOf(PlaybackService.ARG_PRESET_INDEX to presetIndex)
        )
    }

    fun refreshDynamicColors() {
        val current = _state.value.currentTrack ?: return
        scope.launch {
            val updatedTrack = libraryRepository.getTrackById(current.id) ?: current
            trackCache[updatedTrack.id] = updatedTrack
            val colors = artworkRepository.getColorsForTrack(updatedTrack)
            _state.update { it.copy(currentTrack = updatedTrack, dynamicColors = colors) }
        }
    }

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            parseEqualizerExtras(extras)
        }
    }

    private fun parseEqualizerExtras(extras: Bundle) {
        val supported = extras.getBoolean(PlaybackService.EXTRA_EQ_SUPPORTED, false)
        if (!supported) return
        val enabled = extras.getBoolean(PlaybackService.EXTRA_EQ_ENABLED, false)
        val minLevel = extras.getInt(PlaybackService.EXTRA_EQ_MIN_LEVEL, -1500)
        val maxLevel = extras.getInt(PlaybackService.EXTRA_EQ_MAX_LEVEL, 1500)
        val bands = extras.getIntArray(PlaybackService.EXTRA_EQ_BANDS)?.toList().orEmpty()
        val freqs = extras.getIntArray(PlaybackService.EXTRA_EQ_FREQS)?.toList().orEmpty()
        val presets = extras.getStringArray(PlaybackService.EXTRA_EQ_PRESETS)?.toList().orEmpty()

        _state.update { current ->
            current.copy(
                equalizerState = current.equalizerState.copy(
                    isSupported = true,
                    isEnabled = enabled,
                    minLevelMb = minLevel,
                    maxLevelMb = maxLevel,
                    bandLevelsMb = bands,
                    centerFreqsMhz = freqs,
                    presets = presets
                )
            )
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
            if (isPlaying) startProgressPolling() else progressJob?.cancel()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFullState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFullState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _state.update { it.copy(shuffleEnabled = manualShuffleEnabled) }
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            val opt = when (repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                else -> RepeatModeOption.OFF
            }
            _state.update { it.copy(repeatMode = opt) }
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val controller = mediaController ?: break
                _state.update {
                    it.copy(
                        positionMs = controller.currentPosition.coerceAtLeast(0L),
                        durationMs = controller.duration.coerceAtLeast(it.currentTrack?.durationMs ?: 0L)
                    )
                }
                delay(200L)
            }
        }
    }

    private fun syncFullState() {
        val controller = mediaController ?: return
        syncQueueFromController()
        val currentId = controller.currentMediaItem?.mediaId?.toLongOrNull()
        val track = currentId?.let { trackCache[it] }
        val repeatOption = when (controller.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
            else -> RepeatModeOption.OFF
        }
        _state.update {
            it.copy(
                currentTrack = track,
                currentQueueIndex = controller.currentMediaItemIndex,
                isPlaying = controller.isPlaying,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.coerceAtLeast(track?.durationMs ?: 0L),
                shuffleEnabled = manualShuffleEnabled,
                repeatMode = repeatOption
            )
        }
        if (controller.isPlaying) {
            startProgressPolling()
        }
        if (currentId != null) {
            observeCurrentTrack(currentId)
        }
    }

    private fun observeCurrentTrack(trackId: Long) {
        trackObserverJob?.cancel()
        trackObserverJob = scope.launch {
            libraryRepository.observeTrack(trackId).collect { updated ->
                if (updated != null) {
                    trackCache[updated.id] = updated
                    val colors = artworkRepository.getColorsForTrack(updated)
                    _state.update { it.copy(currentTrack = updated, dynamicColors = colors) }
                }
            }
        }
    }

    private fun syncQueueFromController() {
        val controller = mediaController ?: return
        val items = (0 until controller.mediaItemCount).mapNotNull { index ->
            val id = controller.getMediaItemAt(index).mediaId.toLongOrNull()
            id?.let { trackCache[it] }
        }
        _state.update {
            it.copy(
                queue = items,
                currentQueueIndex = controller.currentMediaItemIndex
            )
        }
    }
}
