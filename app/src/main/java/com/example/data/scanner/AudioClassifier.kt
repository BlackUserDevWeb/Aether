package com.example.data.scanner

import java.io.File
import java.util.Locale

data class AudioCandidate(
    val filePath: String,
    val displayName: String,
    val title: String,
    val artist: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val isMusicFlag: Boolean,
    val isRingtoneFlag: Boolean,
    val isAlarmFlag: Boolean,
    val isNotificationFlag: Boolean,
    val isPodcastFlag: Boolean,
    val isAudiobookFlag: Boolean,
    val hasNoMediaFile: Boolean = false
)

object AudioClassifier {

    private val excludedPathSegments = listOf(
        "/ringtones/",
        "/alarms/",
        "/notifications/",
        "/ui/",
        "/system/media/",
        "/product/media/",
        "/vendor/media/",
        "/whatsapp voice notes/",
        "/whatsapp audio/",
        "/whatsapp/media/whatsapp voice notes/",
        "/whatsapp/media/whatsapp audio/",
        "/telegram/telegram audio/",
        "/voice recorder/",
        "/soundrecorder/",
        "/sound_recorder/",
        "/call recordings/",
        "/callrecordings/",
        "/recordings/",
        "/voicemail/",
        "/dictaphone/",
        "/audition/",
        "/cache/"
    )

    private val excludedFilePrefixes = listOf(
        "ptt-",
        "aud-",
        "rec_",
        "recording_",
        "call_",
        "notif_",
        "ringtone_",
        "alarm_"
    )

    private val allowedMusicMimeTypes = setOf(
        "audio/mpeg",
        "audio/mp3",
        "audio/mp4",
        "audio/m4a",
        "audio/x-m4a",
        "audio/aac",
        "audio/flac",
        "audio/x-flac",
        "audio/ogg",
        "audio/opus",
        "audio/wav",
        "audio/x-wav",
        "audio/vnd.wave",
        "audio/aiff",
        "audio/x-aiff",
        "audio/alac",
        "audio/webm"
    )

    private val voiceOnlyMimeTypes = setOf(
        "audio/amr",
        "audio/amr-wb",
        "audio/3gpp",
        "audio/3gpp2",
        "audio/qcelp"
    )

    fun isMusicTrack(candidate: AudioCandidate, checkFilesystemForNoMedia: Boolean = true): Boolean {
        if (candidate.isRingtoneFlag || candidate.isAlarmFlag || candidate.isNotificationFlag) {
            return false
        }
        if (candidate.isPodcastFlag || candidate.isAudiobookFlag) {
            return false
        }
        if (candidate.hasNoMediaFile) {
            return false
        }
        if (candidate.durationMs < 15_000L) {
            return false
        }
        if (candidate.sizeBytes < 32_768L) {
            return false
        }

        val normalizedMime = candidate.mimeType.lowercase(Locale.ROOT)
        if (normalizedMime in voiceOnlyMimeTypes) {
            return false
        }
        if (normalizedMime.isNotBlank() && normalizedMime !in allowedMusicMimeTypes && !normalizedMime.startsWith("audio/")) {
            return false
        }

        val normalizedPath = candidate.filePath.replace('\\', '/').lowercase(Locale.ROOT)
        if (excludedPathSegments.any { normalizedPath.contains(it) }) {
            return false
        }

        val fileName = candidate.displayName.lowercase(Locale.ROOT)
        if (excludedFilePrefixes.any { fileName.startsWith(it) }) {
            return false
        }

        if (checkFilesystemForNoMedia && candidate.filePath.isNotBlank()) {
            if (hasNoMediaInAncestors(candidate.filePath)) {
                return false
            }
        }

        // If MediaStore explicitly says isMusic = false and metadata is missing, treat as non-music
        if (!candidate.isMusicFlag) {
            val hasRealMetadata = candidate.artist.isNotBlank() &&
                !candidate.artist.equals("<unknown>", ignoreCase = true) &&
                candidate.durationMs >= 45_000L
            if (!hasRealMetadata) return false
        }

        return true
    }

    private fun hasNoMediaInAncestors(filePath: String): Boolean {
        var dir = File(filePath).parentFile ?: return false
        var depth = 0
        while (depth < 4) {
            if (File(dir, ".nomedia").exists()) {
                return true
            }
            dir = dir.parentFile ?: break
            depth++
        }
        return false
    }
}
