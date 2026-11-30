package com.example.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.core.model.ArtworkSource
import com.example.core.model.Track

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["albumId"]),
        Index(value = ["artist"]),
        Index(value = ["isAvailable"])
    ]
)
data class TrackEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: String,
    val filePath: String,
    val folderName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val dateModifiedSec: Long,
    val trackNumber: Int,
    val year: Int,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val totalListenMs: Long = 0L,
    val lastPlayedAtMs: Long = 0L,
    val artworkPath: String? = null,
    val artworkUri: String? = null,
    val artworkSource: String = ArtworkSource.NONE.name,
    val customLyricsOffsetMs: Long = 0L,
    val isAvailable: Boolean = true
) {
    fun toDomain(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        contentUri = contentUri,
        filePath = filePath,
        folderName = folderName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        dateAddedSec = dateAddedSec,
        dateModifiedSec = dateModifiedSec,
        trackNumber = trackNumber,
        year = year,
        isFavorite = isFavorite,
        playCount = playCount,
        totalListenMs = totalListenMs,
        lastPlayedAtMs = lastPlayedAtMs,
        artworkPath = artworkPath,
        artworkUri = artworkUri,
        artworkSource = runCatching { ArtworkSource.valueOf(artworkSource) }.getOrDefault(ArtworkSource.NONE),
        customLyricsOffsetMs = customLyricsOffsetMs,
        isAvailable = isAvailable
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    indices = [Index(value = ["playlistId"]), Index(value = ["trackId"])]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val position: Int,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "listen_history",
    indices = [Index(value = ["trackId"]), Index(value = ["playedAtMs"])]
)
data class ListenHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: Long,
    val trackTitle: String,
    val artistName: String,
    val albumName: String,
    val playedAtMs: Long,
    val listenedMs: Long,
    val artworkPath: String? = null
)

@Entity(tableName = "lyrics_cache")
data class LyricsCacheEntity(
    @PrimaryKey val trackId: Long,
    val provider: String,
    val syncedLrc: String?,
    val plainLyrics: String,
    val offsetMs: Long = 0L,
    val isSynchronized: Boolean = false,
    val redistributionAllowed: Boolean = true,
    val attribution: String = "",
    val externalUrl: String? = null,
    val fetchedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "artwork_cache")
data class ArtworkCacheEntity(
    @PrimaryKey val cacheKey: String,
    val localFilePath: String?,
    val source: String,
    val releaseMbid: String? = null,
    val dominantColor: Int? = null,
    val accentColor: Int? = null,
    val secondaryColor: Int? = null,
    val redistributionAllowed: Boolean = true,
    val fetchedAtMs: Long = System.currentTimeMillis()
)
