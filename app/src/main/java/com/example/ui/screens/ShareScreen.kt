package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.ExtractedColors
import com.example.core.model.Track
import com.example.data.lyrics.LyricsSyncState
import com.example.data.preferences.GlassIntensity
import com.example.share.ShareCardFormat
import com.example.share.ShareCardGenerator
import com.example.ui.components.AmbientBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.AnthraciteSurface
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
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }

    val lyricsContent = (lyricsState as? LyricsSyncState.Available)?.content
    val redistributionAllowed = lyricsContent?.redistributionAllowed == true
    val availableLines = remember(lyricsContent) {
        if (lyricsContent == null || !lyricsContent.redistributionAllowed) emptyList()
        else if (lyricsContent.isSynchronized && lyricsContent.lines.isNotEmpty()) {
            lyricsContent.lines.map { it.text }
        } else {
            lyricsContent.plainText.lines().filter { it.isNotBlank() }
        }
    }

    val selectedIndices = remember(track?.id, initialQuote) {
        mutableStateListOf<Int>().apply {
            if (!initialQuote.isNullOrBlank() && availableLines.isNotEmpty()) {
                val quoteLines = initialQuote.lines()
                quoteLines.forEach { ql ->
                    val idx = availableLines.indexOf(ql)
                    if (idx >= 0 && idx !in this) add(idx)
                }
            }
        }
    }

    val activeQuote: String? = remember(selectedIndices.toList(), availableLines, initialQuote, redistributionAllowed) {
        if (!redistributionAllowed) null
        else if (selectedIndices.isNotEmpty()) {
            selectedIndices.sorted().mapNotNull { availableLines.getOrNull(it) }.joinToString("\n")
        } else {
            initialQuote?.takeIf { it.isNotBlank() }
        }
    }

    LaunchedEffect(track?.id, track?.artworkPath, format, activeQuote) {
        if (track != null) {
            isRendering = true
            previewBitmap = ShareCardGenerator.generateCardBitmap(
                context = context,
                track = track,
                colors = colors,
                quoteText = activeQuote,
                format = format
            )
            isRendering = false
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
                .statusBarsPadding()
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

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ShareCardFormat.entries.forEach { itemFormat ->
                    FilterChip(
                        selected = format == itemFormat,
                        onClick = { format = itemFormat },
                        label = { Text(itemFormat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primaryAccent.copy(alpha = 0.24f),
                            selectedLabelColor = OffWhiteText,
                            containerColor = AnthraciteSurface.copy(alpha = 0.85f),
                            labelColor = SoftGrayText
                        )
                    )
                }
            }

            // Live Card Preview
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val bmp = previewBitmap
                if (isRendering || bmp == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .aspectRatio(if (format == ShareCardFormat.SQUARE) 1f else 9f / 16f),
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
                            .fillMaxWidth(if (format == ShareCardFormat.SQUARE) 0.85f else 0.62f)
                            .clip(RoundedCornerShape(22.dp))
                    )
                }
            }

            // Export Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    enabled = previewBitmap != null,
                    onClick = {
                        val bmp = previewBitmap ?: return@OutlinedButton
                        scope.launch {
                            val uri = ShareCardGenerator.saveToGallery(
                                context = context,
                                bitmap = bmp,
                                fileName = "Aether_${track.title.take(24)}_${System.currentTimeMillis()}"
                            )
                            onShowMessage(
                                if (uri != null) "Image enregistrée dans Pictures/Aether"
                                else "Impossible d'enregistrer l'image"
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_save_gallery_button")
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Enregistrer")
                }

                Button(
                    enabled = previewBitmap != null,
                    onClick = {
                        val bmp = previewBitmap ?: return@Button
                        scope.launch {
                            ShareCardGenerator.shareCard(context, bmp, track)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_native_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Partager")
                }
            }

            // High-Contrast Glass Quote Picker (License-aware)
            if (lyricsContent != null && !redistributionAllowed) {
                LiquidGlassSurface(
                    glassIntensity = glassIntensity,
                    overrideAlpha = 0.90f,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "La licence du fournisseur (${lyricsContent.provider}) n'autorise pas l'exportation graphique des paroles. Le visuel partage uniquement le titre et la pochette.",
                        style = MaterialTheme.typography.bodySmall,
                        color = OffWhiteText.copy(alpha = 0.85f),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else if (availableLines.isNotEmpty()) {
                LiquidGlassSurface(
                    glassIntensity = glassIntensity,
                    overrideAlpha = 0.90f,
                    highlighted = selectedIndices.isNotEmpty(),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Extraire une citation",
                                style = MaterialTheme.typography.titleMedium,
                                color = OffWhiteText
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = palette.primaryAccent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, palette.primaryAccent.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${selectedIndices.size}/4 ligne(s)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = OffWhiteText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableLines.take(100).forEachIndexed { idx, lineText ->
                                val isSelected = idx in selectedIndices
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) {
                                        palette.primaryAccent.copy(alpha = 0.24f)
                                    } else {
                                        Color.White.copy(alpha = 0.05f)
                                    },
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isSelected) {
                                            palette.primaryAccent
                                        } else {
                                            Color.White.copy(alpha = 0.08f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            if (idx in selectedIndices) {
                                                selectedIndices.remove(idx)
                                            } else if (selectedIndices.size < 4) {
                                                selectedIndices.add(idx)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = lineText,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                            ),
                                            color = OffWhiteText,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSelected) {
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Sélectionnée",
                                                tint = palette.primaryAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
