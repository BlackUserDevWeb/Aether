package com.example.player

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.os.bundleOf
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.AetherApplication
import com.example.MainActivity
import com.example.core.model.RepeatModeOption
import com.example.core.model.Track
import com.example.widget.WidgetPlaybackSnapshot
import com.example.widget.WidgetStateStore
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null

    private var listenTickerJob: Job? = null
    private var trackedMediaId: Long = -1L
    private var accumulatedListenMs: Long = 0L
    private var recordedForCurrentSession: Boolean = false

    private val container get() = (application as AetherApplication).container

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(playerListener)

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .setCallback(PlaybackSessionCallback())
            .build()

        serviceScope.launch {
            restorePlaybackPreferences()
            attachOrUpdateEqualizer(player.audioSessionId)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE_PLAY_PAUSE -> {
                serviceScope.launch {
                    ensureQueueReady()
                    if (player.isPlaying) {
                        player.pause()
                    } else {
                        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
                            player.prepare()
                        }
                        player.play()
                    }
                    syncWidgetState()
                }
            }
            ACTION_NEXT -> {
                serviceScope.launch {
                    ensureQueueReady()
                    if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                        player.play()
                    }
                    syncWidgetState()
                }
            }
            ACTION_PREVIOUS -> {
                serviceScope.launch {
                    ensureQueueReady()
                    if (player.currentPosition > 3_500L) {
                        player.seekTo(0L)
                    } else if (player.hasPreviousMediaItem()) {
                        player.seekToPreviousMediaItem()
                    }
                    player.play()
                    syncWidgetState()
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        saveCurrentResumptionState()
        if (!player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        saveCurrentResumptionState()
        listenTickerJob?.cancel()
        runCatching { equalizer?.release() }
        equalizer = null
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                startListenTicker()
            } else {
                listenTickerJob?.cancel()
                saveCurrentResumptionState()
            }
            syncWidgetState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            flushShortTrackIfNeeded()
            trackedMediaId = mediaItem?.mediaId?.toLongOrNull() ?: -1L
            accumulatedListenMs = 0L
            recordedForCurrentSession = false
            saveCurrentResumptionState()
            syncWidgetState()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                flushShortTrackIfNeeded()
            }
            syncWidgetState()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            serviceScope.launch {
                attachOrUpdateEqualizer(audioSessionId)
            }
        }
    }

    private fun startListenTicker() {
        listenTickerJob?.cancel()
        listenTickerJob = serviceScope.launch {
            while (isActive && player.isPlaying) {
                delay(1_000L)
                val mediaId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: continue
                if (mediaId != trackedMediaId) {
                    trackedMediaId = mediaId
                    accumulatedListenMs = 0L
                    recordedForCurrentSession = false
                }
                accumulatedListenMs += 1_000L
                if (!recordedForCurrentSession && accumulatedListenMs >= 30_000L) {
                    recordedForCurrentSession = true
                    recordPlayInBackground(mediaId, accumulatedListenMs)
                }
            }
        }
    }

    private fun flushShortTrackIfNeeded() {
        val id = trackedMediaId
        val listened = accumulatedListenMs
        if (id > 0 && !recordedForCurrentSession && listened >= 3_000L) {
            recordedForCurrentSession = true
            recordPlayInBackground(id, listened)
        }
    }

    private fun recordPlayInBackground(trackId: Long, listenedMs: Long) {
        serviceScope.launch(Dispatchers.IO) {
            val track = container.libraryRepository.getTrackById(trackId) ?: return@launch
            container.statsRepository.recordQualifiedPlay(track, listenedMs)
        }
    }

    private suspend fun ensureQueueReady() {
        if (player.mediaItemCount > 0) return
        val restored = buildResumptionItems() ?: return
        player.setMediaItems(restored.mediaItems, restored.startIndex, restored.startPositionMs)
        player.prepare()
    }

    private suspend fun restorePlaybackPreferences() {
        val prefs = container.preferencesRepository.getSnapshot()
        player.shuffleModeEnabled = prefs.shuffleEnabled
        player.repeatMode = when (prefs.repeatMode) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        }
        player.skipSilenceEnabled = prefs.skipSilence
    }

    private suspend fun attachOrUpdateEqualizer(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        runCatching {
            equalizer?.release()
            val eq = Equalizer(0, audioSessionId)
            val prefs = container.preferencesRepository.getSnapshot()
            val savedBands = container.preferencesRepository.getEqualizerBands()
            eq.enabled = prefs.equalizerEnabled
            if (savedBands.size == eq.numberOfBands.toInt()) {
                savedBands.forEachIndexed { index, level ->
                    eq.setBandLevel(index.toShort(), level)
                }
            } else if (prefs.equalizerPresetIndex in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(prefs.equalizerPresetIndex.toShort())
            }
            equalizer = eq
            broadcastEqualizerSnapshot()
        }
    }

    private fun broadcastEqualizerSnapshot() {
        val eq = equalizer ?: return
        val numBands = eq.numberOfBands.toInt()
        val bands = IntArray(numBands) { idx -> eq.getBandLevel(idx.toShort()).toInt() }
        val centerFreqs = IntArray(numBands) { idx -> eq.getCenterFreq(idx.toShort()) }
        val range = eq.bandLevelRange
        val presets = Array(eq.numberOfPresets.toInt()) { idx -> eq.getPresetName(idx.toShort()) }
        mediaSession?.setSessionExtras(
            bundleOf(
                EXTRA_EQ_SUPPORTED to true,
                EXTRA_EQ_ENABLED to eq.enabled,
                EXTRA_EQ_MIN_LEVEL to range[0].toInt(),
                EXTRA_EQ_MAX_LEVEL to range[1].toInt(),
                EXTRA_EQ_BANDS to bands,
                EXTRA_EQ_FREQS to centerFreqs,
                EXTRA_EQ_PRESETS to presets
            )
        )
    }

    private fun saveCurrentResumptionState() {
        val currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val queueIds = (0 until player.mediaItemCount).mapNotNull {
            player.getMediaItemAt(it).mediaId.toLongOrNull()
        }
        serviceScope.launch(Dispatchers.IO) {
            container.preferencesRepository.savePlaybackResumption(currentId, pos, queueIds)
        }
    }

    private fun syncWidgetState() {
        val current = player.currentMediaItem
        val metadata = current?.mediaMetadata
        val snapshot = if (current != null) {
            WidgetPlaybackSnapshot(
                hasTrack = true,
                title = metadata?.title?.toString()?.ifBlank { "Titre inconnu" } ?: "Titre inconnu",
                artist = metadata?.artist?.toString()?.ifBlank { "Artiste inconnu" } ?: "Artiste inconnu",
                isPlaying = player.isPlaying,
                artworkPath = metadata?.extras?.getString(EXTRA_ARTWORK_PATH)
            )
        } else {
            WidgetPlaybackSnapshot()
        }
        WidgetStateStore.save(this, snapshot)
        serviceScope.launch {
            WidgetStateStore.updateAllWidgets(this@PlaybackService)
        }
    }

    private suspend fun buildResumptionItems(): MediaSession.MediaItemsWithStartPosition? {
        val prefs = container.preferencesRepository.getSnapshot()
        if (prefs.lastQueueIds.isEmpty()) return null
        val tracks = prefs.lastQueueIds.mapNotNull { id ->
            container.libraryRepository.getTrackById(id)?.takeIf { it.isAvailable }
        }
        if (tracks.isEmpty()) return null
        val startIndex = tracks.indexOfFirst { it.id == prefs.lastTrackId }.coerceAtLeast(0)
        return MediaSession.MediaItemsWithStartPosition(
            tracks.map { it.toMediaItem() },
            startIndex,
            prefs.lastPositionMs
        )
    }

    private inner class PlaybackSessionCallback : MediaSession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SET_SKIP_SILENCE, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_EQ_ENABLED, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_EQ_BAND, Bundle.EMPTY))
                .add(SessionCommand(CMD_SET_EQ_PRESET, Bundle.EMPTY))
                .add(SessionCommand(CMD_REQUEST_EQ_STATE, Bundle.EMPTY))
                .build()

            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(sessionCommands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                CMD_SET_SKIP_SILENCE -> {
                    player.skipSilenceEnabled = args.getBoolean(ARG_ENABLED, false)
                }
                CMD_SET_EQ_ENABLED -> {
                    val enabled = args.getBoolean(ARG_ENABLED, false)
                    runCatching { equalizer?.enabled = enabled }
                    broadcastEqualizerSnapshot()
                }
                CMD_SET_EQ_BAND -> {
                    val band = args.getInt(ARG_BAND_INDEX, 0).toShort()
                    val level = args.getInt(ARG_BAND_LEVEL, 0).toShort()
                    runCatching { equalizer?.setBandLevel(band, level) }
                    saveEqBands()
                    broadcastEqualizerSnapshot()
                }
                CMD_SET_EQ_PRESET -> {
                    val preset = args.getInt(ARG_PRESET_INDEX, 0).toShort()
                    runCatching { equalizer?.usePreset(preset) }
                    saveEqBands()
                    broadcastEqualizerSnapshot()
                }
                CMD_REQUEST_EQ_STATE -> {
                    broadcastEqualizerSnapshot()
                }
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch(Dispatchers.IO) {
                val restored = buildResumptionItems()
                if (restored != null) {
                    future.set(restored)
                } else {
                    future.set(MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L))
                }
            }
            return future
        }
    }

    private fun saveEqBands() {
        val eq = equalizer ?: return
        val levels = (0 until eq.numberOfBands.toInt()).map { idx ->
            eq.getBandLevel(idx.toShort())
        }
        serviceScope.launch(Dispatchers.IO) {
            container.preferencesRepository.setEqualizerBands(levels)
        }
    }

    companion object {
        const val ACTION_TOGGLE_PLAY_PAUSE = "com.example.action.TOGGLE_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.action.NEXT"
        const val ACTION_PREVIOUS = "com.example.action.PREVIOUS"

        const val CMD_SET_SKIP_SILENCE = "com.example.cmd.SET_SKIP_SILENCE"
        const val CMD_SET_EQ_ENABLED = "com.example.cmd.SET_EQ_ENABLED"
        const val CMD_SET_EQ_BAND = "com.example.cmd.SET_EQ_BAND"
        const val CMD_SET_EQ_PRESET = "com.example.cmd.SET_EQ_PRESET"
        const val CMD_REQUEST_EQ_STATE = "com.example.cmd.REQUEST_EQ_STATE"

        const val ARG_ENABLED = "enabled"
        const val ARG_BAND_INDEX = "band_index"
        const val ARG_BAND_LEVEL = "band_level"
        const val ARG_PRESET_INDEX = "preset_index"

        const val EXTRA_ARTWORK_PATH = "artwork_path"
        const val EXTRA_EQ_SUPPORTED = "eq_supported"
        const val EXTRA_EQ_ENABLED = "eq_enabled"
        const val EXTRA_EQ_MIN_LEVEL = "eq_min_level"
        const val EXTRA_EQ_MAX_LEVEL = "eq_max_level"
        const val EXTRA_EQ_BANDS = "eq_bands"
        const val EXTRA_EQ_FREQS = "eq_freqs"
        const val EXTRA_EQ_PRESETS = "eq_presets"

        fun Track.toMediaItem(): MediaItem {
            val artFileUri = artworkPath?.takeIf { File(it).exists() }?.let { Uri.fromFile(File(it)) }
                ?: artworkUri?.let { Uri.parse(it) }

            val metadata = MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(artFileUri)
                .setExtras(bundleOf(EXTRA_ARTWORK_PATH to artworkPath))
                .build()

            return MediaItem.Builder()
                .setMediaId(id.toString())
                .setUri(Uri.parse(contentUri))
                .setMediaMetadata(metadata)
                .build()
        }
    }
}
