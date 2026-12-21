package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.LibrarySortOption
import com.example.core.model.RepeatModeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "aether_prefs")

enum class AccentPreset(val label: String) {
    DYNAMIC_COVER("Pochette dynamique"),
    ELECTRIC_CYAN("Cyan électrique"),
    GLACIER_BLUE("Bleu glacier"),
    SUBTLE_VIOLET("Violet subtil")
}

enum class GlassIntensity(val label: String) {
    SUBTLE("Subtil"),
    BALANCED("Équilibré"),
    DEEP("Profond")
}

data class UserPreferences(
    val accentPreset: AccentPreset = AccentPreset.DYNAMIC_COVER,
    val glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    val autoFetchArtwork: Boolean = true,
    val autoFetchLyrics: Boolean = true,
    val preferLocalLrc: Boolean = true,
    val defaultLyricsOffsetMs: Long = 0L,
    val gaplessPlayback: Boolean = true,
    val crossfadeMs: Int = 0,
    val skipSilence: Boolean = false,
    val equalizerEnabled: Boolean = false,
    val equalizerPresetIndex: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val lastTrackId: Long = -1L,
    val lastPositionMs: Long = 0L,
    val lastQueueIds: List<Long> = emptyList(),
    val lastScanTimestampMs: Long = 0L,
    val librarySortOption: LibrarySortOption = LibrarySortOption.DATE_ADDED,
    val hasCompletedOnboarding: Boolean = false
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val GLASS_INTENSITY = stringPreferencesKey("glass_intensity")
        val AUTO_FETCH_ARTWORK = booleanPreferencesKey("auto_fetch_artwork")
        val AUTO_FETCH_LYRICS = booleanPreferencesKey("auto_fetch_lyrics")
        val PREFER_LOCAL_LRC = booleanPreferencesKey("prefer_local_lrc")
        val DEFAULT_LYRICS_OFFSET = longPreferencesKey("default_lyrics_offset")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val CROSSFADE_MS = intPreferencesKey("crossfade_ms")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence")
        val EQUALIZER_ENABLED = booleanPreferencesKey("equalizer_enabled")
        val EQUALIZER_PRESET = intPreferencesKey("equalizer_preset")
        val EQUALIZER_BANDS = stringPreferencesKey("equalizer_bands")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val LAST_TRACK_ID = longPreferencesKey("last_track_id")
        val LAST_POSITION_MS = longPreferencesKey("last_position_ms")
        val LAST_QUEUE_IDS = stringPreferencesKey("last_queue_ids")
        val LAST_SCAN_MS = longPreferencesKey("last_scan_ms")
        val LIBRARY_SORT_OPTION = stringPreferencesKey("library_sort_option")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            accentPreset = prefs[Keys.ACCENT_PRESET]?.let {
                runCatching { AccentPreset.valueOf(it) }.getOrNull()
            } ?: AccentPreset.DYNAMIC_COVER,
            glassIntensity = prefs[Keys.GLASS_INTENSITY]?.let {
                runCatching { GlassIntensity.valueOf(it) }.getOrNull()
            } ?: GlassIntensity.BALANCED,
            autoFetchArtwork = prefs[Keys.AUTO_FETCH_ARTWORK] ?: true,
            autoFetchLyrics = prefs[Keys.AUTO_FETCH_LYRICS] ?: true,
            preferLocalLrc = prefs[Keys.PREFER_LOCAL_LRC] ?: true,
            defaultLyricsOffsetMs = prefs[Keys.DEFAULT_LYRICS_OFFSET] ?: 0L,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 0,
            skipSilence = prefs[Keys.SKIP_SILENCE] ?: false,
            equalizerEnabled = prefs[Keys.EQUALIZER_ENABLED] ?: false,
            equalizerPresetIndex = prefs[Keys.EQUALIZER_PRESET] ?: 0,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE]?.let {
                runCatching { RepeatModeOption.valueOf(it) }.getOrNull()
            } ?: RepeatModeOption.OFF,
            lastTrackId = prefs[Keys.LAST_TRACK_ID] ?: -1L,
            lastPositionMs = prefs[Keys.LAST_POSITION_MS] ?: 0L,
            lastQueueIds = prefs[Keys.LAST_QUEUE_IDS]
                ?.split(",")
                ?.mapNotNull { it.toLongOrNull() }
                ?: emptyList(),
            lastScanTimestampMs = prefs[Keys.LAST_SCAN_MS] ?: 0L,
            librarySortOption = prefs[Keys.LIBRARY_SORT_OPTION]?.let {
                runCatching { LibrarySortOption.valueOf(it) }.getOrNull()
            } ?: LibrarySortOption.DATE_ADDED,
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_COMPLETED] ?: false
        )
    }

    suspend fun getSnapshot(): UserPreferences = preferencesFlow.first()

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.dataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setGlassIntensity(intensity: GlassIntensity) {
        context.dataStore.edit { it[Keys.GLASS_INTENSITY] = intensity.name }
    }

    suspend fun setAutoFetchArtwork(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_FETCH_ARTWORK] = enabled }
    }

    suspend fun setAutoFetchLyrics(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_FETCH_LYRICS] = enabled }
    }

    suspend fun setPreferLocalLrc(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PREFER_LOCAL_LRC] = enabled }
    }

    suspend fun setDefaultLyricsOffsetMs(offsetMs: Long) {
        context.dataStore.edit { it[Keys.DEFAULT_LYRICS_OFFSET] = offsetMs }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun setCrossfadeMs(crossfadeMs: Int) {
        context.dataStore.edit { it[Keys.CROSSFADE_MS] = crossfadeMs }
    }

    suspend fun setSkipSilence(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setEqualizerEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EQUALIZER_ENABLED] = enabled }
    }

    suspend fun setEqualizerPreset(index: Int) {
        context.dataStore.edit { it[Keys.EQUALIZER_PRESET] = index }
    }

    suspend fun setEqualizerBands(bands: List<Short>) {
        context.dataStore.edit { it[Keys.EQUALIZER_BANDS] = bands.joinToString(",") }
    }

    suspend fun getEqualizerBands(): List<Short> {
        val raw = context.dataStore.data.first()[Keys.EQUALIZER_BANDS] ?: return emptyList()
        return raw.split(",").mapNotNull { it.toShortOrNull() }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeOption) {
        context.dataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun savePlaybackResumption(trackId: Long, positionMs: Long, queueIds: List<Long>) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_TRACK_ID] = trackId
            prefs[Keys.LAST_POSITION_MS] = positionMs
            prefs[Keys.LAST_QUEUE_IDS] = queueIds.take(250).joinToString(",")
        }
    }

    suspend fun setLibrarySortOption(option: LibrarySortOption) {
        context.dataStore.edit { it[Keys.LIBRARY_SORT_OPTION] = option.name }
    }

    suspend fun setLastScanTimestamp(timestampMs: Long) {
        context.dataStore.edit { it[Keys.LAST_SCAN_MS] = timestampMs }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }
}
