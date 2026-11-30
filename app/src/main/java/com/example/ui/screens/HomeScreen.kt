package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.Album
import com.example.core.model.Artist
import com.example.core.model.Playlist
import com.example.core.model.Track
import com.example.data.preferences.GlassIntensity
import com.example.ui.components.AetherArtworkImage
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.TrackRowItem
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText

@Composable
fun HomeScreen(
    hasAudioPermission: Boolean,
    onRequestAudioPermission: () -> Unit,
    allTracks: List<Track>,
    recentlyPlayed: List<Track>,
    mostPlayed: List<Track>,
    playlists: List<Playlist>,
    albums: List<Album>,
    artists: List<Artist>,
    searchQuery: String,
    isScanning: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    glassIntensity: GlassIntensity,
    onSearchQueryChange: (String) -> Unit,
    onScanLibrary: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onFetchArtwork: (Track) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenStats: () -> Unit,
    onOpenLibraryTab: (Int) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current
    var showCreatePlaylist by remember { mutableStateOf(false) }

    val searchResultsTracks = remember(searchQuery, allTracks) {
        if (searchQuery.isBlank()) emptyList()
        else allTracks.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true)
        }
    }

    val searchResultsAlbums = remember(searchQuery, albums) {
        if (searchQuery.isBlank()) emptyList()
        else albums.filter {
            it.name.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true)
        }
    }

    val searchResultsArtists = remember(searchQuery, artists) {
        if (searchQuery.isBlank()) emptyList()
        else artists.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Aether",
                            style = MaterialTheme.typography.displaySmall,
                            color = OffWhiteText
                        )
                        Text(
                            text = "${allTracks.size} titre(s) dans votre bibliothèque",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftGrayText
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onOpenStats,
                            modifier = Modifier.testTag("home_stats_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = "Statistiques d'écoute",
                                tint = OffWhiteText
                            )
                        }
                        IconButton(
                            onClick = onScanLibrary,
                            enabled = !isScanning,
                            modifier = Modifier.testTag("home_scan_button")
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.primaryAccent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Scanner les fichiers audio",
                                    tint = palette.primaryAccent
                                )
                            }
                        }
                    }
                }
            }

            if (!hasAudioPermission) {
                item {
                    LiquidGlassSurface(
                        glassIntensity = glassIntensity,
                        highlighted = true,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = palette.primaryAccent
                                )
                                Text(
                                    text = "Autorisation audio requise",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OffWhiteText
                                )
                            }
                            Text(
                                text = "Autorisez l'accès aux fichiers audio locaux pour détecter automatiquement vos morceaux, albums et pochettes intégrées.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftGrayText
                            )
                            Button(
                                onClick = onRequestAudioPermission,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.primaryAccent,
                                    contentColor = ObsidianBlack
                                ),
                                modifier = Modifier.testTag("grant_audio_permission_button")
                            ) {
                                Text("Autoriser l'accès audio", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Glass Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            "Rechercher un titre, un artiste ou un album",
                            color = SoftGrayText
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = palette.primaryAccent
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Effacer la recherche",
                                    tint = SoftGrayText
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = AnthraciteSurface.copy(alpha = 0.78f),
                        unfocusedContainerColor = AnthraciteSurface.copy(alpha = 0.56f),
                        focusedBorderColor = palette.primaryAccent.copy(alpha = 0.65f),
                        unfocusedBorderColor = GlassBorderSubtle,
                        focusedTextColor = OffWhiteText,
                        unfocusedTextColor = OffWhiteText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }

            if (searchQuery.isNotBlank()) {
                if (searchResultsTracks.isEmpty() && searchResultsAlbums.isEmpty() && searchResultsArtists.isEmpty()) {
                    item {
                        LiquidGlassSurface(glassIntensity = glassIntensity, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Aucun résultat pour « $searchQuery ».",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftGrayText,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    if (searchResultsTracks.isNotEmpty()) {
                        item {
                            SectionTitle(title = "Morceaux (${searchResultsTracks.size})")
                        }
                        itemsIndexed(searchResultsTracks.take(20), key = { _, t -> t.id }) { idx, track ->
                            TrackRowItem(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying,
                                onClick = { onPlayTracks(searchResultsTracks, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylistClick(track) },
                                onFetchArtwork = { onFetchArtwork(track) }
                            )
                        }
                    }
                    if (searchResultsAlbums.isNotEmpty()) {
                        item { SectionTitle(title = "Albums (${searchResultsAlbums.size})") }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(searchResultsAlbums, key = { it.albumId }) { album ->
                                    AlbumCompactCard(
                                        album = album,
                                        glassIntensity = glassIntensity,
                                        onClick = {
                                            val albumTracks = allTracks.filter { it.albumId == album.albumId }
                                            if (albumTracks.isNotEmpty()) onPlayTracks(albumTracks, 0)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (searchResultsArtists.isNotEmpty()) {
                        item { SectionTitle(title = "Artistes (${searchResultsArtists.size})") }
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(searchResultsArtists, key = { it.name }) { artist ->
                                    LiquidGlassSurface(
                                        glassIntensity = glassIntensity,
                                        modifier = Modifier.clickable {
                                            val artistTracks = allTracks.filter { it.artist == artist.name }
                                            if (artistTracks.isNotEmpty()) onPlayTracks(artistTracks, 0)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.primaryAccent)
                                            Column {
                                                Text(artist.name, color = OffWhiteText, style = MaterialTheme.typography.titleSmall)
                                                Text("${artist.trackCount} titre(s)", color = SoftGrayText, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Quick Library Shortcuts
                item {
                    SectionTitle(title = "Accès rapide")
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            QuickAccessPill(
                                icon = Icons.Rounded.LibraryMusic,
                                label = "Morceaux",
                                count = allTracks.size,
                                glassIntensity = glassIntensity,
                                onClick = { onOpenLibraryTab(0) }
                            )
                        }
                        item {
                            QuickAccessPill(
                                icon = Icons.Rounded.Album,
                                label = "Albums",
                                count = albums.size,
                                glassIntensity = glassIntensity,
                                onClick = { onOpenLibraryTab(1) }
                            )
                        }
                        item {
                            QuickAccessPill(
                                icon = Icons.Rounded.Person,
                                label = "Artistes",
                                count = artists.size,
                                glassIntensity = glassIntensity,
                                onClick = { onOpenLibraryTab(2) }
                            )
                        }
                        item {
                            QuickAccessPill(
                                icon = Icons.Rounded.Favorite,
                                label = "Favoris",
                                count = allTracks.count { it.isFavorite },
                                glassIntensity = glassIntensity,
                                onClick = { onOpenLibraryTab(4) }
                            )
                        }
                        item {
                            QuickAccessPill(
                                icon = Icons.Rounded.Folder,
                                label = "Dossiers",
                                count = null,
                                glassIntensity = glassIntensity,
                                onClick = { onOpenLibraryTab(5) }
                            )
                        }
                    }
                }

                // Recently Played
                if (recentlyPlayed.isNotEmpty()) {
                    item {
                        SectionTitle(title = "Écoutés récemment")
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            itemsIndexed(recentlyPlayed, key = { _, t -> t.id }) { idx, track ->
                                TrackSquareCard(
                                    track = track,
                                    isCurrent = track.id == currentTrackId,
                                    glassIntensity = glassIntensity,
                                    onClick = { onPlayTracks(recentlyPlayed, idx) }
                                )
                            }
                        }
                    }
                }

                // Playlists
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(title = "Playlists")
                        TextButton(
                            onClick = { showCreatePlaylist = true },
                            modifier = Modifier.testTag("home_create_playlist_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Créer")
                        }
                    }
                    if (playlists.isEmpty()) {
                        LiquidGlassSurface(
                            glassIntensity = glassIntensity,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showCreatePlaylist = true }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = palette.primaryAccent
                                )
                                Column {
                                    Text(
                                        "Créer votre première playlist",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = OffWhiteText
                                    )
                                    Text(
                                        "Regroupez vos morceaux par ambiance ou moment.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SoftGrayText
                                    )
                                }
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(playlists, key = { it.id }) { playlist ->
                                LiquidGlassSurface(
                                    glassIntensity = glassIntensity,
                                    modifier = Modifier
                                        .width(164.dp)
                                        .clickable { onOpenPlaylist(playlist) }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        AetherArtworkImage(
                                            artworkPath = playlist.coverPath,
                                            contentDescription = playlist.name,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(104.dp),
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            playlist.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = OffWhiteText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${playlist.trackCount} titre(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SoftGrayText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Most Played
                if (mostPlayed.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionTitle(title = "Les plus écoutés")
                            TextButton(onClick = onOpenStats) {
                                Text("Statistiques")
                            }
                        }
                    }
                    itemsIndexed(mostPlayed.take(6), key = { _, t -> t.id }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isPlaying = isPlaying,
                            onClick = { onPlayTracks(mostPlayed, idx) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylistClick(track) },
                            onFetchArtwork = { onFetchArtwork(track) }
                        )
                    }
                } else if (allTracks.isEmpty() && hasAudioPermission) {
                    item {
                        LiquidGlassSurface(glassIntensity = glassIntensity, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Aucun fichier musical détecté",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = OffWhiteText
                                )
                                Text(
                                    text = "Aether exclut automatiquement les sonneries, notifications et messages vocaux. Ajoutez vos fichiers audio dans le dossier Music et relancez le scan.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SoftGrayText
                                )
                                Button(
                                    onClick = onScanLibrary,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.primaryAccent,
                                        contentColor = ObsidianBlack
                                    )
                                ) {
                                    Text("Relancer le scan")
                                }
                            }
                        }
                    }
                } else if (allTracks.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionTitle(title = "À découvrir dans votre bibliothèque")
                            TextButton(onClick = { onPlayTracks(allTracks.shuffled(), 0) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Lecture aléatoire")
                            }
                        }
                    }
                    itemsIndexed(allTracks.take(8), key = { _, t -> t.id }) { idx, track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isPlaying = isPlaying,
                            onClick = { onPlayTracks(allTracks, idx) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onAddToPlaylist = { onAddToPlaylistClick(track) },
                            onFetchArtwork = { onFetchArtwork(track) }
                        )
                    }
                }
            }
        }
    }

    if (showCreatePlaylist) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylist = false },
            onCreate = onCreatePlaylist
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = OffWhiteText
    )
}

@Composable
private fun QuickAccessPill(
    icon: ImageVector,
    label: String,
    count: Int?,
    glassIntensity: GlassIntensity,
    onClick: () -> Unit
) {
    val palette = LocalAetherPalette.current
    LiquidGlassSurface(
        glassIntensity = glassIntensity,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = OffWhiteText)
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = SoftGrayText
                )
            }
        }
    }
}

@Composable
private fun TrackSquareCard(
    track: Track,
    isCurrent: Boolean,
    glassIntensity: GlassIntensity,
    onClick: () -> Unit
) {
    val palette = LocalAetherPalette.current
    LiquidGlassSurface(
        glassIntensity = glassIntensity,
        highlighted = isCurrent,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .width(142.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AetherArtworkImage(
                artworkPath = track.artworkPath,
                artworkUri = track.artworkUri,
                contentDescription = track.album,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp),
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isCurrent) palette.primaryAccent else OffWhiteText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = SoftGrayText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AlbumCompactCard(
    album: Album,
    glassIntensity: GlassIntensity,
    onClick: () -> Unit
) {
    LiquidGlassSurface(
        glassIntensity = glassIntensity,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            AetherArtworkImage(
                artworkPath = album.artworkPath,
                artworkUri = album.artworkUri,
                contentDescription = album.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(122.dp),
                cornerRadius = 12.dp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleSmall,
                color = OffWhiteText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = album.artist,
                style = MaterialTheme.typography.bodySmall,
                color = SoftGrayText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
