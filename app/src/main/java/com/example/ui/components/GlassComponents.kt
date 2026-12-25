package com.example.ui.components

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.MainTab
import com.example.R
import com.example.core.model.ArtworkSource
import com.example.core.model.Playlist
import com.example.core.model.Track
import com.example.core.model.TrackMetadataEdit
import com.example.data.preferences.GlassIntensity
import com.example.ui.theme.AnthraciteElevated
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText
import java.io.File
import java.util.Locale

@Composable
fun AmbientBackdrop(
    dominantColor: Color,
    accentColor: Color,
    secondaryColor: Color,
    artworkPath: String? = null,
    artworkBlurAlpha: Float = 0.24f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val validArtworkFile = remember(artworkPath) {
        artworkPath?.takeIf { File(it).exists() }?.let { File(it) }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(color = ObsidianBlack)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        dominantColor.copy(alpha = 0.58f),
                        ObsidianBlack.copy(alpha = 0f)
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.maxDimension * 0.68f
                ),
                radius = size.maxDimension * 0.68f,
                center = Offset(size.width * 0.18f, size.height * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.14f),
                        ObsidianBlack.copy(alpha = 0f)
                    ),
                    center = Offset(size.width * 0.88f, size.height * 0.26f),
                    radius = size.maxDimension * 0.52f
                ),
                radius = size.maxDimension * 0.52f,
                center = Offset(size.width * 0.88f, size.height * 0.26f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.12f),
                        ObsidianBlack.copy(alpha = 0f)
                    ),
                    center = Offset(size.width * 0.28f, size.height * 0.86f),
                    radius = size.maxDimension * 0.58f
                ),
                radius = size.maxDimension * 0.58f,
                center = Offset(size.width * 0.28f, size.height * 0.86f)
            )
        }

        if (validArtworkFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(validArtworkFile)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(72.dp)
                        } else {
                            Modifier
                        }
                    )
                    .alpha(artworkBlurAlpha)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.48f),
                                ObsidianBlack.copy(alpha = 0.78f),
                                ObsidianBlack.copy(alpha = 0.94f)
                            )
                        )
                    )
            )
        }
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    highlighted: Boolean = false,
    overrideAlpha: Float? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalAetherPalette.current
    val fillAlpha = overrideAlpha ?: when (glassIntensity) {
        GlassIntensity.SUBTLE -> 0.60f
        GlassIntensity.BALANCED -> 0.76f
        GlassIntensity.DEEP -> 0.90f
    }

    val borderBrush = if (highlighted) {
        Brush.linearGradient(
            colors = listOf(
                palette.primaryAccent.copy(alpha = 0.62f),
                Color.White.copy(alpha = 0.18f),
                palette.primaryAccent.copy(alpha = 0.28f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.03f)
            )
        )
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = AnthraciteSurface.copy(alpha = fillAlpha),
        border = BorderStroke(1.dp, borderBrush),
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.01f),
                        Color.Transparent
                    )
                )
            ),
            content = content
        )
    }
}

@Composable
fun AetherTopNavigationHeader(
    selectedTab: MainTab,
    isStatsOpen: Boolean,
    glassIntensity: GlassIntensity,
    onSelectTab: (MainTab) -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current

    LiquidGlassSurface(
        glassIntensity = glassIntensity,
        shape = RoundedCornerShape(24.dp),
        overrideAlpha = when (glassIntensity) {
            GlassIntensity.SUBTLE -> 0.68f
            GlassIntensity.BALANCED -> 0.82f
            GlassIntensity.DEEP -> 0.92f
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("top_glass_nav")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.primaryAccent.copy(alpha = 0.14f))
                        .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_aether_foreground),
                        contentDescription = "Aether Music",
                        modifier = Modifier.size(27.dp)
                    )
                }
                Text(
                    text = "AETHER MUSIC",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = OffWhiteText,
                    maxLines = 1
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onOpenStats,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (isStatsOpen) palette.primaryAccent.copy(alpha = 0.18f)
                            else Color.Transparent
                        )
                        .minimumInteractiveComponentSize()
                        .testTag("top_nav_stats")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BarChart,
                        contentDescription = "Statistiques",
                        tint = if (isStatsOpen) palette.primaryAccent else SoftGrayText,
                        modifier = Modifier.size(21.dp)
                    )
                }

                IconButton(
                    onClick = { onSelectTab(MainTab.SETTINGS) },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (selectedTab == MainTab.SETTINGS && !isStatsOpen) {
                                palette.primaryAccent.copy(alpha = 0.18f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .minimumInteractiveComponentSize()
                        .testTag("top_nav_settings")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Paramètres",
                        tint = if (selectedTab == MainTab.SETTINGS && !isStatsOpen) palette.primaryAccent else SoftGrayText,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TopSegmentTab(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent,
        animationSpec = tween(220),
        label = "top_tab_bg"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) OffWhiteText else SoftGrayText,
        animationSpec = tween(220),
        label = "top_tab_fg"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)) else null,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AetherArtworkImage(
    artworkPath: String?,
    artworkUri: String? = null,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 14.dp
) {
    val context = LocalContext.current
    val model: Any = remember(artworkPath, artworkUri) {
        artworkPath?.takeIf { File(it).exists() }
            ?: artworkUri
            ?: R.drawable.img_default_cover
    }

    AsyncImage(
        model = ImageRequest.Builder(context)
            .data(model)
            .crossfade(true)
            .error(R.drawable.img_default_cover)
            .fallback(R.drawable.img_default_cover)
            .build(),
        contentDescription = contentDescription,
        placeholder = painterResource(id = R.drawable.img_default_cover),
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(AnthraciteSurface)
    )
}

@Composable
fun TrackRowItem(
    track: Track,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEditArtwork: () -> Unit,
    onDeleteTrack: () -> Unit = {},
    onEditMetadata: (Track, TrackMetadataEdit) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showMetadataEditor by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) palette.primaryAccent.copy(alpha = 0.14f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(contentAlignment = Alignment.Center) {
            AetherArtworkImage(
                artworkPath = track.artworkPath,
                artworkUri = track.artworkUri,
                contentDescription = track.album,
                modifier = Modifier.size(52.dp),
                cornerRadius = 12.dp
            )
            if (isCurrent && isPlaying) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(palette.primaryAccent)
                        .align(Alignment.BottomEnd)
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isCurrent) palette.primaryAccent else OffWhiteText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.artist} • ${formatDuration(track.durationMs)}",
                style = MaterialTheme.typography.bodySmall,
                color = SoftGrayText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favori",
                tint = if (track.isFavorite) palette.primaryAccent else SoftGrayText,
                modifier = Modifier.size(20.dp)
            )
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Options du morceau",
                    tint = SoftGrayText,
                    modifier = Modifier.size(20.dp)
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(AnthraciteElevated)
            ) {
                DropdownMenuItem(
                    text = { Text("Lire ensuite", color = OffWhiteText) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = palette.primaryAccent)
                    },
                    onClick = {
                        menuExpanded = false
                        onPlayNext()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Ajouter à la file", color = OffWhiteText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = SoftGrayText)
                    },
                    onClick = {
                        menuExpanded = false
                        onAddToQueue()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Ajouter à une playlist", color = OffWhiteText) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = SoftGrayText)
                    },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Supprimer définitivement", color = MaterialTheme.colorScheme.error) },
                    leadingIcon = {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    },
                    onClick = {
                        menuExpanded = false
                        showDeleteConfirmation = true
                    }
                )
                DropdownMenuItem(
                    text = { Text("Modifier les métadonnées", color = OffWhiteText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = palette.primaryAccent)
                    },
                    onClick = {
                        menuExpanded = false
                        showMetadataEditor = true
                    }
                )
                DropdownMenuItem(
                    text = { Text("Modifier la pochette", color = OffWhiteText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.primaryAccent)
                    },
                    onClick = {
                        menuExpanded = false
                        onEditArtwork()
                    }
                )
            }
        }
    }

    if (showMetadataEditor) {
        TrackMetadataEditorDialog(
            track = track,
            onDismiss = { showMetadataEditor = false },
            onSave = { metadata ->
                showMetadataEditor = false
                onEditMetadata(track, metadata)
            }
        )
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Supprimer le fichier audio ?") },
            text = {
                Text("« ${track.title} » sera supprimé définitivement du téléphone. Cette action est irréversible.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    onDeleteTrack()
                }) {
                    Text("Supprimer", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Annuler")
                }
            }
        )
    }
}

@Composable
private fun TrackMetadataEditorDialog(
    track: Track,
    onDismiss: () -> Unit,
    onSave: (TrackMetadataEdit) -> Unit
) {
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var genre by remember(track.id) { mutableStateOf("") }
    var year by remember(track.id) { mutableStateOf(track.year.takeIf { it > 0 }?.toString().orEmpty()) }
    var trackNumber by remember(track.id) { mutableStateOf(track.trackNumber.takeIf { it > 0 }?.toString().orEmpty()) }
    var artworkUri by remember(track.id) { mutableStateOf<String?>(null) }
    val artworkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> artworkUri = uri?.toString() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Métadonnées audio") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(title, { title = it }, label = { Text("Titre") }, singleLine = true)
                OutlinedTextField(artist, { artist = it }, label = { Text("Artiste") }, singleLine = true)
                OutlinedTextField(album, { album = it }, label = { Text("Album") }, singleLine = true)
                OutlinedTextField(genre, { genre = it }, label = { Text("Genre") }, singleLine = true)
                OutlinedTextField(year, { year = it.filter(Char::isDigit).take(4) }, label = { Text("Année") }, singleLine = true)
                OutlinedTextField(trackNumber, { trackNumber = it.filter(Char::isDigit).take(3) }, label = { Text("Numéro de piste") }, singleLine = true)
                OutlinedButton(
                    onClick = {
                        artworkPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (artworkUri == null) "Remplacer la pochette intégrée" else "Nouvelle pochette sélectionnée")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank() && artist.isNotBlank(),
                onClick = {
                    onSave(
                        TrackMetadataEdit(
                            title = title,
                            artist = artist,
                            album = album,
                            genre = genre,
                            year = year,
                            trackNumber = trackNumber,
                            artworkUri = artworkUri
                        )
                    )
                }
            ) {
                Text("Enregistrer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverArtEditorSheet(
    track: Track,
    glassIntensity: GlassIntensity,
    onDismiss: () -> Unit,
    onApplyArtwork: (Track, Uri) -> Unit,
    onRemoveCustomArtwork: (Track) -> Unit
) {
    val context = LocalContext.current
    val palette = LocalAetherPalette.current
    var previewUri by remember(track.id) { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            previewUri = uri
        }
    }

    val sourceLabel = when {
        previewUri != null -> "Aperçu sélectionné (non appliqué)"
        track.artworkSource == ArtworkSource.CUSTOM -> "Pochette personnalisée active"
        track.artworkSource == ArtworkSource.EMBEDDED -> "Pochette intégrée au fichier audio"
        track.artworkSource == ArtworkSource.NONE -> "Aucune pochette locale"
        else -> "Pochette récupérée automatiquement"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AnthraciteSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Modifier la pochette",
                style = MaterialTheme.typography.titleLarge,
                color = OffWhiteText
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = OffWhiteText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} • $sourceLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (previewUri != null || track.artworkSource == ArtworkSource.CUSTOM) {
                        palette.primaryAccent
                    } else {
                        SoftGrayText
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LiquidGlassSurface(
                glassIntensity = glassIntensity,
                highlighted = previewUri != null,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.size(216.dp)
            ) {
                val activeUri = previewUri
                if (activeUri != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(activeUri)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Aperçu de la nouvelle pochette",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                } else {
                    AetherArtworkImage(
                        artworkPath = track.artworkPath,
                        artworkUri = track.artworkUri,
                        contentDescription = track.album,
                        cornerRadius = 20.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(6.dp)
                            .aspectRatio(1f)
                    )
                }
            }

            OutlinedButton(
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cover_editor_pick_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (previewUri != null || track.artworkSource == ArtworkSource.CUSTOM) "Remplacer l'image" else "Choisir une image sur l'appareil")
            }

            val pendingUri = previewUri
            if (pendingUri != null) {
                Button(
                    onClick = {
                        onApplyArtwork(track, pendingUri)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.primaryAccent,
                        contentColor = ObsidianBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cover_editor_apply_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Appliquer cette pochette", fontWeight = FontWeight.SemiBold)
                }
            }

            if (track.artworkSource == ArtworkSource.CUSTOM) {
                OutlinedButton(
                    onClick = {
                        onRemoveCustomArtwork(track)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, CoralAlert.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cover_editor_remove_button")
                ) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = CoralAlert,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Supprimer la pochette personnalisée", color = CoralAlert)
                }
            }
        }
    }
}

@Composable
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AnthraciteSurface,
        title = { Text("Nouvelle playlist", color = OffWhiteText) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Nom de la playlist") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name)
                        onDismiss()
                    }
                },
                modifier = Modifier.testTag("confirm_create_playlist")
            ) {
                Text("Créer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Annuler")
            }
        }
    )
}

@Composable
fun AddToPlaylistDialog(
    playlists: List<Playlist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateNew: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AnthraciteSurface,
        title = { Text("Ajouter à une playlist", color = OffWhiteText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (playlists.isEmpty()) {
                    Text(
                        "Aucune playlist pour le moment.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftGrayText
                    )
                } else {
                    playlists.forEach { playlist ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectPlaylist(playlist)
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = LocalAetherPalette.current.primaryAccent
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(playlist.name, color = OffWhiteText, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${playlist.trackCount} titre(s)",
                                    color = SoftGrayText,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
                        label = { Text("Ou créer une playlist") },
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            if (newName.isNotBlank()) {
                                onCreateNew(newName)
                                newName = ""
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Créer", tint = LocalAetherPalette.current.primaryAccent)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        }
    )
}

fun formatDuration(durationMs: Long): String {
    val totalSec = (durationMs.coerceAtLeast(0L) / 1000L)
    val hours = totalSec / 3600L
    val minutes = (totalSec % 3600L) / 60L
    val seconds = totalSec % 60L
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

fun formatListeningHours(durationMs: Long): String {
    val totalMinutes = durationMs / 60_000L
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return when {
        hours > 0 -> "${hours}h ${minutes}min"
        totalMinutes > 0 -> "${totalMinutes} min"
        else -> "${(durationMs / 1000L)} sec"
    }
}

fun formatByteSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes o"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f Ko", kb)
    val mb = kb / 1024.0
    return String.format(Locale.getDefault(), "%.1f Mo", mb)
}
