package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.model.ExtractedColors
import com.example.core.model.Track
import com.example.data.lyrics.LyricsSyncState
import com.example.data.preferences.GlassIntensity
import com.example.share.ShareCardFormat
import com.example.share.ShareCardGenerator
import com.example.ui.components.AmbientBackdrop
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText
import kotlinx.coroutines.launch

@Composable
fun ShareScreen(
    track: Track?,
    colors: ExtractedColors,
    lyricsState: LyricsSyncState,
    initialQuote: String?,
    glassIntensity: GlassIntensity,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalAetherPalette.current
    var format by remember { mutableStateOf(ShareCardFormat.SQUARE) }
    var quoteText by remember { mutableStateOf(cleanLyrics(initialQuote.orEmpty())) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }

    LaunchedEffect(initialQuote, track?.id) {
        if (!initialQuote.isNullOrBlank()) quoteText = cleanLyrics(initialQuote)
    }

    LaunchedEffect(track?.id, track?.artworkPath, colors, format, quoteText) {
        if (track != null) {
            isRendering = true
            previewBitmap = ShareCardGenerator.generateCardBitmap(
                context = context,
                track = track,
                colors = colors,
                quoteText = if (format == ShareCardFormat.LYRICS) cleanLyrics(quoteText) else null,
                format = format
            )
            isRendering = false
        } else {
            previewBitmap = null
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientBackdrop(
            dominantColor = colors.dominant,
            accentColor = palette.primaryAccent,
            secondaryColor = colors.secondary,
            artworkPath = track?.artworkPath,
            artworkBlurAlpha = 0.28f
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .widthIn(max = 620.dp)
                .align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("share_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = OffWhiteText)
                }
                Text("Studio de partage", style = MaterialTheme.typography.headlineSmall, color = OffWhiteText)
            }
            if (track == null) {
                Text("Aucun morceau actif à partager.", color = SoftGrayText)
                return@Column
            }

            Text("Format du visuel", style = MaterialTheme.typography.labelLarge, color = SoftGrayText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareCardFormat.entries.forEach { option ->
                    FilterChip(
                        selected = format == option,
                        onClick = { format = option },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("share_format_${option.name.lowercase()}")
                    )
                }
            }
            if (format == ShareCardFormat.LYRICS) {
                OutlinedTextField(
                    value = quoteText,
                    onValueChange = { value ->
                        quoteText = cleanLyrics(value).lineSequence().take(4).joinToString("\n")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("share_lyrics_input"),
                    label = { Text("Paroles (4 lignes maximum)") },
                    supportingText = {
                        Text("${quoteText.lineSequence().count { it.isNotBlank() }.coerceAtMost(4)}/4 lignes")
                    },
                    minLines = 2,
                    maxLines = 4
                )
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val bmp = previewBitmap
                if (isRendering || bmp == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .aspectRatio(if (format == ShareCardFormat.SQUARE) 1f else 0.8f),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = palette.primaryAccent)
                    }
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Aperçu de la carte de partage",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth(if (format == ShareCardFormat.SQUARE) 0.85f else 0.72f)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    enabled = previewBitmap != null && !isRendering,
                    onClick = {
                        val bmp = previewBitmap ?: return@OutlinedButton
                        scope.launch {
                            val uri = ShareCardGenerator.saveToGallery(
                                context, bmp,
                                "Aether_${track.title.take(24)}_${System.currentTimeMillis()}"
                            )
                            onShowMessage(if (uri != null) "Image enregistrée dans Pictures/Aether" else "Impossible d'enregistrer l'image")
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("share_save_gallery_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Enregistrer")
                }
                Button(
                    enabled = previewBitmap != null && !isRendering,
                    onClick = {
                        val bmp = previewBitmap ?: return@Button
                        scope.launch { ShareCardGenerator.shareCard(context, bmp, track) }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier.weight(1f).testTag("share_native_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Partager")
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun cleanLyrics(value: String): String =
    value.replace(Regex("\\([^)]*\\)"), "")
        .lineSequence()
        .map { it.replace(Regex("\\s+"), " ").trim() }
        .filter { it.isNotBlank() }
        .take(4)
        .joinToString("\n")
