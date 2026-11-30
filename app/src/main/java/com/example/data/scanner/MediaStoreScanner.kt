package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.core.model.ArtworkSource
import com.example.data.local.db.TrackDao
import com.example.data.local.db.TrackEntity
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ScanResult(
    val totalFound: Int,
    val newlyAdded: Int,
    val markedUnavailable: Int
)

class MediaStoreScanner(
    private val context: Context,
    private val trackDao: TrackDao
) {
    private val artworkCacheDir: File by lazy {
        File(context.filesDir, "artwork_cache").apply { mkdirs() }
    }

    suspend fun scanLibrary(): ScanResult = withContext(Dispatchers.IO) {
        val existingTracks = trackDao.getAllTracksOnce().associateBy { it.id }
        val discoveredIds = mutableSetOf<Long>()
        val tracksToUpsert = mutableListOf<TrackEntity>()
        var newlyAdded = 0

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.DATA)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.IS_MUSIC)
            add(MediaStore.Audio.Media.IS_RINGTONE)
            add(MediaStore.Audio.Media.IS_ALARM)
            add(MediaStore.Audio.Media.IS_NOTIFICATION)
            add(MediaStore.Audio.Media.IS_PODCAST)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.IS_AUDIOBOOK)
            }
        }.toTypedArray()

        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
            val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val trackNumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC)
            val isRingtoneCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_RINGTONE)
            val isAlarmCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_ALARM)
            val isNotifCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_NOTIFICATION)
            val isPodcastCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_PODCAST)
            val isAudiobookCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.IS_AUDIOBOOK)
            } else {
                -1
            }

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val rawTitle = cursor.getString(titleCol).orEmpty()
                val rawArtist = cursor.getString(artistCol).orEmpty()
                val rawAlbum = cursor.getString(albumCol).orEmpty()
                val albumId = cursor.getLong(albumIdCol)
                val duration = cursor.getLong(durationCol)
                val filePath = cursor.getString(dataCol).orEmpty()
                val displayName = cursor.getString(displayNameCol).orEmpty()
                val mimeType = cursor.getString(mimeCol).orEmpty()
                val sizeBytes = cursor.getLong(sizeCol)
                val dateAdded = cursor.getLong(dateAddedCol)
                val dateModified = cursor.getLong(dateModCol)
                val trackNum = cursor.getInt(trackNumCol)
                val year = cursor.getInt(yearCol)

                val candidate = AudioCandidate(
                    filePath = filePath,
                    displayName = displayName,
                    title = rawTitle,
                    artist = rawArtist,
                    mimeType = mimeType,
                    durationMs = duration,
                    sizeBytes = sizeBytes,
                    isMusicFlag = cursor.getInt(isMusicCol) != 0,
                    isRingtoneFlag = cursor.getInt(isRingtoneCol) != 0,
                    isAlarmFlag = cursor.getInt(isAlarmCol) != 0,
                    isNotificationFlag = cursor.getInt(isNotifCol) != 0,
                    isPodcastFlag = cursor.getInt(isPodcastCol) != 0,
                    isAudiobookFlag = isAudiobookCol >= 0 && cursor.getInt(isAudiobookCol) != 0
                )

                if (!AudioClassifier.isMusicTrack(candidate)) continue

                discoveredIds.add(id)
                val contentUri = ContentUris.withAppendedId(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    id
                )
                val cleanTitle = rawTitle.takeIf { it.isNotBlank() }
                    ?: displayName.substringBeforeLast('.').ifBlank { "Titre inconnu" }
                val cleanArtist = rawArtist.takeIf {
                    it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                } ?: "Artiste inconnu"
                val cleanAlbum = rawAlbum.takeIf {
                    it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true)
                } ?: "Album inconnu"
                val folderName = File(filePath).parentFile?.name?.ifBlank { "Musique" } ?: "Musique"

                val existing = existingTracks[id]
                if (existing == null) {
                    newlyAdded++
                }

                var artworkPath = existing?.artworkPath?.takeIf { File(it).exists() }
                var artworkSource = existing?.artworkSource ?: ArtworkSource.NONE.name
                val albumArtUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    albumId
                ).toString()

                if (artworkPath == null) {
                    val embeddedFile = extractAndCacheEmbeddedArt(contentUri, albumId, id)
                    if (embeddedFile != null) {
                        artworkPath = embeddedFile.absolutePath
                        artworkSource = ArtworkSource.EMBEDDED.name
                    }
                }

                tracksToUpsert.add(
                    TrackEntity(
                        id = id,
                        title = cleanTitle,
                        artist = cleanArtist,
                        album = cleanAlbum,
                        albumId = albumId,
                        durationMs = duration,
                        contentUri = contentUri.toString(),
                        filePath = filePath,
                        folderName = folderName,
                        mimeType = mimeType,
                        sizeBytes = sizeBytes,
                        dateAddedSec = dateAdded,
                        dateModifiedSec = dateModified,
                        trackNumber = trackNum,
                        year = year,
                        isFavorite = existing?.isFavorite ?: false,
                        playCount = existing?.playCount ?: 0,
                        totalListenMs = existing?.totalListenMs ?: 0L,
                        lastPlayedAtMs = existing?.lastPlayedAtMs ?: 0L,
                        artworkPath = artworkPath,
                        artworkUri = existing?.artworkUri ?: albumArtUri,
                        artworkSource = artworkSource,
                        customLyricsOffsetMs = existing?.customLyricsOffsetMs ?: 0L,
                        isAvailable = true
                    )
                )
            }
        }

        if (tracksToUpsert.isNotEmpty()) {
            trackDao.upsertAll(tracksToUpsert)
        }

        // Mark missing/deleted/moved tracks unavailable WITHOUT deleting favorites, playlists, or history
        val missingIds = existingTracks.values
            .filter { it.isAvailable && it.id !in discoveredIds }
            .map { it.id }

        if (missingIds.isNotEmpty()) {
            trackDao.markUnavailable(missingIds)
        }

        ScanResult(
            totalFound = tracksToUpsert.size,
            newlyAdded = newlyAdded,
            markedUnavailable = missingIds.size
        )
    }

    private fun extractAndCacheEmbeddedArt(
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

            val sampleSize = calculateInSampleSize(options.outWidth, options.outHeight, 720, 720)
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = BitmapFactory.decodeByteArray(embeddedBytes, 0, embeddedBytes.size, decodeOptions)
                ?: return null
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

    private fun calculateInSampleSize(width: Int, height: Int, reqWidth: Int, reqHeight: Int): Int {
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
