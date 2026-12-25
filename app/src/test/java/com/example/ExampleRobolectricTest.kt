package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.StatsPeriod
import com.example.core.model.Track
import com.example.data.local.db.AetherDatabase
import com.example.data.local.db.TrackEntity
import com.example.data.repository.MusicLibraryRepository
import com.example.data.repository.StatsRepository
import com.example.share.ShareCardFormat
import com.example.share.ShareCardGenerator
import com.example.data.artwork.ColorExtractor
import com.example.widget.WidgetPlaybackSnapshot
import com.example.widget.WidgetStateStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AetherDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read app name from context`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Aether", appName)
    }

    @Test
    fun `stats repository enforces 30 second rule and persists offline`() = runTest {
        val trackEntity = TrackEntity(
            id = 101L,
            title = "Horizons",
            artist = "Aether Synth",
            album = "Obsidian",
            albumId = 10L,
            durationMs = 180_000L,
            contentUri = "content://media/external/audio/media/101",
            filePath = "/storage/emulated/0/Music/Horizons.mp3",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 4_000_000L,
            dateAddedSec = 1000L,
            dateModifiedSec = 1000L,
            trackNumber = 1,
            year = 2026
        )
        db.trackDao().upsertAll(listOf(trackEntity))
        val statsRepo = StatsRepository(db.statsDao(), db.trackDao())

        // 12 seconds should NOT count
        statsRepo.recordQualifiedPlay(trackEntity.toDomain(), 12_000L)
        assertEquals(0, statsRepo.observeTotalPlays(StatsPeriod.ALL_TIME).first())

        // 32 seconds SHOULD count
        statsRepo.recordQualifiedPlay(trackEntity.toDomain(), 32_000L)
        assertEquals(1, statsRepo.observeTotalPlays(StatsPeriod.ALL_TIME).first())
        assertEquals(32_000L, statsRepo.observeTotalListenMs(StatsPeriod.ALL_TIME).first())

        val updated = db.trackDao().getTrackById(101L)!!
        assertEquals(1, updated.playCount)
    }

    @Test
    fun `playlists and favorites survive temporary file unavailability`() = runTest {
        val trackEntity = TrackEntity(
            id = 202L,
            title = "Glacier",
            artist = "Polar",
            album = "North",
            albumId = 20L,
            durationMs = 200_000L,
            contentUri = "content://media/external/audio/media/202",
            filePath = "/storage/emulated/0/Music/Glacier.flac",
            folderName = "Music",
            mimeType = "audio/flac",
            sizeBytes = 20_000_000L,
            dateAddedSec = 1000L,
            dateModifiedSec = 1000L,
            trackNumber = 1,
            year = 2026,
            isFavorite = true
        )
        db.trackDao().upsertAll(listOf(trackEntity))
        val libraryRepo = MusicLibraryRepository(db.trackDao(), db.playlistDao())
        val playlistId = libraryRepo.createPlaylist("Focus")
        libraryRepo.addTrackToPlaylist(playlistId, 202L)

        // File temporarily disappears
        db.trackDao().markUnavailable(listOf(202L))
        assertTrue(libraryRepo.observePlaylistTracks(playlistId).first().isEmpty())

        // File returns: favorite and playlist membership remain intact
        db.trackDao().upsertAll(listOf(trackEntity.copy(isAvailable = true, isFavorite = true)))
        val restoredTracks = libraryRepo.observePlaylistTracks(playlistId).first()
        assertEquals(1, restoredTracks.size)
        assertTrue(restoredTracks.first().isFavorite)
    }

    @Test
    fun `widget state store and share card generator produce valid outputs`() = runTest {
        val snapshot = WidgetPlaybackSnapshot(
            hasTrack = true,
            title = "Electric Dawn",
            artist = "Kairo",
            isPlaying = true,
            artworkPath = null
        )
        WidgetStateStore.save(context, snapshot)
        val loaded = WidgetStateStore.load(context)
        assertEquals("Electric Dawn", loaded.title)
        assertTrue(loaded.isPlaying)

        val track = Track(
            id = 1L,
            title = "Electric Dawn",
            artist = "Kairo",
            album = "Glass",
            albumId = 1L,
            durationMs = 190_000L,
            contentUri = "content://media/external/audio/media/1",
            filePath = "",
            folderName = "Music",
            mimeType = "audio/mpeg",
            sizeBytes = 100_000L,
            dateAddedSec = 0L,
            dateModifiedSec = 0L,
            trackNumber = 1,
            year = 2026
        )
        val bmp = ShareCardGenerator.generateCardBitmap(
            context = context,
            track = track,
            colors = ColorExtractor.DefaultColors,
            quoteText = "Luminous silence across the glass",
            format = ShareCardFormat.SQUARE
        )
        assertEquals(1080, bmp.width)
        assertEquals(1080, bmp.height)
        bmp.recycle()
    }
}
