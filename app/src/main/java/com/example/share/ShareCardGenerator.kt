package com.example.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.model.ExtractedColors
import com.example.core.model.Track
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ShareCardFormat(val label: String, val width: Int, val height: Int) {
    SQUARE("Carré (1:1)", 1080, 1080),
    STORY("Story (9:16)", 1080, 1920)
}

object ShareCardGenerator {

    suspend fun generateCardBitmap(
        context: Context,
        track: Track,
        colors: ExtractedColors,
        quoteText: String?,
        format: ShareCardFormat
    ): Bitmap = withContext(Dispatchers.Default) {
        val width = format.width
        val height = format.height
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val displayTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.plus_jakarta_sans)
        }.getOrNull() ?: Typeface.DEFAULT_BOLD
        val bodyTypeface = runCatching {
            ResourcesCompat.getFont(context, R.font.inter)
        }.getOrNull() ?: Typeface.DEFAULT

        // Background gradient from extracted dominant color to deep obsidian
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                width.toFloat(),
                height.toFloat(),
                intArrayOf(
                    colors.dominant.toArgb(),
                    0xFF0B1018.toInt(),
                    0xFF080B10.toInt()
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Subtle luminous accent aura
        val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                width * 0.25f,
                height * 0.22f,
                width * 0.7f,
                intArrayOf(
                    colors.accent.copy(alpha = 0.26f).toArgb(),
                    0x00080B10
                ),
                null,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), auraPaint)

        // Glass card container
        val cardMarginX = 84f
        val cardMarginY = if (format == ShareCardFormat.STORY) 240f else 84f
        val cardRect = RectF(
            cardMarginX,
            cardMarginY,
            width - cardMarginX,
            height - cardMarginY
        )

        val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xCC151B25.toInt()
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardFillPaint)

        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
            color = 0x33FFFFFF
        }
        canvas.drawRoundRect(cardRect, 48f, 48f, cardBorderPaint)

        val innerPad = 64f
        val contentLeft = cardRect.left + innerPad
        val contentWidth = (cardRect.width() - innerPad * 2).toInt()

        // Cover art
        val coverBitmap = loadCoverBitmap(context, track.artworkPath)
        val coverSize = if (format == ShareCardFormat.STORY) 420f else 240f
        val coverTop = cardRect.top + innerPad
        val coverRect = RectF(
            contentLeft,
            coverTop,
            contentLeft + coverSize,
            coverTop + coverSize
        )
        drawRoundedBitmap(canvas, coverBitmap, coverRect, 28f)
        coverBitmap.recycle()

        // Title & Artist
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF2F5F9.toInt()
            textSize = if (format == ShareCardFormat.STORY) 48f else 40f
            typeface = Typeface.create(displayTypeface, Typeface.BOLD)
        }
        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colors.accent.toArgb()
            textSize = if (format == ShareCardFormat.STORY) 34f else 28f
            typeface = Typeface.create(bodyTypeface, Typeface.BOLD)
        }

        val hasQuote = !quoteText.isNullOrBlank()
        if (format == ShareCardFormat.SQUARE) {
            val textLeft = coverRect.right + 40f
            val textWidth = (cardRect.right - innerPad - textLeft).toInt().coerceAtLeast(100)
            val titleLayout = StaticLayout.Builder
                .obtain(track.title, 0, track.title.length, titlePaint, textWidth)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(textLeft, coverRect.top + 28f)
            titleLayout.draw(canvas)
            canvas.restore()

            val artistLayout = StaticLayout.Builder
                .obtain(track.artist, 0, track.artist.length, artistPaint, textWidth)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(textLeft, coverRect.top + 28f + titleLayout.height + 16f)
            artistLayout.draw(canvas)
            canvas.restore()

            val quoteTop = coverRect.bottom + 56f
            if (hasQuote) {
                drawQuoteBlock(
                    canvas = canvas,
                    quote = quoteText!!,
                    left = contentLeft,
                    top = quoteTop,
                    width = contentWidth,
                    textSize = 44f,
                    typeface = displayTypeface
                )
            } else {
                drawAlbumMeta(
                    canvas = canvas,
                    album = track.album,
                    left = contentLeft,
                    top = quoteTop + 40f,
                    width = contentWidth,
                    typeface = bodyTypeface
                )
            }
        } else {
            val metaTop = coverRect.bottom + 48f
            val titleLayout = StaticLayout.Builder
                .obtain(track.title, 0, track.title.length, titlePaint, contentWidth)
                .setMaxLines(2)
                .build()
            canvas.save()
            canvas.translate(contentLeft, metaTop)
            titleLayout.draw(canvas)
            canvas.restore()

            val artistTop = metaTop + titleLayout.height + 16f
            val artistLayout = StaticLayout.Builder
                .obtain(track.artist, 0, track.artist.length, artistPaint, contentWidth)
                .setMaxLines(1)
                .build()
            canvas.save()
            canvas.translate(contentLeft, artistTop)
            artistLayout.draw(canvas)
            canvas.restore()

            val quoteTop = artistTop + artistLayout.height + 64f
            if (hasQuote) {
                drawQuoteBlock(
                    canvas = canvas,
                    quote = quoteText!!,
                    left = contentLeft,
                    top = quoteTop,
                    width = contentWidth,
                    textSize = 48f,
                    typeface = displayTypeface
                )
            } else {
                drawAlbumMeta(
                    canvas = canvas,
                    album = track.album,
                    left = contentLeft,
                    top = quoteTop + 32f,
                    width = contentWidth,
                    typeface = bodyTypeface
                )
            }
        }

        // Discreet app wordmark (no player controls)
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8E9BAE.toInt()
            textSize = 24f
            letterSpacing = 0.22f
            typeface = Typeface.create(displayTypeface, Typeface.BOLD)
        }
        canvas.drawText(
            "AETHER",
            contentLeft,
            cardRect.bottom - innerPad,
            brandPaint
        )

        bitmap
    }

    private fun drawQuoteBlock(
        canvas: Canvas,
        quote: String,
        left: Float,
        top: Float,
        width: Int,
        textSize: Float,
        typeface: Typeface
    ) {
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFF2F5F9.toInt()
            this.textSize = textSize
            this.typeface = Typeface.create(typeface, Typeface.BOLD)
        }
        val formatted = "« $quote »"
        val layout = StaticLayout.Builder
            .obtain(formatted, 0, formatted.length, quotePaint, width)
            .setLineSpacing(10f, 1.08f)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(7)
            .build()
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawAlbumMeta(
        canvas: Canvas,
        album: String,
        left: Float,
        top: Float,
        width: Int,
        typeface: Typeface
    ) {
        val albumPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8E9BAE.toInt()
            textSize = 32f
            this.typeface = typeface
        }
        val layout = StaticLayout.Builder
            .obtain(album, 0, album.length, albumPaint, width)
            .setMaxLines(2)
            .build()
        canvas.save()
        canvas.translate(left, top)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun loadCoverBitmap(context: Context, artworkPath: String?): Bitmap {
        val fromFile = artworkPath?.takeIf { File(it).exists() }?.let {
            runCatching { BitmapFactory.decodeFile(it) }.getOrNull()
        }
        return fromFile ?: BitmapFactory.decodeResource(context.resources, R.drawable.img_default_cover)
    }

    private fun drawRoundedBitmap(canvas: Canvas, src: Bitmap, dest: RectF, radius: Float) {
        val out = Bitmap.createBitmap(dest.width().toInt(), dest.height().toInt(), Bitmap.Config.ARGB_8888)
        val tempCanvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val localRect = RectF(0f, 0f, dest.width(), dest.height())
        tempCanvas.drawRoundRect(localRect, radius, radius, paint)
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        val scaled = Bitmap.createScaledBitmap(src, dest.width().toInt(), dest.height().toInt(), true)
        tempCanvas.drawBitmap(scaled, 0f, 0f, paint)
        scaled.recycle()
        canvas.drawBitmap(out, dest.left, dest.top, null)
        out.recycle()
    }

    suspend fun saveToGallery(
        context: Context,
        bitmap: Bitmap,
        fileName: String
    ): Uri? = withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$fileName.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Aether")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext null

        return@withContext try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    suspend fun shareCard(
        context: Context,
        bitmap: Bitmap,
        track: Track
    ) = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "aether_share_${track.id}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "${track.title} — ${track.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Partager ce morceau").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }
}
