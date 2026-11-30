package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.ListenHistoryItem
import com.example.core.model.StatsPeriod
import com.example.core.model.TopAlbumStat
import com.example.core.model.TopArtistStat
import com.example.core.model.TopTrackStat
import com.example.data.preferences.GlassIntensity
import com.example.ui.components.AetherArtworkImage
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.formatListeningHours
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StatsScreen(
    period: StatsPeriod,
    totalListenMs: Long,
    totalPlays: Int,
    topTracks: List<TopTrackStat>,
    topArtists: List<TopArtistStat>,
    topAlbums: List<TopAlbumStat>,
    recentHistory: List<ListenHistoryItem>,
    glassIntensity: GlassIntensity,
    onPeriodChange: (StatsPeriod) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val palette = LocalAetherPalette.current
    val dateFormatter = SimpleDateFormat("dd MMM • HH:mm", Locale.getDefault())

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("stats_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = OffWhiteText)
                    }
                    Column {
                        Text("Statistiques locales", style = MaterialTheme.typography.headlineSmall, color = OffWhiteText)
                        Text(
                            "Écoute comptabilisée à partir de 30 secondes",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftGrayText
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatsPeriod.entries.forEach { itemPeriod ->
                        FilterChip(
                            selected = itemPeriod == period,
                            onClick = { onPeriodChange(itemPeriod) },
                            label = { Text(itemPeriod.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = palette.primaryAccent.copy(alpha = 0.22f),
                                selectedLabelColor = palette.primaryAccent,
                                containerColor = AnthraciteSurface,
                                labelColor = SoftGrayText
                            )
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassSurface(
                        glassIntensity = glassIntensity,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Temps d'écoute", style = MaterialTheme.typography.labelMedium, color = SoftGrayText)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                formatListeningHours(totalListenMs),
                                style = MaterialTheme.typography.headlineSmall,
                                color = palette.primaryAccent
                            )
                        }
                    }
                    LiquidGlassSurface(
                        glassIntensity = glassIntensity,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Écoutes validées", style = MaterialTheme.typography.labelMedium, color = SoftGrayText)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                totalPlays.toString(),
                                style = MaterialTheme.typography.headlineSmall,
                                color = OffWhiteText
                            )
                        }
                    }
                }
            }

            if (topTracks.isEmpty() && recentHistory.isEmpty()) {
                item {
                    LiquidGlassSurface(glassIntensity = glassIntensity, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Aucune écoute enregistrée sur cette période. Écoutez un morceau pendant au moins 30 secondes pour alimenter vos statistiques hors ligne.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SoftGrayText,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                if (topTracks.isNotEmpty()) {
                    item {
                        Text("Morceaux les plus écoutés", style = MaterialTheme.typography.titleLarge, color = OffWhiteText)
                    }
                    itemsIndexed(topTracks.take(10), key = { _, t -> t.trackId }) { index, stat ->
                        LiquidGlassSurface(glassIntensity = glassIntensity, shape = RoundedCornerShape(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.primaryAccent,
                                    modifier = Modifier.width(28.dp)
                                )
                                AetherArtworkImage(
                                    artworkPath = stat.artworkPath,
                                    contentDescription = stat.album,
                                    modifier = Modifier.size(44.dp),
                                    cornerRadius = 10.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(stat.title, style = MaterialTheme.typography.titleSmall, color = OffWhiteText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(stat.artist, style = MaterialTheme.typography.bodySmall, color = SoftGrayText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    "${stat.playCount}x",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = OffWhiteText
                                )
                            }
                        }
                    }
                }

                if (topArtists.isNotEmpty()) {
                    item {
                        Text("Artistes les plus écoutés", style = MaterialTheme.typography.titleLarge, color = OffWhiteText)
                    }
                    itemsIndexed(topArtists.take(6), key = { _, a -> a.artist }) { index, artist ->
                        LiquidGlassSurface(glassIntensity = glassIntensity, shape = RoundedCornerShape(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${index + 1}", color = palette.primaryAccent, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(28.dp))
                                Icon(Icons.Rounded.Person, contentDescription = null, tint = SoftGrayText)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(artist.artist, style = MaterialTheme.typography.titleSmall, color = OffWhiteText)
                                    Text(formatListeningHours(artist.totalListenMs), style = MaterialTheme.typography.bodySmall, color = SoftGrayText)
                                }
                                Text("${artist.playCount} écoute(s)", style = MaterialTheme.typography.labelMedium, color = OffWhiteText)
                            }
                        }
                    }
                }

                if (topAlbums.isNotEmpty()) {
                    item {
                        Text("Albums les plus écoutés", style = MaterialTheme.typography.titleLarge, color = OffWhiteText)
                    }
                    itemsIndexed(topAlbums.take(6), key = { _, al -> "${al.album}_${al.artist}" }) { index, album ->
                        LiquidGlassSurface(glassIntensity = glassIntensity, shape = RoundedCornerShape(16.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${index + 1}", color = palette.primaryAccent, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(28.dp))
                                Icon(Icons.Rounded.Album, contentDescription = null, tint = SoftGrayText)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(album.album, style = MaterialTheme.typography.titleSmall, color = OffWhiteText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(album.artist, style = MaterialTheme.typography.bodySmall, color = SoftGrayText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text("${album.playCount}x", style = MaterialTheme.typography.labelMedium, color = OffWhiteText)
                            }
                        }
                    }
                }

                if (recentHistory.isNotEmpty()) {
                    item {
                        Text("Historique récent", style = MaterialTheme.typography.titleLarge, color = OffWhiteText)
                    }
                    items(recentHistory.take(15), key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = SoftGrayText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.bodyMedium, color = OffWhiteText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${entry.artist} • ${dateFormatter.format(Date(entry.playedAtMs))}",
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
}
