package com.example.data.artwork

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.core.model.ArtworkSource
import com.example.core.model.ExtractedColors
import com.example.core.model.Track
import com.example.data.local.db.ArtworkCacheEntity
import com.example.data.local.db.ArtworkDao
import com.example.data.local.db.TrackDao
import com.example.data.remote.CoverArtArchiveApi
import com.example.data.remote.MusicBrainzApi
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface ArtworkLookupResult {
    data class Success(val localPath: String, val source: ArtworkSource) : ArtworkLookupResult
    data object AlreadyPresent : ArtworkLookupResult
    data object NotFound : ArtworkLookupResult
    data object AmbiguousMatch : ArtworkLookupResult
    data class NetworkError(val message: String) : ArtworkLookupResult
}

class ArtworkRepository(
    private val context: Context,
    private val trackDao: TrackDao,
    private val artworkDao: ArtworkDao,
    private val musicBrainzApi: MusicBrainzApi,
    private val coverArtArchiveApi: CoverArtArchiveApi,
    private val okHttpClient: OkHttpClient
) {
    private val artworkDir: File by lazy {
        File(context.filesDir, "artwork_cache").apply { mkdirs() }
    }
    private val rateLimitMutex = Mutex()
    private var lastMusicBrainzCallMs = 0L

    suspend fun getColorsForTrack(track: Track): ExtractedColors = withContext(Dispatchers.IO) {
        val localFile = track.artworkPath?.takeIf { File(it).exists() }
            ?: return@withContext ColorExtractor.DefaultColors

        val cacheKey = "track_${track.id}_${File(localFile).name}"
        val cached = artworkDao.getArtwork(cacheKey)
        if (cached?.dominantColor != null && cached.accentColor != null && cached.secondaryColor != null) {
            return@withContext ExtractedColors(
                dominant = Color(cached.dominantColor),
                accent = Color(cached.accentColor),
                secondary = Color(cached.secondaryColor)
            )
        }

        val extracted = ColorExtractor.extractFromFile(localFile)
        artworkDao.saveArtwork(
            ArtworkCacheEntity(
                cacheKey = cacheKey,
                localFilePath = localFile,
                source = track.artworkSource.name,
                dominantColor = extracted.dominant.toArgb(),
                accentColor = extracted.accent.toArgb(),
                secondaryColor = extracted.secondary.toArgb(),
                redistributionAllowed = track.artworkSource == ArtworkSource.EMBEDDED ||
                    track.artworkSource == ArtworkSource.COVER_ART_ARCHIVE
            )
        )
        extracted
    }

    suspend fun fetchMissingArtworkIfNeeded(
        track: Track,
        forceRefresh: Boolean = false
    ): ArtworkLookupResult = withContext(Dispatchers.IO) {
        // Priority 1: Never overwrite valid embedded artwork or existing cached cover unless forced & non-embedded
        val existingValid = track.artworkPath?.takeIf { File(it).exists() }
        if (!forceRefresh && existingValid != null) {
            return@withContext ArtworkLookupResult.AlreadyPresent
        }
        if (track.artworkSource == ArtworkSource.EMBEDDED && existingValid != null) {
            return@withContext ArtworkLookupResult.AlreadyPresent
        }

        if (track.artist.equals("Artiste inconnu", ignoreCase = true) ||
            track.album.equals("Album inconnu", ignoreCase = true)
        ) {
            return@withContext ArtworkLookupResult.NotFound
        }

        val albumKey = "album_${track.albumId}"
        val cachedAlbum = artworkDao.getArtwork(albumKey)
        if (!forceRefresh && cachedAlbum?.localFilePath != null && File(cachedAlbum.localFilePath).exists()) {
            trackDao.updateArtwork(
                trackId = track.id,
                path = cachedAlbum.localFilePath,
                uri = track.artworkUri,
                source = ArtworkSource.COVER_ART_ARCHIVE.name
            )
            return@withContext ArtworkLookupResult.Success(
                localPath = cachedAlbum.localFilePath,
                source = ArtworkSource.COVER_ART_ARCHIVE
            )
        }

        // Priority 2: MusicBrainz -> Cover Art Archive
        return@withContext try {
            val escapedAlbum = track.album.replace("\"", "")
            val escapedArtist = track.artist.replace("\"", "")
            val query = "release:\"$escapedAlbum\" AND artist:\"$escapedArtist\""

            val mbResponse = rateLimitMutex.withLock {
                val elapsed = System.currentTimeMillis() - lastMusicBrainzCallMs
                if (elapsed < 1100L) {
                    delay(1100L - elapsed)
                }
                lastMusicBrainzCallMs = System.currentTimeMillis()
                musicBrainzApi.searchReleases(query = query, limit = 5)
            }

            if (!mbResponse.isSuccessful) {
                return@withContext ArtworkLookupResult.NetworkError("MusicBrainz HTTP ${mbResponse.code()}")
            }

            val releases = mbResponse.body()?.releases.orEmpty()
            if (releases.isEmpty()) {
                return@withContext ArtworkLookupResult.NotFound
            }

            // Strict ambiguity check: high score & matching artist/title
            val bestMatch = releases.firstOrNull { release ->
                val scoreOk = (release.score ?: 0) >= 82
                val titleMatch = similarityMatch(release.title.orEmpty(), track.album)
                val artistMatch = release.artistCredit.any {
                    similarityMatch(it.name.orEmpty(), track.artist)
                }
                scoreOk && titleMatch && artistMatch
            } ?: return@withContext ArtworkLookupResult.AmbiguousMatch

            val caaResponse = coverArtArchiveApi.getReleaseArtwork(bestMatch.id)
            if (!caaResponse.isSuccessful) {
                return@withContext ArtworkLookupResult.NotFound
            }

            val images = caaResponse.body()?.images.orEmpty()
            val frontImage = images.firstOrNull { it.front } ?: images.firstOrNull()
                ?: return@withContext ArtworkLookupResult.NotFound

            // Multi-resolution selection: prefer 500px for crisp UI & low memory, fallback to large/1200/image
            val imageUrl = frontImage.thumbnails?.size500
                ?: frontImage.thumbnails?.large
                ?: frontImage.thumbnails?.size1200
                ?: frontImage.image
                ?: return@withContext ArtworkLookupResult.NotFound

            val safeUrl = imageUrl.replace("http://", "https://")
            val targetFile = File(artworkDir, "caa_${track.albumId}_${bestMatch.id.take(8)}.jpg")
            val downloaded = downloadImage(safeUrl, targetFile)
            if (!downloaded) {
                return@withContext ArtworkLookupResult.NetworkError("Téléchargement Cover Art Archive échoué")
            }

            val colors = ColorExtractor.extractFromFile(targetFile.absolutePath)
            artworkDao.saveArtwork(
                ArtworkCacheEntity(
                    cacheKey = albumKey,
                    localFilePath = targetFile.absolutePath,
                    source = ArtworkSource.COVER_ART_ARCHIVE.name,
                    releaseMbid = bestMatch.id,
                    dominantColor = colors.dominant.toArgb(),
                    accentColor = colors.accent.toArgb(),
                    secondaryColor = colors.secondary.toArgb(),
                    redistributionAllowed = true
                )
            )
            trackDao.updateArtwork(
                trackId = track.id,
                path = targetFile.absolutePath,
                uri = track.artworkUri,
                source = ArtworkSource.COVER_ART_ARCHIVE.name
            )
            trackDao.updateMissingAlbumArtwork(
                albumId = track.albumId,
                path = targetFile.absolutePath,
                source = ArtworkSource.COVER_ART_ARCHIVE.name
            )

            ArtworkLookupResult.Success(targetFile.absolutePath, ArtworkSource.COVER_ART_ARCHIVE)
        } catch (e: Exception) {
            ArtworkLookupResult.NetworkError(e.message ?: "Erreur réseau")
        }
    }

    private fun downloadImage(url: String, targetFile: File): Boolean {
        val request = Request.Builder().url(url).build()
        return okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return false
            val bytes = response.body?.bytes() ?: return false
            if (bytes.isEmpty()) return false
            FileOutputStream(targetFile).use { it.write(bytes) }
            true
        }
    }

    private fun similarityMatch(a: String, b: String): Boolean {
        val normA = a.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        val normB = b.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        if (normA.isEmpty() || normB.isEmpty()) return false
        return normA == normB || normA.contains(normB) || normB.contains(normA)
    }

    fun getCacheSizeBytes(): Long {
        return artworkDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearRemoteArtworkCache() = withContext(Dispatchers.IO) {
        artworkDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("caa_")) {
                file.delete()
            }
        }
        artworkDao.clearAll()
    }
}
