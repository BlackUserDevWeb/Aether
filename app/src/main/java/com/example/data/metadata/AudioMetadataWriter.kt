package com.example.data.metadata

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import com.example.core.model.Track
import com.example.core.model.TrackMetadataEdit
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.images.ArtworkFactory

object AudioMetadataWriter {
    suspend fun update(
        context: Context,
        track: Track,
        metadata: TrackMetadataEdit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val uri = Uri.parse(track.contentUri)
        val extension = track.filePath.substringAfterLast('.', "mp3")
            .lowercase()
            .filter { it.isLetterOrDigit() }
            .ifBlank { "mp3" }
        val original = File.createTempFile("aether_original_", ".$extension", context.cacheDir)
        val edited = File.createTempFile("aether_edited_", ".$extension", context.cacheDir)

        try {
            resolver.openInputStream(uri)?.use { input ->
                original.outputStream().use { output -> input.copyTo(output) }
            } ?: error("Impossible de lire le fichier audio.")

            original.copyTo(edited, overwrite = true)
            TagOptionSingleton.getInstance().setAndroid(true)
            val audioFile = AudioFileIO.read(edited)
            val tag = audioFile.getTagOrCreateAndSetDefault()

            setField(tag, FieldKey.TITLE, metadata.title)
            setField(tag, FieldKey.ARTIST, metadata.artist)
            setField(tag, FieldKey.ALBUM, metadata.album)
            setField(tag, FieldKey.GENRE, metadata.genre)
            setField(tag, FieldKey.YEAR, metadata.year)
            setField(tag, FieldKey.TRACK, metadata.trackNumber)
            metadata.artworkUri?.let { artworkUri ->
                val artworkBytes = resolver.openInputStream(Uri.parse(artworkUri))?.use { it.readBytes() }
                    ?: error("Impossible de lire la nouvelle pochette.")
                require(artworkBytes.isNotEmpty()) { "La pochette sélectionnée est vide." }
                val artwork = ArtworkFactory.getNew()
                artwork.binaryData = artworkBytes
                artwork.mimeType = resolver.getType(Uri.parse(artworkUri)) ?: "image/jpeg"
                artwork.pictureType = 3
                artwork.description = "Cover"
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(artworkBytes, 0, artworkBytes.size, bounds)
                artwork.width = bounds.outWidth.coerceAtLeast(0)
                artwork.height = bounds.outHeight.coerceAtLeast(0)
                tag.deleteArtworkField()
                tag.setField(artwork)
            }
            audioFile.commit()

            try {
                resolver.openOutputStream(uri, "wt")?.use { output ->
                    edited.inputStream().use { input -> input.copyTo(output) }
                } ?: error("Impossible d'écrire dans le fichier audio.")
            } catch (writeError: Exception) {
                runCatching {
                    resolver.openOutputStream(uri, "wt")?.use { output ->
                        original.inputStream().use { input -> input.copyTo(output) }
                    }
                }
                throw writeError
            }

            suspendCancellableCoroutine<Unit> { continuation ->
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(track.filePath),
                    arrayOf(track.mimeType)
                ) { _, _ ->
                    if (continuation.isActive) continuation.resume(Unit)
                }
            }
            Result.success(Unit)
        } catch (error: Exception) {
            Result.failure(error)
        } finally {
            original.delete()
            edited.delete()
        }
    }

    private fun setField(
        tag: org.jaudiotagger.tag.Tag,
        field: FieldKey,
        value: String
    ) {
        val cleanValue = value.trim()
        if (cleanValue.isNotEmpty()) {
            tag.setField(field, cleanValue)
        }
    }
}
