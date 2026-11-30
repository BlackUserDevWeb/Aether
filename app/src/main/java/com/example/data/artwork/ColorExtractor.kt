package com.example.data.artwork

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.example.core.model.ExtractedColors
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlacierBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SubtleViolet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ColorExtractor {

    val DefaultColors = ExtractedColors(
        dominant = ObsidianBlack,
        accent = ElectricCyan,
        secondary = SubtleViolet,
        isFallback = true
    )

    suspend fun extractFromFile(filePath: String?): ExtractedColors = withContext(Dispatchers.Default) {
        if (filePath.isNullOrBlank()) return@withContext DefaultColors
        val options = BitmapFactory.Options().apply { inSampleSize = 4 }
        val bitmap = runCatching { BitmapFactory.decodeFile(filePath, options) }.getOrNull()
            ?: return@withContext DefaultColors
        try {
            extractFromBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    fun extractFromBitmap(bitmap: Bitmap): ExtractedColors {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val rawDominant = palette.getDarkMutedColor(
            palette.getDominantColor(ObsidianBlack.toArgb())
        )
        val rawAccent = palette.getVibrantColor(
            palette.getLightVibrantColor(
                palette.getLightMutedColor(ElectricCyan.toArgb())
            )
        )
        val rawSecondary = palette.getMutedColor(
            palette.getDarkVibrantColor(SubtleViolet.toArgb())
        )

        val safeDominant = darkenForBackground(rawDominant)
        val safeAccent = ensureContrastOnDark(rawAccent, ObsidianBlack.toArgb(), minRatio = 4.5)
        val safeSecondary = ensureContrastOnDark(rawSecondary, ObsidianBlack.toArgb(), minRatio = 3.2)

        return ExtractedColors(
            dominant = Color(safeDominant),
            accent = Color(safeAccent),
            secondary = Color(safeSecondary),
            isFallback = false
        )
    }

    private fun darkenForBackground(colorInt: Int): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(colorInt, hsl)
        hsl[1] = hsl[1].coerceAtMost(0.55f)
        hsl[2] = hsl[2].coerceIn(0.06f, 0.18f)
        return ColorUtils.HSLToColor(hsl)
    }

    private fun ensureContrastOnDark(colorInt: Int, bgInt: Int, minRatio: Double): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(colorInt, hsl)
        hsl[1] = hsl[1].coerceIn(0.35f, 0.90f)
        hsl[2] = hsl[2].coerceIn(0.55f, 0.82f)
        var candidate = ColorUtils.HSLToColor(hsl)
        var attempts = 0
        while (ColorUtils.calculateContrast(candidate, bgInt) < minRatio && attempts < 8) {
            hsl[2] = (hsl[2] + 0.05f).coerceAtMost(0.92f)
            candidate = ColorUtils.HSLToColor(hsl)
            attempts++
        }
        return if (ColorUtils.calculateContrast(candidate, bgInt) >= minRatio) {
            candidate
        } else {
            GlacierBlue.toArgb()
        }
    }
}
