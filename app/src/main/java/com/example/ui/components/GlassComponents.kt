package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.R
import com.example.core.model.Playlist
import com.example.core.model.Track
import com.example.data.preferences.GlassIntensity
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.GlassBorderSubtle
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
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ObsidianBlack)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    dominantColor.copy(alpha = 0.55f),
                    ObsidianBlack.copy(alpha = 0f)
                ),
                center = Offset(size.width * 0.2f, size.height * 0.14f),
                radius = size.maxDimension * 0.65f
            ),
            radius = size.maxDimension * 0.65f,
            center = Offset(size.width * 0.2f, size.height * 0.14f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.11f),
                    ObsidianBlack.copy(alpha = 0f)
                ),
                center = Offset(size.width * 0.85f, size.height * 0.28f),
                radius = size.maxDimension * 0.50f
            ),
            radius = size.maxDimension * 0.50f,
            center = Offset(size.width * 0.85f, size.height * 0.28f)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    secondaryColor.copy(alpha = 0.10f),
                    ObsidianBlack.copy(alpha = 0f)
                ),
                center = Offset(size.width * 0.3f, size.height * 0.85f),
                radius = size.maxDimension * 0.55f
            ),
            radius = size.maxDimension * 0.55f,
            center = Offset(size.width * 0.3f, size.height * 0.85f)
        )
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    glassIntensity: GlassIntensity = GlassIntensity.BALANCED,
    highlighted: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalAetherPalette.current
    val fillAlpha = when (glassIntensity) {
        GlassIntensity.SUBTLE -> 0.55f
        GlassIntensity.BALANCED -> 0.72f
        GlassIntensity.DEEP -> 0.88f
    }
    val borderColor = if (highlighted) {
        palette.primaryAccent.copy(alpha = 0.45f)
    } else {
        GlassBorderSubtle
    }

    Surface(
        modifier = modifier,
        shape = shape,
        color = AnthraciteSurface.copy(alpha = fillAlpha),
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = Modifier.background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.05f),
                        Color.Transparent
                    )
                )
            ),
            content = content
        )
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
    onFetchArtwork: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) palette.primaryAccent.copy(alpha = 0.12f)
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
                modifier = Modifier.background(AnthraciteSurface)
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
                    text = { Text("Rechercher la pochette", color = OffWhiteText) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Album, contentDescription = null, tint = SoftGrayText)
                    },
                    onClick = {
                        menuExpanded = false
                        onFetchArtwork()
                    }
                )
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
