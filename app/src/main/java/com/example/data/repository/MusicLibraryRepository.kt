package com.example.data.repository

import com.example.core.model.Album
import com.example.core.model.Artist
import com.example.core.model.FolderGroup
import com.example.core.model.ListenHistoryItem
import com.example.core.model.Playlist
import com.example.core.model.StatsPeriod
import com.example.core.model.TopAlbumStat
import com.example.core.model.TopArtistStat
import com.example.core.model.TopTrackStat
import com.example.core.model.Track
import com.example.data.local.db.ListenHistoryEntity
import com.example.data.local.db.PlaylistDao
import com.example.data.local.db.PlaylistEntity
import com.example.data.local.db.StatsDao
import com.example.data.local.db.TrackDao
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MusicLibraryRepository(
    private val trackDao: TrackDao,
    private val playlistDao: PlaylistDao
) {
    val allTracks: Flow<List<Track>> = trackDao.observeAvailableTracks().map { list ->
        list.map { it.toDomain() }
    }

    val favorites: Flow<List<Track>> = trackDao.observeFavorites().map { list ->
        list.map { it.toDomain() }
    }

    val recentlyPlayed: Flow<List<Track>> = trackDao.observeRecentlyPlayed(15).map { list ->
        list.map { it.toDomain() }
    }

    val mostPlayed: Flow<List<Track>> = trackDao.observeMostPlayed(15).map { list ->
        list.map { it.toDomain() }
    }

    val albums: Flow<List<Album>> = allTracks.map { tracks ->
        tracks.groupBy { it.albumId to it.album }
            .map { (key, group) ->
                Album(
                    albumId = key.first,
                    name = key.second,
                    artist = group.first().artist,
                    trackCount = group.size,
                    totalDurationMs = group.sumOf { it.durationMs },
                    year = group.maxOfOrNull { it.year } ?: 0,
                    artworkPath = group.firstNotNullOfOrNull { it.artworkPath },
                    artworkUri = group.firstNotNullOfOrNull { it.artworkUri }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val artists: Flow<List<Artist>> = allTracks.map { tracks ->
        tracks.groupBy { it.artist }
            .map { (artistName, group) ->
                Artist(
                    name = artistName,
                    trackCount = group.size,
                    albumCount = group.map { it.album }.distinct().size,
                    artworkPath = group.firstNotNullOfOrNull { it.artworkPath },
                    artworkUri = group.firstNotNullOfOrNull { it.artworkUri }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val folders: Flow<List<FolderGroup>> = allTracks.map { tracks ->
        tracks.groupBy { File(it.filePath).parent ?: it.folderName }
            .map { (folderPath, group) ->
                FolderGroup(
                    folderName = group.first().folderName,
                    folderPath = folderPath,
                    trackCount = group.size,
                    totalDurationMs = group.sumOf { it.durationMs }
                )
            }
            .sortedBy { it.folderName.lowercase() }
    }

    val playlists: Flow<List<Playlist>> = playlistDao.observePlaylists().map { rows ->
        rows.map {
            Playlist(
                id = it.id,
                name = it.name,
                createdAtMs = it.createdAtMs,
                trackCount = it.trackCount,
                coverPath = it.coverPath
            )
        }
    }

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> {
        return playlistDao.observePlaylistTracks(playlistId).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun observeTrack(trackId: Long): Flow<Track?> {
        return trackDao.observeTrackById(trackId).map { it?.toDomain() }
    }

    suspend fun getTrackById(trackId: Long): Track? = trackDao.getTrackById(trackId)?.toDomain()

    suspend fun toggleFavorite(trackId: Long, isFavorite: Boolean) {
        trackDao.setFavorite(trackId, isFavorite)
    }

    suspend fun updateTrackMetadata(
        trackId: Long,
        title: String,
        artist: String,
        album: String,
        year: Int,
        trackNumber: Int
    ) {
        trackDao.updateMetadata(trackId, title, artist, album, year, trackNumber)
    }

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.createPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        playlistDao.renamePlaylist(playlistId, name.trim())
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylistWithTracks(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        playlistDao.addTrackToPlaylist(playlistId, trackId)
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        playlistDao.removeTrackFromPlaylist(playlistId, trackId)
    }
}

class StatsRepository(
    private val statsDao: StatsDao,
    private val trackDao: TrackDao
) {
    private fun sinceMsFor(period: StatsPeriod): Long {
        val now = System.currentTimeMillis()
        return when (period) {
            StatsPeriod.SEVEN_DAYS -> now - 7L * 24 * 60 * 60 * 1000
            StatsPeriod.THIRTY_DAYS -> now - 30L * 24 * 60 * 60 * 1000
            StatsPeriod.ALL_TIME -> 0L
        }
    }

    suspend fun recordQualifiedPlay(track: Track, listenedMs: Long) {
        val thresholdMs = if (track.durationMs in 1..29_999L) {
            (track.durationMs * 0.85f).toLong().coerceAtLeast(3_000L)
        } else {
            30_000L
        }
        if (listenedMs < thresholdMs) return

        val now = System.currentTimeMillis()
        statsDao.insertHistory(
            ListenHistoryEntity(
                trackId = track.id,
                trackTitle = track.title,
                artistName = track.artist,
                albumName = track.album,
                playedAtMs = now,
                listenedMs = listenedMs,
                artworkPath = track.artworkPath
            )
        )
        trackDao.incrementPlayStats(track.id, listenedMs, now)
    }

    fun observeRecentHistory(limit: Int = 50): Flow<List<ListenHistoryItem>> {
        return statsDao.observeRecentHistory(limit).map { rows ->
            rows.map {
                ListenHistoryItem(
                    id = it.id,
                    trackId = it.trackId,
                    title = it.trackTitle,
                    artist = it.artistName,
                    album = it.albumName,
                    playedAtMs = it.playedAtMs,
                    listenedMs = it.listenedMs
                )
            }
        }
    }

    fun observeTotalListenMs(period: StatsPeriod): Flow<Long> =
        statsDao.observeTotalListenMsSince(sinceMsFor(period))

    fun observeTotalPlays(period: StatsPeriod): Flow<Int> =
        statsDao.observeTotalPlaysSince(sinceMsFor(period))

    fun observeTopTracks(period: StatsPeriod): Flow<List<TopTrackStat>> =
        statsDao.observeTopTracksSince(sinceMsFor(period)).map { rows ->
            rows.map {
                TopTrackStat(
                    trackId = it.trackId,
                    title = it.title,
                    artist = it.artist,
                    album = it.album,
                    playCount = it.playCount,
                    totalListenMs = it.totalListenMs,
                    artworkPath = it.artworkPath
                )
            }
        }

    fun observeTopArtists(period: StatsPeriod): Flow<List<TopArtistStat>> =
        statsDao.observeTopArtistsSince(sinceMsFor(period)).map { rows ->
            rows.map {
                TopArtistStat(
                    artist = it.artist,
                    playCount = it.playCount,
                    totalListenMs = it.totalListenMs
                )
            }
        }

    fun observeTopAlbums(period: StatsPeriod): Flow<List<TopAlbumStat>> =
        statsDao.observeTopAlbumsSince(sinceMsFor(period)).map { rows ->
            rows.map {
                TopAlbumStat(
                    album = it.album,
                    artist = it.artist,
                    playCount = it.playCount,
                    totalListenMs = it.totalListenMs,
                    artworkPath = it.artworkPath
                )
            }
        }
}
