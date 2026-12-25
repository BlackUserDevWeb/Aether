package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.model.Album
import com.example.core.model.Artist
import com.example.core.model.FolderGroup
import com.example.core.model.LibrarySortOption
import com.example.core.model.Playlist
import com.example.core.model.Track
import com.example.core.model.TrackMetadataEdit
import com.example.data.preferences.GlassIntensity
import com.example.ui.components.AetherArtworkImage
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.TrackRowItem
import com.example.ui.components.formatDuration
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText
import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

sealed interface LibraryDrillDown {
    data object None : LibraryDrillDown
    data class AlbumDetail(val album: Album) : LibraryDrillDown
    data class ArtistDetail(val artist: Artist) : LibraryDrillDown
    data class FolderDetail(val folder: FolderGroup) : LibraryDrillDown
    data class PlaylistDetail(val playlist: Playlist) : LibraryDrillDown
}

@Composable
fun LibraryScreen(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    drillDown: LibraryDrillDown,
    onDrillDownChange: (LibraryDrillDown) -> Unit,
    allTracks: List<Track>,
    favorites: List<Track>,
    albums: List<Album>,
    artists: List<Artist>,
    playlists: List<Playlist>,
    folders: List<FolderGroup>,
    sortOption: LibrarySortOption,
    isScanning: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    glassIntensity: GlassIntensity,
    observePlaylistTracks: (Long) -> Flow<List<Track>>,
    onSortOptionChange: (LibrarySortOption) -> Unit,
    onScanLibrary: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onEditArtwork: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit = {},
    onEditMetadata: (Track, TrackMetadataEdit) -> Unit = { _, _ -> },
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, Long) -> Unit,
    bottomPadding: Dp,
    showChrome: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showCreatePlaylist by remember { mutableStateOf(false) }

    val tabs = listOf("Morceaux", "Albums", "Artistes", "Playlists", "Favoris", "Dossiers")

    if (drillDown != LibraryDrillDown.None) {
        BackHandler { onDrillDownChange(LibraryDrillDown.None) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(top = 12.dp)
        ) {
            if (drillDown != LibraryDrillDown.None) {
                LibraryDrillDownView(
                    drillDown = drillDown,
                    allTracks = allTracks,
                    observePlaylistTracks = observePlaylistTracks,
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    glassIntensity = glassIntensity,
                    bottomPadding = bottomPadding,
                    onBack = { onDrillDownChange(LibraryDrillDown.None) },
                    onPlayTracks = onPlayTracks,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onEditArtwork = onEditArtwork,
                    onDeleteTrack = onDeleteTrack,
                    onEditMetadata = onEditMetadata,
                    onDeletePlaylist = {
                        onDeletePlaylist(it)
                        onDrillDownChange(LibraryDrillDown.None)
                    },
                    onRemoveFromPlaylist = onRemoveFromPlaylist
                )
                return@Column
            }

            if (showChrome) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bibliothèque",
                    style = MaterialTheme.typography.headlineMedium,
                    color = OffWhiteText
                )
                Row {
                    Box {
                        IconButton(
                            onClick = { sortMenuOpen = true },
                            modifier = Modifier.testTag("library_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Trier",
                                tint = OffWhiteText
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                            modifier = Modifier.background(AnthraciteSurface)
                        ) {
                            LibrarySortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (option == sortOption) palette.primaryAccent else OffWhiteText
                                        )
                                    },
                                    onClick = {
                                        sortMenuOpen = false
                                        onSortOptionChange(option)
                                    }
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onScanLibrary,
                        enabled = !isScanning,
                        modifier = Modifier.testTag("library_rescan_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Relancer le scan audio",
                            tint = palette.primaryAccent
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Glass Sub-tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(tabs) { index, title ->
                    val selected = index == selectedTab
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectTab(index) },
                        label = { Text(title) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.primaryAccent.copy(alpha = 0.22f),
                            selectedLabelColor = palette.primaryAccent,
                            containerColor = AnthraciteSurface.copy(alpha = 0.65f),
                            labelColor = SoftGrayText
                        ),
                        modifier = Modifier.testTag("library_tab_$index")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            }

            when (selectedTab) {
                0 -> TrackListSection(
                    tracks = allTracks,
                    emptyText = "Aucun morceau détecté dans la bibliothèque.",
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    bottomPadding = bottomPadding,
                    onPlayTracks = onPlayTracks,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onEditArtwork = onEditArtwork,
                    onDeleteTrack = onDeleteTrack,
                    onEditMetadata = onEditMetadata
                )

                1 -> {
                    if (albums.isEmpty()) {
                        EmptyLibraryNotice("Aucun album disponible.", glassIntensity)
                    } else {
                        LazyVerticalGrid(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            columns = GridCells.Adaptive(minSize = 152.dp),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                bottom = bottomPadding
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(albums, key = { "${it.albumId}:${it.name}" }) { album ->
                                LiquidGlassSurface(
                                    glassIntensity = glassIntensity,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { onDrillDownChange(LibraryDrillDown.AlbumDetail(album)) }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        AetherArtworkImage(
                                            artworkPath = album.artworkPath,
                                            artworkUri = album.artworkUri,
                                            contentDescription = album.name,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(136.dp),
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            album.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = OffWhiteText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${album.artist} • ${album.trackCount} titre(s)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SoftGrayText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    if (artists.isEmpty()) {
                        EmptyLibraryNotice("Aucun artiste disponible.", glassIntensity)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(artists, key = { it.name }) { artist ->
                                LiquidGlassSurface(
                                    glassIntensity = glassIntensity,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onDrillDownChange(LibraryDrillDown.ArtistDetail(artist)) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Person,
                                            contentDescription = null,
                                            tint = palette.primaryAccent,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(artist.name, style = MaterialTheme.typography.titleMedium, color = OffWhiteText)
                                            Text(
                                                "${artist.albumCount} album(s) • ${artist.trackCount} titre(s)",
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

                3 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            OutlinedButton(
                                onClick = { showCreatePlaylist = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("library_create_playlist_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Nouvelle playlist")
                            }
                        }
                        if (playlists.isEmpty()) {
                            item {
                                EmptyLibraryNotice("Aucune playlist créée.", glassIntensity)
                            }
                        } else {
                            items(playlists, key = { it.id }) { playlist ->
                                LiquidGlassSurface(
                                    glassIntensity = glassIntensity,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onDrillDownChange(LibraryDrillDown.PlaylistDetail(playlist)) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AetherArtworkImage(
                                            artworkPath = playlist.coverPath,
                                            contentDescription = playlist.name,
                                            modifier = Modifier.size(56.dp),
                                            cornerRadius = 12.dp
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(playlist.name, style = MaterialTheme.typography.titleMedium, color = OffWhiteText)
                                            Text("${playlist.trackCount} titre(s)", style = MaterialTheme.typography.bodySmall, color = SoftGrayText)
                                        }
                                        IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer", tint = SoftGrayText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> TrackListSection(
                    tracks = favorites,
                    emptyText = "Aucun morceau favori pour le moment.",
                    currentTrackId = currentTrackId,
                    isPlaying = isPlaying,
                    bottomPadding = bottomPadding,
                    onPlayTracks = onPlayTracks,
                    onToggleFavorite = onToggleFavorite,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onAddToPlaylistClick = onAddToPlaylistClick,
                    onEditArtwork = onEditArtwork,
                    onDeleteTrack = onDeleteTrack,
                    onEditMetadata = onEditMetadata
                )

                5 -> {
                    if (folders.isEmpty()) {
                        EmptyLibraryNotice("Aucun dossier audio indexé.", glassIntensity)
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(folders, key = { it.folderPath }) { folder ->
                                LiquidGlassSurface(
                                    glassIntensity = glassIntensity,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onDrillDownChange(LibraryDrillDown.FolderDetail(folder)) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = palette.primaryAccent,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(folder.folderName, style = MaterialTheme.typography.titleMedium, color = OffWhiteText)
                                            Text(
                                                "${folder.trackCount} titre(s) • ${formatDuration(folder.totalDurationMs)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SoftGrayText
                                            )
                                            Text(
                                                folder.folderPath,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SoftGrayText.copy(alpha = 0.7f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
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
private fun TrackListSection(
    tracks: List<Track>,
    emptyText: String,
    currentTrackId: Long?,
    isPlaying: Boolean,
    bottomPadding: Dp,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onEditArtwork: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onEditMetadata: (Track, TrackMetadataEdit) -> Unit
) {
    val palette = LocalAetherPalette.current
    if (tracks.isEmpty()) {
        EmptyLibraryNotice(emptyText, GlassIntensity.BALANCED)
        return
    }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val currentIndex = tracks.indexOfFirst { it.id == currentTrackId }
    LaunchedEffect(currentTrackId, tracks) {
        if (currentIndex >= 0) listState.animateScrollToItem(currentIndex + 1)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val railHeight = maxHeight * 0.72f
        val scrollFraction = if (tracks.size <= 1) 0f else {
            ((listState.firstVisibleItemIndex - 1).coerceAtLeast(0).toFloat() /
                (tracks.size - 1).toFloat()).coerceIn(0f, 1f)
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 12.dp, end = 34.dp, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onPlayTracks(tracks, 0) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primaryAccent,
                            contentColor = ObsidianBlack
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tout lire")
                    }
                    OutlinedButton(
                        onClick = { onPlayTracks(tracks.shuffled(), 0) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Aléatoire")
                    }
                }
            }
            itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
                TrackRowItem(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    isPlaying = isPlaying,
                    onClick = { onPlayTracks(tracks, idx) },
                    onToggleFavorite = { onToggleFavorite(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { onAddToPlaylistClick(track) },
                    onEditArtwork = { onEditArtwork(track) },
                    onDeleteTrack = { onDeleteTrack(track) },
                    onEditMetadata = onEditMetadata
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 4.dp)
                .width(26.dp)
                .height(railHeight)
                .pointerInput(tracks.size, railHeight) {
                    fun scrollTo(y: Float) {
                        val fraction = (y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        val target = 1 + (fraction * (tracks.size - 1)).toInt()
                        scope.launch { listState.scrollToItem(target.coerceIn(1, tracks.size)) }
                    }
                    detectVerticalDragGestures(
                        onDragStart = { scrollTo(it.y) },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            scrollTo(change.position.y)
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(SoftGrayText.copy(alpha = 0.35f))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = railHeight * scrollFraction)
                    .size(width = 12.dp, height = 28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.primaryAccent)
            )
        }
    }
}

@Composable
private fun LibraryDrillDownView(
    drillDown: LibraryDrillDown,
    allTracks: List<Track>,
    observePlaylistTracks: (Long) -> Flow<List<Track>>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    glassIntensity: GlassIntensity,
    bottomPadding: Dp,
    onBack: () -> Unit,
    onPlayTracks: (List<Track>, Int) -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onEditArtwork: (Track) -> Unit,
    onDeleteTrack: (Track) -> Unit,
    onEditMetadata: (Track, TrackMetadataEdit) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRemoveFromPlaylist: (Long, Long) -> Unit
) {
    val palette = LocalAetherPalette.current
    val tracks: List<Track> = when (drillDown) {
        is LibraryDrillDown.AlbumDetail -> allTracks.filter { it.albumId == drillDown.album.albumId && it.album == drillDown.album.name }
        is LibraryDrillDown.ArtistDetail -> allTracks.filter { it.artist == drillDown.artist.name }
        is LibraryDrillDown.FolderDetail -> allTracks.filter { (File(it.filePath).parent ?: it.folderName) == drillDown.folder.folderPath }
        is LibraryDrillDown.PlaylistDetail -> {
            val plTracks by observePlaylistTracks(drillDown.playlist.id).collectAsState(initial = emptyList())
            plTracks
        }
        LibraryDrillDown.None -> emptyList()
    }

    val title = when (drillDown) {
        is LibraryDrillDown.AlbumDetail -> drillDown.album.name
        is LibraryDrillDown.ArtistDetail -> drillDown.artist.name
        is LibraryDrillDown.FolderDetail -> drillDown.folder.folderName
        is LibraryDrillDown.PlaylistDetail -> drillDown.playlist.name
        LibraryDrillDown.None -> ""
    }

    val subtitle = when (drillDown) {
        is LibraryDrillDown.AlbumDetail -> "${drillDown.album.artist} • ${tracks.size} titre(s)"
        is LibraryDrillDown.ArtistDetail -> "${tracks.size} titre(s)"
        is LibraryDrillDown.FolderDetail -> drillDown.folder.folderPath
        is LibraryDrillDown.PlaylistDetail -> "${tracks.size} titre(s)"
        LibraryDrillDown.None -> ""
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("drilldown_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = OffWhiteText)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = OffWhiteText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SoftGrayText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (drillDown is LibraryDrillDown.PlaylistDetail) {
                IconButton(onClick = { onDeletePlaylist(drillDown.playlist.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer la playlist", tint = SoftGrayText)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (tracks.isEmpty()) {
            EmptyLibraryNotice("Aucun titre dans cette section.", glassIntensity)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { onPlayTracks(tracks, 0) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.primaryAccent,
                                contentColor = ObsidianBlack
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lire")
                        }
                        OutlinedButton(
                            onClick = { onPlayTracks(tracks.shuffled(), 0) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Aléatoire")
                        }
                    }
                }
                itemsIndexed(tracks, key = { _, t -> t.id }) { idx, track ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.weight(1f)) {
                            TrackRowItem(
                                track = track,
                                isCurrent = track.id == currentTrackId,
                                isPlaying = isPlaying,
                                onClick = { onPlayTracks(tracks, idx) },
                                onToggleFavorite = { onToggleFavorite(track) },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onAddToPlaylist = { onAddToPlaylistClick(track) },
                                onEditArtwork = { onEditArtwork(track) },
                                onDeleteTrack = { onDeleteTrack(track) },
                                onEditMetadata = onEditMetadata
                            )
                        }
                        if (drillDown is LibraryDrillDown.PlaylistDetail) {
                            IconButton(
                                onClick = { onRemoveFromPlaylist(drillDown.playlist.id, track.id) }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Retirer", tint = SoftGrayText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryNotice(message: String, glassIntensity: GlassIntensity) {
    LiquidGlassSurface(
        glassIntensity = glassIntensity,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = SoftGrayText,
            modifier = Modifier.padding(20.dp)
        )
    }
}
