package com.example.data.artwork

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.core.model.ArtworkSource
import com.example.core.model.ExtractedColors
import com.example.core.model.Track
import com.example.data.local.db.ArtworkCacheEntity
import com.example.data.local.db.ArtworkDao
import com.example.data.local.db.TrackDao
import com.example.data.remote.CoverArtArchiveApi
import com.example.data.remote.DeezerSearchApi
import com.example.data.remote.ITunesSearchApi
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
import retrofit2.Response

sealed interface ArtworkLookupResult {
    data class Success(val localPath: String, val source: ArtworkSource) : ArtworkLookupResult
    data object AlreadyPresent : ArtworkLookupResult
    data object NotFound : ArtworkLookupResult
    data object AmbiguousMatch : ArtworkLookupResult
    data class NetworkError(val message: String) : ArtworkLookupResult
}

object ArtworkLookupPolicy {
    fun isRetryableHttpCode(code: Int): Boolean =
        code == 429 || code == 503 || code == 500 || code == 502 || code == 504

    fun computeBackoffMs(attempt: Int, retryAfterHeader: String? = null): Long {
        val headerSeconds = retryAfterHeader?.trim()?.toLongOrNull()
        if (headerSeconds != null && headerSeconds > 0L) {
            return (headerSeconds * 1000L).coerceAtMost(8_000L)
        }
        return when (attempt) {
            0 -> 1_200L
            1 -> 2_400L
            else -> 4_000L
        }
    }

    fun shouldProtectArtwork(source: ArtworkSource, localFileExists: Boolean): Boolean {
        if (!localFileExists) return false
        return source == ArtworkSource.CUSTOM || source == ArtworkSource.EMBEDDED
    }

    fun upgradeITunesArtworkUrl(url: String?): String? {
        if (url.isNullOrBlank()) return null
        return url
            .replace("http://", "https://")
            .replace("100x100bb", "600x600bb")
            .replace("60x60bb", "600x600bb")
            .replace("100x100", "600x600")
    }

    fun similarityMatch(a: String, b: String): Boolean {
        val normA = a.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        val normB = b.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")
        if (normA.isEmpty() || normB.isEmpty()) return false
        return normA == normB || normA.contains(normB) || normB.contains(normA)
    }

    fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}

class ArtworkRepository(
    private val context: Context,
    private val trackDao: TrackDao,
    private val artworkDao: ArtworkDao,
    private val musicBrainzApi: MusicBrainzApi,
    private val coverArtArchiveApi: CoverArtArchiveApi,
    private val iTunesSearchApi: ITunesSearchApi,
    private val deezerSearchApi: DeezerSearchApi,
    private val okHttpClient: OkHttpClient
) {
    private val artworkDir: File by lazy {
        File(context.filesDir, "artwork_cache").apply { mkdirs() }
    }
    private val rateLimitMutex = Mutex()
    private val inFlightMutex = Mutex()
    private val inFlightKeys = mutableSetOf<String>()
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
                    track.artworkSource == ArtworkSource.CUSTOM ||
                    track.artworkSource == ArtworkSource.COVER_ART_ARCHIVE
            )
        )
        extracted
    }

    suspend fun saveCustomArtwork(trackId: Long, sourceUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val track = trackDao.getTrackById(trackId)
                ?: throw IllegalStateException("Morceau introuvable")

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: throw IllegalStateException("Impossible d'ouvrir l'image sélectionnée")

            if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
                throw IllegalStateException("Format d'image invalide")
            }

            val sampleSize = ArtworkLookupPolicy.calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                1024,
                1024
            )
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: throw IllegalStateException("Impossible de décoder l'image")

            val orientation = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                runCatching {
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
            } ?: ExifInterface.ORIENTATION_NORMAL

            val finalBitmap = rotateBitmapIfNeeded(rawBitmap, orientation)

            // Delete old custom covers for this track before writing the new one
            deleteCustomFilesForTrack(trackId)

            val targetFile = File(artworkDir, "custom_${trackId}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(targetFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (finalBitmap !== rawBitmap) {
                rawBitmap.recycle()
            }
            finalBitmap.recycle()

            val colors = ColorExtractor.extractFromFile(targetFile.absolutePath)
            artworkDao.saveArtwork(
                ArtworkCacheEntity(
                    cacheKey = "track_${track.id}_${targetFile.name}",
                    localFilePath = targetFile.absolutePath,
                    source = ArtworkSource.CUSTOM.name,
                    dominantColor = colors.dominant.toArgb(),
                    accentColor = colors.accent.toArgb(),
                    secondaryColor = colors.secondary.toArgb(),
                    redistributionAllowed = true
                )
            )
            trackDao.updateArtwork(
                trackId = trackId,
                path = targetFile.absolutePath,
                uri = track.artworkUri,
                source = ArtworkSource.CUSTOM.name
            )
            targetFile.absolutePath
        }
    }

    suspend fun removeCustomArtwork(trackId: Long): Result<ArtworkSource> = withContext(Dispatchers.IO) {
        runCatching {
            val track = trackDao.getTrackById(trackId)
                ?: throw IllegalStateException("Morceau introuvable")

            deleteCustomFilesForTrack(trackId)

            // Restore embedded artwork if the audio file contains one
            val embeddedFile = extractAndCacheEmbeddedArt(
                context = context,
                artworkCacheDir = artworkDir,
                contentUri = Uri.parse(track.contentUri),
                albumId = track.albumId,
                trackId = track.id
            )

            if (embeddedFile != null && embeddedFile.exists()) {
                val colors = ColorExtractor.extractFromFile(embeddedFile.absolutePath)
                artworkDao.saveArtwork(
                    ArtworkCacheEntity(
                        cacheKey = "track_${track.id}_${embeddedFile.name}",
                        localFilePath = embeddedFile.absolutePath,
                        source = ArtworkSource.EMBEDDED.name,
                        dominantColor = colors.dominant.toArgb(),
                        accentColor = colors.accent.toArgb(),
                        secondaryColor = colors.secondary.toArgb(),
                        redistributionAllowed = true
                    )
                )
                trackDao.updateArtwork(
                    trackId = trackId,
                    path = embeddedFile.absolutePath,
                    uri = track.artworkUri,
                    source = ArtworkSource.EMBEDDED.name
                )
                ArtworkSource.EMBEDDED
            } else {
                trackDao.clearArtwork(trackId)
                ArtworkSource.NONE
            }
        }
    }

    private fun deleteCustomFilesForTrack(trackId: Long) {
        artworkDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("custom_${trackId}_")) {
                file.delete()
            }
        }
    }

    private fun rotateBitmapIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    suspend fun fetchMissingArtworkIfNeeded(
        track: Track,
        forceRefresh: Boolean = false
    ): ArtworkLookupResult = withContext(Dispatchers.IO) {
        val existingValid = track.artworkPath?.takeIf { File(it).exists() }
        // Priority 1: Always protect custom user covers and embedded covers
        if (ArtworkLookupPolicy.shouldProtectArtwork(track.artworkSource, existingValid != null)) {
            return@withContext ArtworkLookupResult.AlreadyPresent
        }
        if (!forceRefresh && existingValid != null) {
            return@withContext ArtworkLookupResult.AlreadyPresent
        }

        val hasKnownArtist = !track.artist.equals("Artiste inconnu", ignoreCase = true) && track.artist.isNotBlank()
        val hasKnownAlbum = !track.album.equals("Album inconnu", ignoreCase = true) && track.album.isNotBlank()
        val hasKnownTitle = !track.title.equals("Titre inconnu", ignoreCase = true) && track.title.isNotBlank()
        if (!hasKnownArtist || (!hasKnownAlbum && !hasKnownTitle)) {
            return@withContext ArtworkLookupResult.NotFound
        }

        val dedupKey = if (hasKnownAlbum && track.albumId > 0L) {
            "album_${track.albumId}"
        } else {
            "track_${track.id}"
        }

        val acquired = inFlightMutex.withLock {
            if (dedupKey in inFlightKeys) false
            else {
                inFlightKeys.add(dedupKey)
                true
            }
        }
        if (!acquired) {
            return@withContext ArtworkLookupResult.AlreadyPresent
        }

        try {
            if (!forceRefresh && hasKnownAlbum && track.albumId > 0L) {
                val cachedAlbum = artworkDao.getArtwork(dedupKey)
                if (cachedAlbum?.localFilePath != null && File(cachedAlbum.localFilePath).exists()) {
                    val cachedSource = runCatching { ArtworkSource.valueOf(cachedAlbum.source) }
                        .getOrDefault(ArtworkSource.COVER_ART_ARCHIVE)
                    trackDao.updateArtwork(
                        trackId = track.id,
                        path = cachedAlbum.localFilePath,
                        uri = track.artworkUri,
                        source = cachedSource.name
                    )
                    return@withContext ArtworkLookupResult.Success(
                        localPath = cachedAlbum.localFilePath,
                        source = cachedSource
                    )
                }
            }

            // Source 1: iTunes Search API (fast, reliable, no HTTP 503 bursts)
            fetchFromITunes(track, hasKnownAlbum)?.let { file ->
                persistRemoteArtwork(track, dedupKey, hasKnownAlbum, file, ArtworkSource.ITUNES, null)
                return@withContext ArtworkLookupResult.Success(file.absolutePath, ArtworkSource.ITUNES)
            }

            // Source 2: Deezer Public API (resilient secondary fallback)
            fetchFromDeezer(track, hasKnownAlbum)?.let { file ->
                persistRemoteArtwork(track, dedupKey, hasKnownAlbum, file, ArtworkSource.DEEZER, null)
                return@withContext ArtworkLookupResult.Success(file.absolutePath, ArtworkSource.DEEZER)
            }

            // Source 3: MusicBrainz + Cover Art Archive with rate limiting & HTTP 503/429 retry
            val mbResult = fetchFromMusicBrainzAndCaa(track, hasKnownAlbum)
            if (mbResult is MusicBrainzAttempt.Found) {
                persistRemoteArtwork(
                    track = track,
                    cacheKey = dedupKey,
                    hasKnownAlbum = hasKnownAlbum,
                    targetFile = mbResult.file,
                    source = ArtworkSource.COVER_ART_ARCHIVE,
                    releaseMbid = mbResult.mbid
                )
                return@withContext ArtworkLookupResult.Success(
                    localPath = mbResult.file.absolutePath,
                    source = ArtworkSource.COVER_ART_ARCHIVE
                )
            }

            when (mbResult) {
                is MusicBrainzAttempt.NetworkFailure -> ArtworkLookupResult.NetworkError(mbResult.message)
                MusicBrainzAttempt.Ambiguous -> ArtworkLookupResult.AmbiguousMatch
                MusicBrainzAttempt.NotFound -> ArtworkLookupResult.NotFound
                is MusicBrainzAttempt.Found -> ArtworkLookupResult.NotFound
            }
        } catch (e: Exception) {
            ArtworkLookupResult.NetworkError(e.message ?: "Erreur réseau")
        } finally {
            inFlightMutex.withLock {
                inFlightKeys.remove(dedupKey)
            }
        }
    }

    private suspend fun fetchFromITunes(track: Track, hasKnownAlbum: Boolean): File? {
        return runCatching {
            val response = if (hasKnownAlbum) {
                iTunesSearchApi.searchArtwork(
                    term = "${track.artist} ${track.album}",
                    entity = "album",
                    limit = 8
                )
            } else {
                iTunesSearchApi.searchArtwork(
                    term = "${track.artist} ${track.title}",
                    entity = "song",
                    limit = 8
                )
            }
            if (!response.isSuccessful) return null
            val results = response.body()?.results.orEmpty()
            val match = results.firstOrNull { item ->
                val artistOk = ArtworkLookupPolicy.similarityMatch(item.artistName.orEmpty(), track.artist)
                val targetOk = if (hasKnownAlbum) {
                    ArtworkLookupPolicy.similarityMatch(item.collectionName.orEmpty(), track.album)
                } else {
                    ArtworkLookupPolicy.similarityMatch(item.trackName.orEmpty(), track.title)
                }
                artistOk && targetOk
            } ?: if (hasKnownAlbum) {
                // Retry with song lookup when album tag differs slightly (e.g. Deluxe / Remaster)
                val songResp = iTunesSearchApi.searchArtwork(
                    term = "${track.artist} ${track.title}",
                    entity = "song",
                    limit = 8
                )
                if (!songResp.isSuccessful) return null
                songResp.body()?.results.orEmpty().firstOrNull { item ->
                    ArtworkLookupPolicy.similarityMatch(item.artistName.orEmpty(), track.artist) &&
                        ArtworkLookupPolicy.similarityMatch(item.trackName.orEmpty(), track.title)
                }
            } else null

            val imageUrl = ArtworkLookupPolicy.upgradeITunesArtworkUrl(
                match?.artworkUrl100 ?: match?.artworkUrl60
            ) ?: return null

            val targetFile = File(artworkDir, "itunes_${track.albumId}_${track.id}.jpg")
            if (downloadImage(imageUrl, targetFile)) targetFile else null
        }.getOrNull()
    }

    private suspend fun fetchFromDeezer(track: Track, hasKnownAlbum: Boolean): File? {
        return runCatching {
            val coverUrl: String? = if (hasKnownAlbum) {
                val resp = deezerSearchApi.searchAlbums("${track.artist} ${track.album}")
                if (resp.isSuccessful) {
                    val match = resp.body()?.data.orEmpty().firstOrNull { album ->
                        ArtworkLookupPolicy.similarityMatch(album.artist?.name.orEmpty(), track.artist) &&
                            ArtworkLookupPolicy.similarityMatch(album.title.orEmpty(), track.album)
                    }
                    match?.coverXl ?: match?.coverBig ?: match?.coverMedium
                } else null
            } else null

            val resolvedUrl = coverUrl ?: run {
                val resp = deezerSearchApi.searchTracks("${track.artist} ${track.title}")
                if (!resp.isSuccessful) return null
                val match = resp.body()?.data.orEmpty().firstOrNull { item ->
                    ArtworkLookupPolicy.similarityMatch(item.artist?.name.orEmpty(), track.artist) &&
                        ArtworkLookupPolicy.similarityMatch(item.title.orEmpty(), track.title)
                }
                match?.album?.coverXl ?: match?.album?.coverBig ?: match?.album?.coverMedium
            } ?: return null

            val safeUrl = resolvedUrl.replace("http://", "https://")
            val targetFile = File(artworkDir, "deezer_${track.albumId}_${track.id}.jpg")
            if (downloadImage(safeUrl, targetFile)) targetFile else null
        }.getOrNull()
    }

    private sealed interface MusicBrainzAttempt {
        data class Found(val file: File, val mbid: String) : MusicBrainzAttempt
        data object NotFound : MusicBrainzAttempt
        data object Ambiguous : MusicBrainzAttempt
        data class NetworkFailure(val message: String) : MusicBrainzAttempt
    }

    private suspend fun fetchFromMusicBrainzAndCaa(
        track: Track,
        hasKnownAlbum: Boolean
    ): MusicBrainzAttempt {
        val escapedArtist = track.artist.replace("\"", "")
        val mbid: String? = if (hasKnownAlbum) {
            val escapedAlbum = track.album.replace("\"", "")
            val query = "release:\"$escapedAlbum\" AND artist:\"$escapedArtist\""
            val mbResponse = executeWithMusicBrainzRetry {
                musicBrainzApi.searchReleases(query = query, limit = 5)
            } ?: return MusicBrainzAttempt.NetworkFailure("MusicBrainz indisponible")

            if (!mbResponse.isSuccessful) {
                return MusicBrainzAttempt.NetworkFailure("MusicBrainz HTTP ${mbResponse.code()}")
            }
            val releases = mbResponse.body()?.releases.orEmpty()
            if (releases.isEmpty()) return MusicBrainzAttempt.NotFound

            val bestMatch = releases.firstOrNull { release ->
                val scoreOk = (release.score ?: 0) >= 80
                val titleMatch = ArtworkLookupPolicy.similarityMatch(release.title.orEmpty(), track.album)
                val artistMatch = release.artistCredit.any {
                    ArtworkLookupPolicy.similarityMatch(it.name.orEmpty(), track.artist)
                }
                scoreOk && titleMatch && artistMatch
            } ?: return MusicBrainzAttempt.Ambiguous
            bestMatch.id
        } else {
            val escapedTitle = track.title.replace("\"", "")
            val query = "recording:\"$escapedTitle\" AND artist:\"$escapedArtist\""
            val recResponse = executeWithMusicBrainzRetry {
                musicBrainzApi.searchRecordings(query = query, limit = 5)
            } ?: return MusicBrainzAttempt.NetworkFailure("MusicBrainz indisponible")

            if (!recResponse.isSuccessful) {
                return MusicBrainzAttempt.NetworkFailure("MusicBrainz HTTP ${recResponse.code()}")
            }
            val recordings = recResponse.body()?.recordings.orEmpty()
            val bestRec = recordings.firstOrNull { rec ->
                val scoreOk = (rec.score ?: 0) >= 82
                val titleMatch = ArtworkLookupPolicy.similarityMatch(rec.title.orEmpty(), track.title)
                val artistMatch = rec.artistCredit.any {
                    ArtworkLookupPolicy.similarityMatch(it.name.orEmpty(), track.artist)
                }
                scoreOk && titleMatch && artistMatch && rec.releases.isNotEmpty()
            } ?: return MusicBrainzAttempt.NotFound
            bestRec.releases.firstOrNull()?.id
        }

        if (mbid.isNullOrBlank()) return MusicBrainzAttempt.NotFound

        val caaResponse = executeWithRetry(maxAttempts = 2) {
            coverArtArchiveApi.getReleaseArtwork(mbid)
        } ?: return MusicBrainzAttempt.NetworkFailure("Cover Art Archive indisponible")

        if (!caaResponse.isSuccessful) return MusicBrainzAttempt.NotFound

        val images = caaResponse.body()?.images.orEmpty()
        val frontImage = images.firstOrNull { it.front } ?: images.firstOrNull()
            ?: return MusicBrainzAttempt.NotFound

        val imageUrl = frontImage.thumbnails?.size500
            ?: frontImage.thumbnails?.large
            ?: frontImage.thumbnails?.size1200
            ?: frontImage.image
            ?: return MusicBrainzAttempt.NotFound

        val safeUrl = imageUrl.replace("http://", "https://")
        val targetFile = File(artworkDir, "caa_${track.albumId}_${mbid.take(8)}.jpg")
        return if (downloadImage(safeUrl, targetFile)) {
            MusicBrainzAttempt.Found(targetFile, mbid)
        } else {
            MusicBrainzAttempt.NetworkFailure("Téléchargement Cover Art Archive échoué")
        }
    }

    private suspend fun <T> executeWithMusicBrainzRetry(
        maxAttempts: Int = 3,
        block: suspend () -> Response<T>
    ): Response<T>? {
        var lastResponse: Response<T>? = null
        for (attempt in 0 until maxAttempts) {
            val response = runCatching {
                rateLimitMutex.withLock {
                    val elapsed = System.currentTimeMillis() - lastMusicBrainzCallMs
                    if (elapsed < 1_150L) {
                        delay(1_150L - elapsed)
                    }
                    lastMusicBrainzCallMs = System.currentTimeMillis()
                    block()
                }
            }.getOrNull() ?: return null

            lastResponse = response
            if (!ArtworkLookupPolicy.isRetryableHttpCode(response.code()) || attempt == maxAttempts - 1) {
                return response
            }
            val waitMs = ArtworkLookupPolicy.computeBackoffMs(
                attempt = attempt,
                retryAfterHeader = response.headers()["Retry-After"]
            )
            delay(waitMs)
        }
        return lastResponse
    }

    private suspend fun <T> executeWithRetry(
        maxAttempts: Int = 2,
        block: suspend () -> Response<T>
    ): Response<T>? {
        var lastResponse: Response<T>? = null
        for (attempt in 0 until maxAttempts) {
            val response = runCatching { block() }.getOrNull() ?: return null
            lastResponse = response
            if (!ArtworkLookupPolicy.isRetryableHttpCode(response.code()) || attempt == maxAttempts - 1) {
                return response
            }
            delay(ArtworkLookupPolicy.computeBackoffMs(attempt, response.headers()["Retry-After"]))
        }
        return lastResponse
    }

    private suspend fun persistRemoteArtwork(
        track: Track,
        cacheKey: String,
        hasKnownAlbum: Boolean,
        targetFile: File,
        source: ArtworkSource,
        releaseMbid: String?
    ) {
        val colors = ColorExtractor.extractFromFile(targetFile.absolutePath)
        artworkDao.saveArtwork(
            ArtworkCacheEntity(
                cacheKey = cacheKey,
                localFilePath = targetFile.absolutePath,
                source = source.name,
                releaseMbid = releaseMbid,
                dominantColor = colors.dominant.toArgb(),
                accentColor = colors.accent.toArgb(),
                secondaryColor = colors.secondary.toArgb(),
                redistributionAllowed = source == ArtworkSource.COVER_ART_ARCHIVE
            )
        )
        // Re-check DB to guarantee we never overwrite a CUSTOM cover created concurrently
        val freshTrack = trackDao.getTrackById(track.id)
        if (freshTrack?.artworkSource == ArtworkSource.CUSTOM.name &&
            freshTrack.artworkPath?.let { File(it).exists() } == true
        ) {
            return
        }
        trackDao.updateArtwork(
            trackId = track.id,
            path = targetFile.absolutePath,
            uri = track.artworkUri,
            source = source.name
        )
        if (hasKnownAlbum && track.albumId > 0L) {
            trackDao.updateMissingAlbumArtwork(
                albumId = track.albumId,
                path = targetFile.absolutePath,
                source = source.name
            )
        }
    }

    private fun downloadImage(url: String, targetFile: File): Boolean {
        val request = Request.Builder().url(url).build()
        return runCatching {
            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                val bytes = response.body?.bytes() ?: return false
                if (bytes.isEmpty()) return false
                FileOutputStream(targetFile).use { it.write(bytes) }
                true
            }
        }.getOrDefault(false)
    }

    fun getCacheSizeBytes(): Long {
        return artworkDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearRemoteArtworkCache() = withContext(Dispatchers.IO) {
        artworkDir.listFiles()?.forEach { file ->
            if (file.name.startsWith("caa_") ||
                file.name.startsWith("itunes_") ||
                file.name.startsWith("deezer_")
            ) {
                file.delete()
            }
        }
        artworkDao.clearAll()
    }

    companion object {
        fun extractAndCacheEmbeddedArt(
            context: Context,
            artworkCacheDir: File,
            contentUri: Uri,
            albumId: Long,
            trackId: Long
        ): File? {
            val targetFile = File(artworkCacheDir, "embedded_${albumId}_${trackId}.jpg")
            if (targetFile.exists() && targetFile.length() > 0L) {
                return targetFile
            }

            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(context, contentUri)
                val embeddedBytes = retriever.embeddedPicture ?: return null
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(embeddedBytes, 0, embeddedBytes.size, options)
                if (options.outWidth <= 0 || options.outHeight <= 0) return null

                val sampleSize = ArtworkLookupPolicy.calculateInSampleSize(
                    options.outWidth,
                    options.outHeight,
                    720,
                    720
                )
                val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val bitmap = BitmapFactory.decodeByteArray(
                    embeddedBytes,
                    0,
                    embeddedBytes.size,
                    decodeOptions
                ) ?: return null
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
                bitmap.recycle()
                targetFile
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
