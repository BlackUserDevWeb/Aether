package com.example

import com.example.data.scanner.AudioCandidate
import com.example.data.scanner.AudioClassifier
import com.example.data.scanner.LrcParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `audio classifier accepts valid music file and rejects non-music files`() {
        val validSong = AudioCandidate(
            filePath = "/storage/emulated/0/Music/Artist/Track.mp3",
            displayName = "Track.mp3",
            title = "Midnight Echo",
            artist = "Nova",
            mimeType = "audio/mpeg",
            durationMs = 210_000L,
            sizeBytes = 5_200_000L,
            isMusicFlag = true,
            isRingtoneFlag = false,
            isAlarmFlag = false,
            isNotificationFlag = false,
            isPodcastFlag = false,
            isAudiobookFlag = false
        )
        assertTrue(AudioClassifier.isMusicTrack(validSong, checkFilesystemForNoMedia = false))

        val whatsappVoice = validSong.copy(
            filePath = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes/2026/PTT-20260101-WA0001.opus",
            displayName = "PTT-20260101-WA0001.opus",
            mimeType = "audio/ogg"
        )
        assertFalse(AudioClassifier.isMusicTrack(whatsappVoice, checkFilesystemForNoMedia = false))

        val ringtoneMp3 = validSong.copy(
            filePath = "/storage/emulated/0/Ringtones/bell.mp3",
            displayName = "bell.mp3",
            isRingtoneFlag = true
        )
        assertFalse(AudioClassifier.isMusicTrack(ringtoneMp3, checkFilesystemForNoMedia = false))

        val noMediaTrack = validSong.copy(hasNoMediaFile = true)
        assertFalse(AudioClassifier.isMusicTrack(noMediaTrack, checkFilesystemForNoMedia = false))

        val shortClip = validSong.copy(durationMs = 8_000L)
        assertFalse(AudioClassifier.isMusicTrack(shortClip, checkFilesystemForNoMedia = false))
    }

    @Test
    fun `lrc parser parses timestamps offset and active line index accurately`() {
        val raw = """
            [ar:Test Artist]
            [offset:+250]
            [00:10.50]First synchronized line
            [00:15.00]Second synchronized line
            [00:22.100]Third synchronized line
        """.trimIndent()

        val parsed = LrcParser.parse(raw)
        assertEquals(250L, parsed.offsetMs)
        assertEquals(3, parsed.lines.size)
        assertEquals(10_500L, parsed.lines[0].timestampMs)
        assertEquals("First synchronized line", parsed.lines[0].text)
        assertEquals(22_100L, parsed.lines[2].timestampMs)

        assertEquals(-1, LrcParser.findActiveLineIndex(parsed.lines, 5_000L, 0L))
        assertEquals(0, LrcParser.findActiveLineIndex(parsed.lines, 10_500L, 0L))
        assertEquals(1, LrcParser.findActiveLineIndex(parsed.lines, 14_800L, 250L))
        assertEquals(2, LrcParser.findActiveLineIndex(parsed.lines, 25_000L, 0L))
    }

    @Test
    fun `pluggable lyrics providers sort cleanly by priority with local and lrclib first`() {
        val local = com.example.data.lyrics.LocalLrcProvider()
        val futureMusixmatchStub = object : com.example.data.lyrics.LyricsProviderAdapter {
            override val providerName: String = "Musixmatch (Futur)"
            override val priority: Int = 30
            override val isConfigured: Boolean = false
            override suspend fun fetchLyrics(track: com.example.core.model.Track) =
                com.example.data.lyrics.ProviderFetchResult.NotConfigured
        }
        val ordered = listOf(futureMusixmatchStub, local).sortedBy { it.priority }
        assertEquals("Fichier LRC local", ordered.first().providerName)
        assertFalse(ordered.last().isConfigured)
    }

    @Test
    fun `artwork lookup policy retries 503 and 429 and computes safe backoff`() {
        assertTrue(com.example.data.artwork.ArtworkLookupPolicy.isRetryableHttpCode(503))
        assertTrue(com.example.data.artwork.ArtworkLookupPolicy.isRetryableHttpCode(429))
        assertFalse(com.example.data.artwork.ArtworkLookupPolicy.isRetryableHttpCode(404))
        assertFalse(com.example.data.artwork.ArtworkLookupPolicy.isRetryableHttpCode(200))

        assertEquals(1_200L, com.example.data.artwork.ArtworkLookupPolicy.computeBackoffMs(0, null))
        assertEquals(2_400L, com.example.data.artwork.ArtworkLookupPolicy.computeBackoffMs(1, null))
        assertEquals(3_000L, com.example.data.artwork.ArtworkLookupPolicy.computeBackoffMs(0, "3"))
        assertEquals(8_000L, com.example.data.artwork.ArtworkLookupPolicy.computeBackoffMs(0, "30"))
    }

    @Test
    fun `artwork lookup policy protects custom and embedded covers and upgrades itunes urls`() {
        assertTrue(
            com.example.data.artwork.ArtworkLookupPolicy.shouldProtectArtwork(
                com.example.core.model.ArtworkSource.CUSTOM,
                localFileExists = true
            )
        )
        assertTrue(
            com.example.data.artwork.ArtworkLookupPolicy.shouldProtectArtwork(
                com.example.core.model.ArtworkSource.EMBEDDED,
                localFileExists = true
            )
        )
        assertFalse(
            com.example.data.artwork.ArtworkLookupPolicy.shouldProtectArtwork(
                com.example.core.model.ArtworkSource.CUSTOM,
                localFileExists = false
            )
        )
        assertFalse(
            com.example.data.artwork.ArtworkLookupPolicy.shouldProtectArtwork(
                com.example.core.model.ArtworkSource.ITUNES,
                localFileExists = true
            )
        )
        assertEquals(
            "https://is1-ssl.mzstatic.com/image/thumb/Music/600x600bb.jpg",
            com.example.data.artwork.ArtworkLookupPolicy.upgradeITunesArtworkUrl(
                "http://is1-ssl.mzstatic.com/image/thumb/Music/100x100bb.jpg"
            )
        )
    }
}
