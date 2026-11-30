package com.example.data.lyrics

import com.example.BuildConfig
import com.example.core.model.LyricsContent
import com.example.core.model.Track
import com.example.data.remote.GeniusApi
import com.example.data.remote.LrcLibApi
import com.example.data.scanner.LrcParser
import java.io.File

sealed interface ProviderFetchResult {
    data class Found(val content: LyricsContent) : ProviderFetchResult
    data object NotFound : ProviderFetchResult
    data object NotConfigured : ProviderFetchResult
    data class Error(val reason: String) : ProviderFetchResult
}

/**
 * Pluggable lyrics provider contract.
 * Future licensed providers (such as Musixmatch) can implement this interface
 * and be registered in AppContainer's provider list without modifying LyricsRepository or UI.
 */
interface LyricsProviderAdapter {
    val providerName: String
    val priority: Int
    val isLocalSource: Boolean get() = false
    val isConfigured: Boolean
    suspend fun fetchLyrics(track: Track): ProviderFetchResult
}

interface SongMetadataProvider {
    val providerName: String
    val isConfigured: Boolean
    suspend fun searchSongUrl(track: Track): String?
}

class LocalLrcProvider : LyricsProviderAdapter {
    override val providerName: String = "Fichier LRC local"
    override val priority: Int = 10
    override val isLocalSource: Boolean = true
    override val isConfigured: Boolean = true

    override suspend fun fetchLyrics(track: Track): ProviderFetchResult {
        if (track.filePath.isBlank()) return ProviderFetchResult.NotFound
        val audioFile = File(track.filePath)
        val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
        if (!lrcFile.exists() || !lrcFile.canRead()) {
            return ProviderFetchResult.NotFound
        }
        val raw = runCatching { lrcFile.readText() }.getOrNull() ?: return ProviderFetchResult.NotFound
        val parsed = LrcParser.parse(raw)
        if (parsed.lines.isEmpty() && parsed.plainText.isBlank()) {
            return ProviderFetchResult.NotFound
        }
        return ProviderFetchResult.Found(
            LyricsContent(
                trackId = track.id,
                provider = providerName,
                isSynchronized = parsed.lines.isNotEmpty(),
                lines = parsed.lines,
                plainText = parsed.plainText,
                offsetMs = parsed.offsetMs,
                redistributionAllowed = true,
                attribution = "Fichier local ${lrcFile.name}"
            )
        )
    }
}

class LrcLibProvider(private val api: LrcLibApi) : LyricsProviderAdapter {
    override val providerName: String = "LRCLIB"
    override val priority: Int = 20
    override val isConfigured: Boolean = true

    override suspend fun fetchLyrics(track: Track): ProviderFetchResult {
        return try {
            val durationSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }
            val cleanAlbum = track.album.takeUnless { it.equals("Album inconnu", ignoreCase = true) }

            val directResponse = api.getLyrics(
                trackName = track.title,
                artistName = track.artist,
                albumName = cleanAlbum,
                durationSeconds = durationSec
            )

            val candidate = if (directResponse.isSuccessful) {
                directResponse.body()
            } else {
                val searchResponse = api.searchLyrics(
                    trackName = track.title,
                    artistName = track.artist
                )
                if (searchResponse.isSuccessful) {
                    searchResponse.body()?.firstOrNull {
                        !it.syncedLyrics.isNullOrBlank() || !it.plainLyrics.isNullOrBlank()
                    }
                } else {
                    null
                }
            }

            if (candidate == null) {
                return ProviderFetchResult.NotFound
            }

            val syncedRaw = candidate.syncedLyrics.orEmpty()
            val plainRaw = candidate.plainLyrics.orEmpty()
            if (syncedRaw.isBlank() && plainRaw.isBlank()) {
                return ProviderFetchResult.NotFound
            }

            val parsed = if (syncedRaw.isNotBlank()) LrcParser.parse(syncedRaw) else null
            val hasSynced = parsed != null && parsed.lines.isNotEmpty()
            val finalPlain = plainRaw.ifBlank { parsed?.plainText.orEmpty() }

            ProviderFetchResult.Found(
                LyricsContent(
                    trackId = track.id,
                    provider = providerName,
                    isSynchronized = hasSynced,
                    lines = parsed?.lines.orEmpty(),
                    plainText = finalPlain,
                    offsetMs = parsed?.offsetMs ?: 0L,
                    redistributionAllowed = true,
                    attribution = "Paroles fournies via LRCLIB"
                )
            )
        } catch (e: Exception) {
            ProviderFetchResult.Error(e.message ?: "Erreur LRCLIB")
        }
    }
}

class GeniusMetadataProvider(private val api: GeniusApi) : SongMetadataProvider {
    override val providerName: String = "Genius"
    override val isConfigured: Boolean
        get() = BuildConfig.GENIUS_ACCESS_TOKEN.isNotBlank() &&
            BuildConfig.GENIUS_ACCESS_TOKEN != "MY_GENIUS_ACCESS_TOKEN"

    override suspend fun searchSongUrl(track: Track): String? {
        if (!isConfigured) return null
        return runCatching {
            val response = api.searchSongs("${track.title} ${track.artist}")
            if (!response.isSuccessful) return null
            response.body()?.response?.hits
                ?.firstOrNull { it.type == "song" }
                ?.result?.url
        }.getOrNull()
    }
}
