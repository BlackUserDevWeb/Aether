package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.Album
import com.example.core.model.Artist
import com.example.core.model.LibrarySortOption
import com.example.core.model.FolderGroup
import com.example.core.model.Playlist
import com.example.core.model.Track
import com.example.core.model.TrackMetadataEdit
import com.example.data.preferences.GlassIntensity
import com.example.ui.components.TrackRowItem
import kotlinx.coroutines.flow.Flow
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.LocalAetherPalette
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
    favorites: List<Track>,
    folders: List<FolderGroup>,
    selectedCategory: Int,
    drillDown: LibraryDrillDown,
    onDrillDownChange: (LibraryDrillDown) -> Unit,
    observePlaylistTracks: (Long) -> Flow<List<Track>>,
    searchQuery: String,
    isScanning: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    glassIntensity: GlassIntensity,
    sortOption: LibrarySortOption,
    onSearchQueryChange: (String) -> Unit,
    onSortOptionChange: (LibrarySortOption) -> Unit,
    onOpenSettings: () -> Unit,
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
    onOpenPlaylist: (Playlist) -> Unit,
    onOpenStats: () -> Unit,
    onOpenLibraryTab: (Int) -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current
    val haptic = LocalHapticFeedback.current
    var searchVisible by remember { mutableStateOf(searchQuery.isNotBlank()) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val visibleTracks = remember(allTracks, searchQuery) {
        if (searchQuery.isBlank()) allTracks
        else allTracks.filter { track ->
            track.title.contains(searchQuery, ignoreCase = true) ||
                track.artist.contains(searchQuery, ignoreCase = true) ||
                track.album.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp)
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(42.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    palette.primaryAccent.copy(alpha = 0.24f),
                                    palette.primaryAccent.copy(alpha = 0.07f),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        )
                )
                Image(
                    painter = painterResource(id = R.drawable.ic_aether_foreground),
                    contentDescription = "Logo Aether Music",
                    modifier = Modifier.size(38.dp)
                )
            }

            Spacer(modifier = Modifier.width(9.dp))
            Text(
                text = "AETHER MUSIC",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                ),
                color = OffWhiteText,
                maxLines = 1
            )

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    searchVisible = !searchVisible
                    if (!searchVisible) onSearchQueryChange("")
                },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.035f))))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .testTag("home_search_button")
            ) {
                Icon(
                    imageVector = if (searchVisible) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = "Rechercher",
                    tint = OffWhiteText
                )
            }

            Box {
                IconButton(
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); sortMenuOpen = true },
                    modifier = Modifier
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.035f))))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .testTag("home_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Sort,
                        contentDescription = "Trier les morceaux",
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
                onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpenSettings() },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.White.copy(alpha = 0.035f))))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                    .testTag("home_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Paramètres",
                    tint = OffWhiteText
                )
            }
        }

        if (searchVisible) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                singleLine = true,
                placeholder = {
                    Text("Titre, artiste ou album", color = SoftGrayText)
                },
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = AnthraciteSurface.copy(alpha = 0.68f),
                    unfocusedContainerColor = AnthraciteSurface.copy(alpha = 0.42f),
                    focusedBorderColor = palette.primaryAccent.copy(alpha = 0.58f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                    focusedTextColor = OffWhiteText,
                    unfocusedTextColor = OffWhiteText
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp)
                    .testTag("home_search_input")
            )
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 8.dp),
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == 0,
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpenLibraryTab(0); onSearchQueryChange("") },
                    label = { Text("Songs") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.primaryAccent,
                        selectedLabelColor = Color(0xFF071018),
                        containerColor = AnthraciteSurface.copy(alpha = 0.58f),
                        labelColor = SoftGrayText
                    ),
                    modifier = Modifier.testTag("home_category_songs")
                )
            }
            val categories = listOf(
                "Playlists" to 3,
                "Artists" to 2,
                "Albums" to 1,
                "Favorites" to 4,
                "Folders" to 5
            )
            itemsIndexed(categories) { _, category ->
                FilterChip(
                    selected = selectedCategory == category.second,
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpenLibraryTab(category.second) },
                    label = { Text(category.first) },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = AnthraciteSurface.copy(alpha = 0.58f),
                        labelColor = SoftGrayText
                    )
                )
            }
        }

        if (!hasAudioPermission) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "Autorisation audio requise",
                    color = OffWhiteText,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    "Autorisez l'accès aux fichiers audio pour afficher les morceaux de votre téléphone.",
                    color = SoftGrayText,
                    style = MaterialTheme.typography.bodyMedium
                )
                androidx.compose.material3.Button(onClick = onRequestAudioPermission) {
                    Text("Autoriser l'accès")
                }
            }
        } else if (selectedCategory == 0) {
            if (visibleTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (searchQuery.isBlank()) "Aucun morceau disponible" else "Aucun résultat",
                        color = SoftGrayText,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("home_tracks_list"),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 4.dp,
                        bottom = bottomPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    itemsIndexed(visibleTracks, key = { _, track -> track.id }) { index, track ->
                        TrackRowItem(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            isPlaying = isPlaying,
                            onClick = { onPlayTracks(visibleTracks, index) },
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
            }
        } else {
            LibraryScreen(
                selectedTab = selectedCategory,
                onSelectTab = onOpenLibraryTab,
                drillDown = drillDown,
                onDrillDownChange = onDrillDownChange,
                allTracks = allTracks,
                favorites = favorites,
                albums = albums,
                artists = artists,
                playlists = playlists,
                folders = folders,
                sortOption = sortOption,
                isScanning = isScanning,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                glassIntensity = glassIntensity,
                observePlaylistTracks = observePlaylistTracks,
                onSortOptionChange = onSortOptionChange,
                onScanLibrary = onScanLibrary,
                onPlayTracks = onPlayTracks,
                onToggleFavorite = onToggleFavorite,
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onAddToPlaylistClick = onAddToPlaylistClick,
                onEditArtwork = onEditArtwork,
                onDeleteTrack = onDeleteTrack,
                onEditMetadata = onEditMetadata,
                onCreatePlaylist = onCreatePlaylist,
                onDeletePlaylist = onDeletePlaylist,
                onRemoveFromPlaylist = onRemoveFromPlaylist,
                bottomPadding = bottomPadding,
                showChrome = false,
                modifier = Modifier.weight(1f).fillMaxWidth()
            )
        }
    }
}
