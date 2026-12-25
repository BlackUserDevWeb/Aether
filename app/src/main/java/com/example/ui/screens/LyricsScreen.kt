package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.lyrics.LyricsSyncState
import com.example.data.preferences.GlassIntensity
import com.example.data.scanner.LrcParser
import com.example.player.PlaybackUiState
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText
import com.example.ui.theme.SubtleViolet
import java.io.File

@Composable
fun LyricsScreen(
    playbackState: PlaybackUiState,
    lyricsState: LyricsSyncState,
    glassIntensity: GlassIntensity,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onRefreshLyrics: () -> Unit,
    onAdjustOffset: (Long, Boolean) -> Unit,
    onShareQuote: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val track = playbackState.currentTrack
    val palette = LocalAetherPalette.current

    var showSyncControls by remember { mutableStateOf(false) }
    var quoteSelectionMode by remember { mutableStateOf(false) }
    val selectedLineIndices = remember { mutableStateListOf<Int>() }

    LaunchedEffect(track?.id) {
        selectedLineIndices.clear()
        quoteSelectionMode = false
    }

    val hasCover = track?.artworkPath?.let { File(it).exists() } == true

    Box(modifier = modifier.fillMaxSize()) {
        // Background: Blurred & darkened cover OR soft luminous abstract canvas
        if (hasCover && track != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(track.artworkPath!!))
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(64.dp)
                        } else {
                            Modifier
                        }
                    )
                    .alpha(0.36f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.72f),
                                playbackState.dynamicColors.dominant.copy(alpha = 0.76f),
                                ObsidianBlack.copy(alpha = 0.94f)
                            )
                        )
                    )
            )
        } else {
            AbstractLuminousLyricsBackground(
                primary = palette.primaryAccent,
                secondary = SubtleViolet
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 680.dp)
                .align(Alignment.Center)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("lyrics_back_button")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = OffWhiteText)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Paroles",
                        style = MaterialTheme.typography.titleMedium,
                        color = OffWhiteText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track?.artist ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftGrayText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = { showSyncControls = !showSyncControls },
                    modifier = Modifier.testTag("lyrics_offset_toggle")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Ajuster la synchronisation",
                        tint = if (showSyncControls) palette.primaryAccent else OffWhiteText
                    )
                }
                IconButton(
                    onClick = {
                        val content = (lyricsState as? LyricsSyncState.Available)?.content
                        if (content != null && content.redistributionAllowed) {
                            quoteSelectionMode = !quoteSelectionMode
                            if (!quoteSelectionMode) selectedLineIndices.clear()
                        } else {
                            onShareQuote(null)
                        }
                    },
                    modifier = Modifier.testTag("lyrics_quote_mode_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FormatQuote,
                        contentDescription = "Sélectionner une citation",
                        tint = if (quoteSelectionMode) palette.primaryAccent else OffWhiteText
                    )
                }
                IconButton(onClick = onRefreshLyrics, modifier = Modifier.testTag("lyrics_refresh_button")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Recharger les paroles", tint = OffWhiteText)
                }
            }

            // Manual Sync Offset Bar
            AnimatedVisibility(visible = showSyncControls) {
                val currentOffset = (lyricsState as? LyricsSyncState.Available)?.content?.offsetMs
                    ?: track?.customLyricsOffsetMs
                    ?: 0L
                LiquidGlassSurface(
                    glassIntensity = glassIntensity,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Décalage manuel : ${if (currentOffset >= 0) "+$currentOffset" else currentOffset} ms",
                                style = MaterialTheme.typography.labelLarge,
                                color = OffWhiteText
                            )
                            TextButton(onClick = { onAdjustOffset(0L, true) }) {
                                Text("Réinitialiser")
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            listOf(-500L to "-500 ms", -100L to "-100 ms", 100L to "+100 ms", 500L to "+500 ms").forEach { (delta, label) ->
                                OutlinedButton(
                                    onClick = { onAdjustOffset(delta, false) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Quote selection banner
            AnimatedVisibility(visible = quoteSelectionMode) {
                LiquidGlassSurface(
                    glassIntensity = glassIntensity,
                    highlighted = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedLineIndices.size}/4 ligne(s) sélectionnée(s)",
                            style = MaterialTheme.typography.labelLarge,
                            color = OffWhiteText
                        )
                        Button(
                            enabled = selectedLineIndices.isNotEmpty(),
                            onClick = {
                                val content = (lyricsState as? LyricsSyncState.Available)?.content
                                val quote = if (content != null) {
                                    val sourceLines = if (content.isSynchronized) {
                                        content.lines.map { it.text }
                                    } else {
                                        content.plainText.lines().filter { it.isNotBlank() }
                                    }
                                    selectedLineIndices.sorted().mapNotNull { sourceLines.getOrNull(it) }.joinToString("\n")
                                } else null
                                onShareQuote(quote)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier.testTag("lyrics_confirm_quote_share")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Créer visuel")
                        }
                    }
                }
            }

            // Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (lyricsState) {
                    LyricsSyncState.Idle, LyricsSyncState.Loading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = palette.primaryAccent)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text("Recherche des paroles...", color = SoftGrayText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    is LyricsSyncState.Unavailable -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBlack.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            LiquidGlassSurface(glassIntensity = glassIntensity, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Paroles indisponibles",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = OffWhiteText
                                    )
                                    Text(
                                        text = lyricsState.reason,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = SoftGrayText
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedButton(onClick = onRefreshLyrics) {
                                            Text("Réessayer")
                                        }
                                        if (!lyricsState.externalGeniusUrl.isNullOrBlank()) {
                                            Button(
                                                onClick = {
                                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(lyricsState.externalGeniusUrl))
                                                    context.startActivity(intent)
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = palette.primaryAccent,
                                                    contentColor = ObsidianBlack
                                                )
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Voir sur Genius")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is LyricsSyncState.Available -> {
                        val content = lyricsState.content
                        if (content.isSynchronized && content.lines.isNotEmpty()) {
                            val listState = rememberLazyListState()
                            val activeIndex = remember(playbackState.positionMs, content.offsetMs, content.lines) {
                                LrcParser.findActiveLineIndex(
                                    lines = content.lines,
                                    positionMs = playbackState.positionMs,
                                    offsetMs = content.offsetMs
                                )
                            }

                            LaunchedEffect(activeIndex) {
                                if (activeIndex >= 0 && !quoteSelectionMode) {
                                    val scrollTarget = (activeIndex - 3).coerceAtLeast(0)
                                    listState.animateScrollToItem(scrollTarget)
                                }
                            }

                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(vertical = 48.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                itemsIndexed(content.lines) { index, line ->
                                    val isActive = index == activeIndex
                                    val isSelectedForQuote = index in selectedLineIndices
                                    val textColor by animateColorAsState(
                                        targetValue = when {
                                            quoteSelectionMode && isSelectedForQuote -> OffWhiteText
                                            isActive -> OffWhiteText
                                            index < activeIndex -> OffWhiteText.copy(alpha = 0.56f)
                                            else -> OffWhiteText.copy(alpha = 0.64f)
                                        },
                                        animationSpec = tween(260),
                                        label = "lyric_color"
                                    )

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = when {
                                            quoteSelectionMode && isSelectedForQuote -> palette.primaryAccent.copy(alpha = 0.24f)
                                            isActive -> Color.White.copy(alpha = 0.08f)
                                            else -> Color.Transparent
                                        },
                                        border = if (quoteSelectionMode && isSelectedForQuote) {
                                            androidx.compose.foundation.BorderStroke(1.dp, palette.primaryAccent)
                                        } else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                if (quoteSelectionMode) {
                                                    if (index in selectedLineIndices) {
                                                        selectedLineIndices.remove(index)
                                                    } else if (selectedLineIndices.size < 4) {
                                                        selectedLineIndices.add(index)
                                                    }
                                                } else {
                                                    onSeekTo((line.timestampMs - content.offsetMs).coerceAtLeast(0L))
                                                }
                                            }
                                    ) {
                                        Text(
                                            text = line.text,
                                            style = MaterialTheme.typography.headlineSmall.copy(
                                                fontSize = if (isActive) 24.sp else 20.sp,
                                                lineHeight = if (isActive) 32.sp else 28.sp,
                                                fontWeight = if (isActive || isSelectedForQuote) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = textColor,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }

                                item {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Source : ${content.provider}${if (content.attribution.isNotBlank()) " • ${content.attribution}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftGrayText
                                    )
                                }
                            }
                        } else {
                            // Unsynchronized static lyrics (NEVER fake sync!)
                            val plainLines = remember(content.plainText) {
                                content.plainText.lines().filter { it.isNotBlank() }
                            }
                            LiquidGlassSurface(
                                glassIntensity = glassIntensity,
                                overrideAlpha = 0.88f,
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text(
                                            text = "Paroles statiques (non synchronisées) • ${content.provider}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = OffWhiteText.copy(alpha = 0.85f),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                    plainLines.forEachIndexed { index, lineText ->
                                        val isSelected = index in selectedLineIndices
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSelected) palette.primaryAccent.copy(alpha = 0.24f) else Color.Transparent,
                                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, palette.primaryAccent) else null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable(enabled = quoteSelectionMode && content.redistributionAllowed) {
                                                    if (index in selectedLineIndices) {
                                                        selectedLineIndices.remove(index)
                                                    } else if (selectedLineIndices.size < 4) {
                                                        selectedLineIndices.add(index)
                                                    }
                                                }
                                        ) {
                                            Text(
                                                text = lineText,
                                                style = MaterialTheme.typography.titleLarge.copy(
                                                    lineHeight = 28.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                color = if (isSelected) OffWhiteText else OffWhiteText.copy(alpha = 0.94f),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                    if (content.attribution.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = content.attribution,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SoftGrayText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Minimal bottom playback bar inside Lyrics screen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onTogglePlayPause,
                    shape = RoundedCornerShape(28.dp),
                    color = OffWhiteText,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playbackState.isPlaying) "Pause" else "Lire",
                            tint = ObsidianBlack,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AbstractLuminousLyricsBackground(
    primary: Color,
    secondary: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(color = ObsidianBlack)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(primary.copy(alpha = 0.24f), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.25f),
                radius = size.maxDimension * 0.55f
            ),
            center = Offset(size.width * 0.18f, size.height * 0.25f),
            radius = size.maxDimension * 0.55f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(secondary.copy(alpha = 0.22f), Color.Transparent),
                center = Offset(size.width * 0.85f, size.height * 0.65f),
                radius = size.maxDimension * 0.60f
            ),
            center = Offset(size.width * 0.85f, size.height * 0.65f),
            radius = size.maxDimension * 0.60f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ElectricCyan.copy(alpha = 0.10f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.90f),
                radius = size.maxDimension * 0.45f
            ),
            center = Offset(size.width * 0.5f, size.height * 0.90f),
            radius = size.maxDimension * 0.45f
        )
    }
}
