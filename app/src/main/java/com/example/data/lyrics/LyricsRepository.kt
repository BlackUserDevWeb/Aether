package com.example.data.lyrics

import com.example.core.model.LyricsContent
import com.example.core.model.Track
import com.example.data.local.db.LyricsCacheEntity
import com.example.data.local.db.LyricsDao
import com.example.data.local.db.TrackDao
import com.example.data.scanner.LrcParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed interface LyricsSyncState {
    data object Idle : LyricsSyncState
    data object Loading : LyricsSyncState
    data class Available(val content: LyricsContent) : LyricsSyncState
    data class Unavailable(val reason: String, val externalGeniusUrl: String? = null) : LyricsSyncState
}

/**
 * Orchestrates prioritized LyricsProviderAdapter implementations (offline-first).
 * Adding a new provider such as Musixmatch only requires appending an adapter to [providers].
 */
class LyricsRepository(
    private val lyricsDao: LyricsDao,
    private val trackDao: TrackDao,
    private val providers: List<LyricsProviderAdapter>,
    private val metadataProvider: SongMetadataProvider
) {
    fun observeCachedLyrics(trackId: Long): Flow<LyricsContent?> {
        return lyricsDao.observeLyrics(trackId).map { entity -> entity?.toDomain() }
    }

    suspend fun getOrFetchLyrics(
        track: Track,
        preferLocalLrc: Boolean,
        autoFetchRemote: Boolean,
        forceRefresh: Boolean = false
    ): LyricsSyncState = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            val cached = lyricsDao.getLyrics(track.id)
            if (cached != null) {
                return@withContext LyricsSyncState.Available(cached.toDomain())
            }
        }

        val orderedProviders = providers.sortedBy { it.priority }

        // Local providers first if enabled
        if (preferLocalLrc) {
            for (provider in orderedProviders.filter { it.isLocalSource && it.isConfigured }) {
                val res = provider.fetchLyrics(track)
                if (res is ProviderFetchResult.Found) {
                    val saved = persistLyrics(track, res.content)
                    return@withContext LyricsSyncState.Available(saved)
                }
            }
        }

        if (!autoFetchRemote && !forceRefresh) {
            return@withContext LyricsSyncState.Unavailable(
                "Aucune parole en cache local (recherche réseau désactivée)."
            )
        }

        // Remote providers (LRCLIB as primary synchronized source, plus any future registered adapters)
        for (provider in orderedProviders.filter { !it.isLocalSource && it.isConfigured }) {
            val res = provider.fetchLyrics(track)
            if (res is ProviderFetchResult.Found) {
                val saved = persistLyrics(track, res.content)
                return@withContext LyricsSyncState.Available(saved)
            }
        }

        // Metadata-only lookup via Genius (never scrapes lyrics)
        val geniusUrl = metadataProvider.searchSongUrl(track)
        LyricsSyncState.Unavailable(
            reason = "Aucune parole trouvée auprès des sources disponibles.",
            externalGeniusUrl = geniusUrl
        )
    }

    suspend fun updateManualOffset(trackId: Long, offsetMs: Long) = withContext(Dispatchers.IO) {
        trackDao.updateLyricsOffset(trackId, offsetMs)
        lyricsDao.updateOffset(trackId, offsetMs)
    }

    suspend fun clearAllCachedLyrics() = withContext(Dispatchers.IO) {
        lyricsDao.clearAll()
    }

    fun observeCachedLyricsCount(): Flow<Int> = lyricsDao.observeCount()

    private suspend fun persistLyrics(
        track: Track,
        content: LyricsContent
    ): LyricsContent {
        val rawToStore = serializeLrcLines(content)
        val effectiveOffset = if (track.customLyricsOffsetMs != 0L) {
            track.customLyricsOffsetMs
        } else {
            content.offsetMs
        }
        val entity = LyricsCacheEntity(
            trackId = track.id,
            provider = content.provider,
            syncedLrc = rawToStore,
            plainLyrics = content.plainText,
            offsetMs = effectiveOffset,
            isSynchronized = content.isSynchronized,
            redistributionAllowed = content.redistributionAllowed,
            attribution = content.attribution,
            externalUrl = content.externalUrl
        )
        lyricsDao.saveLyrics(entity)
        return entity.toDomain()
    }

    private fun serializeLrcLines(content: LyricsContent): String? {
        if (!content.isSynchronized || content.lines.isEmpty()) return null
        return content.lines.joinToString("\n") { line ->
            val min = (line.timestampMs / 60_000L)
            val sec = (line.timestampMs % 60_000L) / 1000L
            val hundredths = (line.timestampMs % 1000L) / 10L
            "[%02d:%02d.%02d]%s".format(min, sec, hundredths, line.text)
        }
    }

    private fun LyricsCacheEntity.toDomain(): LyricsContent {
        val parsed = if (isSynchronized && !syncedLrc.isNullOrBlank()) {
            LrcParser.parse(syncedLrc)
        } else {
            null
        }
        return LyricsContent(
            trackId = trackId,
            provider = provider,
            isSynchronized = isSynchronized && (parsed?.lines?.isNotEmpty() == true),
            lines = parsed?.lines.orEmpty(),
            plainText = plainLyrics,
            offsetMs = offsetMs,
            redistributionAllowed = redistributionAllowed,
            attribution = attribution,
            externalUrl = externalUrl
        )
    }

    fun getProviderStatuses(): List<Pair<String, Boolean>> = buildList {
        providers.sortedBy { it.priority }.forEach { adapter ->
            add(
                if (adapter.providerName == "LRCLIB") "LRCLIB (source principale synchronisée)" to adapter.isConfigured
                else adapter.providerName to adapter.isConfigured
            )
        }
        add("${metadataProvider.providerName} (métadonnées)" to metadataProvider.isConfigured)
    }
}
