package com.example.core.model

import androidx.compose.ui.graphics.Color

enum class ArtworkSource {
    CUSTOM,
    EMBEDDED,
    COVER_ART_ARCHIVE,
    ITUNES,
    DEEZER,
    NONE
}

data class Track(
    val id: Long,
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
    val artworkSource: ArtworkSource = ArtworkSource.NONE,
    val customLyricsOffsetMs: Long = 0L,
    val isAvailable: Boolean = true
)

data class TrackMetadataEdit(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val year: String,
    val trackNumber: String,
    val artworkUri: String? = null
)

data class Album(
    val albumId: Long,
    val name: String,
    val artist: String,
    val trackCount: Int,
    val totalDurationMs: Long,
    val year: Int,
    val artworkPath: String? = null,
    val artworkUri: String? = null
)

data class Artist(
    val name: String,
    val trackCount: Int,
    val albumCount: Int,
    val artworkPath: String? = null,
    val artworkUri: String? = null
)

data class FolderGroup(
    val folderName: String,
    val folderPath: String,
    val trackCount: Int,
    val totalDurationMs: Long
)

data class Playlist(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val trackCount: Int = 0,
    val coverPath: String? = null
)

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class LyricsContent(
    val trackId: Long,
    val provider: String,
    val isSynchronized: Boolean,
    val lines: List<LyricLine>,
    val plainText: String,
    val offsetMs: Long = 0L,
    val redistributionAllowed: Boolean = true,
    val attribution: String = "",
    val externalUrl: String? = null
)

data class ExtractedColors(
    val dominant: Color,
    val accent: Color,
    val secondary: Color,
    val isFallback: Boolean = false
)

enum class StatsPeriod(val label: String) {
    SEVEN_DAYS("7 jours"),
    THIRTY_DAYS("30 jours"),
    ALL_TIME("Tout")
}

data class TopTrackStat(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val playCount: Int,
    val totalListenMs: Long,
    val artworkPath: String?
)

data class TopArtistStat(
    val artist: String,
    val playCount: Int,
    val totalListenMs: Long
)

data class TopAlbumStat(
    val album: String,
    val artist: String,
    val playCount: Int,
    val totalListenMs: Long,
    val artworkPath: String?
)

data class ListenHistoryItem(
    val id: Long,
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val playedAtMs: Long,
    val listenedMs: Long
)

enum class LibrarySortOption(val label: String) {
    TITLE("Titre"),
    ARTIST("Artiste"),
    DATE_ADDED("Récemment ajouté"),
    DURATION("Durée"),
    PLAY_COUNT("Plus écoutés")
}

enum class RepeatModeOption(val label: String) {
    OFF("Désactivé"),
    ALL("Tout répéter"),
    ONE("Répéter un titre")
}
