package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

data class PlaylistSummaryRow(
    val id: Long,
    val name: String,
    val createdAtMs: Long,
    val trackCount: Int,
    val coverPath: String?
)

data class TopTrackRow(
    val trackId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val playCount: Int,
    val totalListenMs: Long,
    val artworkPath: String?
)

data class TopArtistRow(
    val artist: String,
    val playCount: Int,
    val totalListenMs: Long
)

data class TopAlbumRow(
    val album: String,
    val artist: String,
    val playCount: Int,
    val totalListenMs: Long,
    val artworkPath: String?
)

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isAvailable = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeAvailableTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavorites(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND lastPlayedAtMs > 0 ORDER BY lastPlayedAtMs DESC LIMIT :limit")
    fun observeRecentlyPlayed(limit: Int = 15): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND playCount > 0 ORDER BY playCount DESC, totalListenMs DESC LIMIT :limit")
    fun observeMostPlayed(limit: Int = 15): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id")
    suspend fun getTrackById(id: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE id = :id")
    fun observeTrackById(id: Long): Flow<TrackEntity?>

    @Query("SELECT * FROM tracks WHERE isAvailable = 1 AND (artworkPath IS NULL OR artworkPath = '') AND artworkSource != 'CUSTOM'")
    suspend fun getTracksMissingArtwork(): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isAvailable = 0 WHERE id IN (:ids)")
    suspend fun markUnavailable(ids: List<Long>)

    @Query("UPDATE tracks SET isFavorite = :isFavorite WHERE id = :trackId")
    suspend fun setFavorite(trackId: Long, isFavorite: Boolean)

    @Query("UPDATE tracks SET title = :title, artist = :artist, album = :album, year = :year, trackNumber = :trackNumber WHERE id = :trackId")
    suspend fun updateMetadata(
        trackId: Long,
        title: String,
        artist: String,
        album: String,
        year: Int,
        trackNumber: Int
    )

    @Query("UPDATE tracks SET artworkPath = :path, artworkUri = :uri, artworkSource = :source WHERE id = :trackId")
    suspend fun updateArtwork(trackId: Long, path: String?, uri: String?, source: String)

    @Query("UPDATE tracks SET artworkPath = :path, artworkSource = :source WHERE albumId = :albumId AND (artworkPath IS NULL OR artworkPath = '') AND artworkSource != 'CUSTOM'")
    suspend fun updateMissingAlbumArtwork(albumId: Long, path: String?, source: String)

    @Query("UPDATE tracks SET artworkPath = NULL, artworkSource = 'NONE' WHERE id = :trackId")
    suspend fun clearArtwork(trackId: Long)

    @Query("UPDATE tracks SET customLyricsOffsetMs = :offsetMs WHERE id = :trackId")
    suspend fun updateLyricsOffset(trackId: Long, offsetMs: Long)

    @Query("UPDATE tracks SET playCount = playCount + 1, totalListenMs = totalListenMs + :listenedMs, lastPlayedAtMs = :playedAtMs WHERE id = :trackId")
    suspend fun incrementPlayStats(trackId: Long, listenedMs: Long, playedAtMs: Long)
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.createdAtMs,
               COUNT(t.id) AS trackCount,
               (SELECT t2.artworkPath FROM playlist_tracks pt2
                INNER JOIN tracks t2 ON pt2.trackId = t2.id
                WHERE pt2.playlistId = p.id AND t2.artworkPath IS NOT NULL
                ORDER BY pt2.position ASC LIMIT 1) AS coverPath
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        LEFT JOIN tracks t ON pt.trackId = t.id AND t.isAvailable = 1
        GROUP BY p.id
        ORDER BY p.createdAtMs DESC
        """
    )
    fun observePlaylists(): Flow<List<PlaylistSummaryRow>>

    @Query(
        """
        SELECT t.* FROM tracks t
        INNER JOIN playlist_tracks pt ON t.id = pt.trackId
        WHERE pt.playlistId = :playlistId AND t.isAvailable = 1
        ORDER BY pt.position ASC
        """
    )
    fun observePlaylistTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun createPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, name: String)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(crossRef: PlaylistTrackCrossRef)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)

    @Transaction
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        val pos = nextPosition(playlistId)
        insertPlaylistTrack(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId, position = pos))
    }

    @Transaction
    suspend fun deletePlaylistWithTracks(playlistId: Long) {
        clearPlaylistTracks(playlistId)
        deletePlaylist(playlistId)
    }
}

@Dao
interface StatsDao {
    @Insert
    suspend fun insertHistory(entry: ListenHistoryEntity)

    @Query("SELECT * FROM listen_history ORDER BY playedAtMs DESC LIMIT :limit")
    fun observeRecentHistory(limit: Int = 50): Flow<List<ListenHistoryEntity>>

    @Query("SELECT COALESCE(SUM(listenedMs), 0) FROM listen_history WHERE playedAtMs >= :sinceMs")
    fun observeTotalListenMsSince(sinceMs: Long): Flow<Long>

    @Query("SELECT COUNT(*) FROM listen_history WHERE playedAtMs >= :sinceMs")
    fun observeTotalPlaysSince(sinceMs: Long): Flow<Int>

    @Query(
        """
        SELECT lh.trackId, lh.trackTitle AS title, lh.artistName AS artist, lh.albumName AS album,
               COUNT(*) AS playCount, SUM(lh.listenedMs) AS totalListenMs,
               COALESCE(t.artworkPath, lh.artworkPath) AS artworkPath
        FROM listen_history lh
        LEFT JOIN tracks t ON lh.trackId = t.id
        WHERE lh.playedAtMs >= :sinceMs
        GROUP BY lh.trackId
        ORDER BY playCount DESC, totalListenMs DESC
        LIMIT :limit
        """
    )
    fun observeTopTracksSince(sinceMs: Long, limit: Int = 20): Flow<List<TopTrackRow>>

    @Query(
        """
        SELECT artistName AS artist, COUNT(*) AS playCount, SUM(listenedMs) AS totalListenMs
        FROM listen_history
        WHERE playedAtMs >= :sinceMs
        GROUP BY artistName
        ORDER BY playCount DESC, totalListenMs DESC
        LIMIT :limit
        """
    )
    fun observeTopArtistsSince(sinceMs: Long, limit: Int = 15): Flow<List<TopArtistRow>>

    @Query(
        """
        SELECT albumName AS album, artistName AS artist, COUNT(*) AS playCount,
               SUM(listenedMs) AS totalListenMs, MAX(artworkPath) AS artworkPath
        FROM listen_history
        WHERE playedAtMs >= :sinceMs
        GROUP BY albumName, artistName
        ORDER BY playCount DESC, totalListenMs DESC
        LIMIT :limit
        """
    )
    fun observeTopAlbumsSince(sinceMs: Long, limit: Int = 15): Flow<List<TopAlbumRow>>
}

@Dao
interface LyricsDao {
    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId")
    fun observeLyrics(trackId: Long): Flow<LyricsCacheEntity?>

    @Query("SELECT * FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun getLyrics(trackId: Long): LyricsCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveLyrics(lyrics: LyricsCacheEntity)

    @Query("UPDATE lyrics_cache SET offsetMs = :offsetMs WHERE trackId = :trackId")
    suspend fun updateOffset(trackId: Long, offsetMs: Long)

    @Query("DELETE FROM lyrics_cache WHERE trackId = :trackId")
    suspend fun deleteLyrics(trackId: Long)

    @Query("DELETE FROM lyrics_cache")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM lyrics_cache")
    fun observeCount(): Flow<Int>
}

@Dao
interface ArtworkDao {
    @Query("SELECT * FROM artwork_cache WHERE cacheKey = :cacheKey")
    suspend fun getArtwork(cacheKey: String): ArtworkCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveArtwork(artwork: ArtworkCacheEntity)

    @Query("DELETE FROM artwork_cache")
    suspend fun clearAll()
}
