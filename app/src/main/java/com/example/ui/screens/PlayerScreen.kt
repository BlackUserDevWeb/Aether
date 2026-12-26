package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.RepeatModeOption
import com.example.core.model.Track
import com.example.data.preferences.GlassIntensity
import com.example.player.PlaybackUiState
import com.example.ui.components.AetherArtworkImage
import com.example.ui.components.AmbientBackdrop
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.formatDuration
import com.example.ui.theme.AnthraciteElevated
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playbackState: PlaybackUiState,
    glassIntensity: GlassIntensity,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: (Track) -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenShare: () -> Unit,
    onEditArtwork: (Track) -> Unit,
    onAddToPlaylist: (Track) -> Unit,
    onFindInLibrary: () -> Unit,
    onJumpToQueueIndex: (Int) -> Unit,
    onRemoveFromQueue: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCollapse)

    val track = playbackState.currentTrack
    val palette = LocalAetherPalette.current
    var showQueueSheet by remember { mutableStateOf(false) }
    var topMenuExpanded by remember { mutableStateOf(false) }

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val duration = playbackState.durationMs.coerceAtLeast(1L)
    val currentFraction = if (isDragging) {
        dragFraction
    } else {
        (playbackState.positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AmbientBackdrop(
            dominantColor = playbackState.dynamicColors.dominant,
            accentColor = playbackState.dynamicColors.accent,
            secondaryColor = playbackState.dynamicColors.secondary,
            artworkPath = track?.artworkPath,
            artworkBlurAlpha = 0.34f
        )

        if (track == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Aucun morceau sélectionné", style = MaterialTheme.typography.titleLarge, color = OffWhiteText)
                Spacer(modifier = Modifier.height(12.dp))
                IconButton(onClick = onCollapse) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Fermer", tint = OffWhiteText)
                }
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar with swipe-down collapse
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                if (totalDrag > 90f) {
                                    onCollapse()
                                    totalDrag = 0f
                                }
                            }
                        )
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onCollapse,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_collapse_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Réduire le lecteur",
                        tint = OffWhiteText,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                    Text(
                        text = "EN LECTURE",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftGrayText
                    )
                    Text(
                        text = track.album,
                        style = MaterialTheme.typography.labelLarge,
                        color = OffWhiteText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onFindInLibrary,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("player_find_in_library_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = "Retrouver dans la bibliothèque",
                        tint = OffWhiteText
                    )
                }

                Box {
                    IconButton(
                        onClick = { topMenuExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_more_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options du morceau",
                            tint = OffWhiteText
                        )
                    }

                    DropdownMenu(
                        expanded = topMenuExpanded,
                        onDismissRequest = { topMenuExpanded = false },
                        modifier = Modifier.background(AnthraciteElevated)
                    ) {
                        DropdownMenuItem(
                            text = { Text("Modifier la pochette", color = OffWhiteText) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Image, contentDescription = null, tint = palette.primaryAccent)
                            },
                            onClick = {
                                topMenuExpanded = false
                                onEditArtwork(track)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Retrouver dans la bibliothèque", color = OffWhiteText) },
                            leadingIcon = {
                                Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = SoftGrayText)
                            },
                            onClick = {
                                topMenuExpanded = false
                                onFindInLibrary()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Ajouter à une playlist", color = OffWhiteText) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, tint = SoftGrayText)
                            },
                            onClick = {
                                topMenuExpanded = false
                                onAddToPlaylist(track)
                            }
                        )
                    }
                }
            }

            // Large Artwork with subtle track change animation
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = track.id to track.artworkPath,
                    transitionSpec = {
                        (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut()
                    },
                    label = "player_artwork_transition"
                ) { (_, _) ->
                    AetherArtworkImage(
                        artworkPath = track.artworkPath,
                        artworkUri = track.artworkUri,
                        contentDescription = track.album,
                        cornerRadius = 26.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.90f)
                            .aspectRatio(1f)
                            .shadow(
                                elevation = 24.dp,
                                shape = RoundedCornerShape(26.dp),
                                ambientColor = palette.primaryAccent.copy(alpha = 0.25f),
                                spotColor = palette.primaryAccent.copy(alpha = 0.25f)
                            )
                            .clickable { onEditArtwork(track) }
                    )
                }
            }

            // Track Meta + Favorite
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = OffWhiteText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.secondaryAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onToggleFavorite(track) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favori",
                            tint = if (track.isFavorite) palette.primaryAccent else SoftGrayText,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Scrubber + Tabular Numerals
                Slider(
                    value = currentFraction,
                    onValueChange = {
                        isDragging = true
                        dragFraction = it
                    },
                    onValueChangeFinished = {
                        val target = (dragFraction * duration).toLong()
                        onSeekTo(target)
                        isDragging = false
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = OffWhiteText,
                        activeTrackColor = palette.primaryAccent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_progress_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val displayedPos = if (isDragging) (dragFraction * duration).toLong() else playbackState.positionMs
                    Text(
                        text = formatDuration(displayedPos),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = SoftGrayText
                    )
                    Text(
                        text = formatDuration(playbackState.durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = SoftGrayText
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Main Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_shuffle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Lecture aléatoire",
                            tint = if (playbackState.shuffleEnabled) palette.primaryAccent else SoftGrayText,
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    IconButton(
                        onClick = onSkipPrevious,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("player_previous_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Morceau précédent",
                            tint = OffWhiteText,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Surface(
                        onClick = onTogglePlayPause,
                        shape = CircleShape,
                        color = palette.primaryAccent,
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("player_play_pause_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (playbackState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playbackState.isPlaying) "Pause" else "Lire",
                                tint = ObsidianBlack,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onSkipNext,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("player_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Morceau suivant",
                            tint = OffWhiteText,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("player_repeat_button")
                    ) {
                        Icon(
                            imageVector = if (playbackState.repeatMode == RepeatModeOption.ONE) {
                                Icons.Rounded.RepeatOne
                            } else {
                                Icons.Rounded.Repeat
                            },
                            contentDescription = "Mode répétition",
                            tint = if (playbackState.repeatMode != RepeatModeOption.OFF) palette.primaryAccent else SoftGrayText,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // Utility Pill Bar: Paroles, File d'attente, Partager
                LiquidGlassSurface(
                    glassIntensity = glassIntensity,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerUtilityAction(
                            icon = Icons.Rounded.Lyrics,
                            label = "Paroles",
                            onClick = onOpenLyrics,
                            testTag = "player_lyrics_button"
                        )
                        PlayerUtilityAction(
                            icon = Icons.Rounded.QueueMusic,
                            label = "File",
                            onClick = { showQueueSheet = true },
                            testTag = "player_queue_button"
                        )
                        PlayerUtilityAction(
                            icon = Icons.Rounded.Share,
                            label = "Partager",
                            onClick = onOpenShare,
                            testTag = "player_share_button"
                        )
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            containerColor = AnthraciteSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Text(
                    text = "File d'attente (${playbackState.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = OffWhiteText
                )
                Spacer(modifier = Modifier.height(12.dp))
                val queueListState = rememberLazyListState()
                LaunchedEffect(showQueueSheet, playbackState.currentQueueIndex, playbackState.queue.size) {
                    if (showQueueSheet && playbackState.currentQueueIndex >= 0) {
                        queueListState.animateScrollToItem(playbackState.currentQueueIndex)
                    }
                }
                LazyColumn(
                    state = queueListState,
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.height(380.dp)
                ) {
                    itemsIndexed(playbackState.queue, key = { index, t -> "${index}_${t.id}" }) { index, qTrack ->
                        val isCurrent = index == playbackState.currentQueueIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isCurrent) palette.primaryAccent.copy(alpha = 0.14f)
                                    else Color.Transparent
                                )
                                .clickable { onJumpToQueueIndex(index) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AetherArtworkImage(
                                artworkPath = qTrack.artworkPath,
                                artworkUri = qTrack.artworkUri,
                                contentDescription = qTrack.album,
                                modifier = Modifier.size(42.dp),
                                cornerRadius = 10.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    qTrack.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (isCurrent) palette.primaryAccent else OffWhiteText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    qTrack.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftGrayText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isCurrent) {
                                IconButton(onClick = { onRemoveFromQueue(index) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Retirer de la file", tint = SoftGrayText)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerUtilityAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = OffWhiteText, modifier = Modifier.size(21.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = SoftGrayText)
    }
}
