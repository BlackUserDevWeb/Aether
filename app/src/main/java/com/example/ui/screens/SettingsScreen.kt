package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.preferences.AccentPreset
import com.example.data.preferences.GlassIntensity
import com.example.data.preferences.UserPreferences
import com.example.player.EqualizerState
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.formatByteSize
import com.example.ui.theme.AnthraciteSurface
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.LocalAetherPalette
import com.example.ui.theme.MintSuccess
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.OffWhiteText
import com.example.ui.theme.SoftGrayText

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    equalizerState: EqualizerState,
    artworkCacheSizeBytes: Long,
    cachedLyricsCount: Int,
    providerStatuses: List<Pair<String, Boolean>>,
    onAccentPresetChange: (AccentPreset) -> Unit,
    onGlassIntensityChange: (GlassIntensity) -> Unit,
    onEqualizerEnabledChange: (Boolean) -> Unit,
    onEqualizerBandChange: (Int, Int) -> Unit,
    onEqualizerPresetSelect: (Int) -> Unit,
    onAutoFetchArtworkChange: (Boolean) -> Unit,
    onAutoFetchLyricsChange: (Boolean) -> Unit,
    onPreferLocalLrcChange: (Boolean) -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onSkipSilenceChange: (Boolean) -> Unit,
    onClearArtworkCache: () -> Unit,
    onClearLyricsCache: () -> Unit,
    onRescanLibrary: () -> Unit,
    onBack: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier
) {
    val palette = LocalAetherPalette.current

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour", tint = OffWhiteText)
                    }
                    Text(
                        text = "Paramètres",
                        style = MaterialTheme.typography.headlineMedium,
                        color = OffWhiteText
                    )
                }
            }

            // Personnalisation
            item {
                SettingsSectionCard(
                    title = "Personnalisation",
                    icon = Icons.Rounded.Palette,
                    glassIntensity = preferences.glassIntensity
                ) {
                    Text("Couleur d'accentuation", style = MaterialTheme.typography.labelLarge, color = SoftGrayText)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        itemsIndexed(AccentPreset.entries) { _, preset ->
                            FilterChip(
                                selected = preferences.accentPreset == preset,
                                onClick = { onAccentPresetChange(preset) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.primaryAccent.copy(alpha = 0.22f),
                                    selectedLabelColor = palette.primaryAccent,
                                    containerColor = AnthraciteSurface,
                                    labelColor = SoftGrayText
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Transparence Liquid Glass", style = MaterialTheme.typography.labelLarge, color = SoftGrayText)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassIntensity.entries.forEach { intensity ->
                            FilterChip(
                                selected = preferences.glassIntensity == intensity,
                                onClick = { onGlassIntensityChange(intensity) },
                                label = { Text(intensity.label) },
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
            }

            // Égaliseur
            item {
                SettingsSectionCard(
                    title = "Égaliseur audio",
                    icon = Icons.Rounded.GraphicEq,
                    glassIntensity = preferences.glassIntensity
                ) {
                    if (!equalizerState.isSupported) {
                        Text(
                            text = "Lancez un morceau pour activer l'égaliseur matériel Android (${if (equalizerState.bandLevelsMb.isEmpty()) "en attente de session audio" else "disponible"}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftGrayText
                        )
                    } else {
                        SettingsSwitchRow(
                            title = "Activer l'égaliseur",
                            subtitle = "Traitement audio matériel via Media3",
                            checked = equalizerState.isEnabled,
                            onCheckedChange = onEqualizerEnabledChange
                        )
                        if (equalizerState.presets.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(equalizerState.presets) { idx, presetName ->
                                    FilterChip(
                                        selected = idx == equalizerState.selectedPresetIndex,
                                        onClick = { onEqualizerPresetSelect(idx) },
                                        label = { Text(presetName) },
                                        enabled = equalizerState.isEnabled
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        equalizerState.bandLevelsMb.forEachIndexed { idx, levelMb ->
                            val freqHz = (equalizerState.centerFreqsMhz.getOrNull(idx) ?: 0) / 1000
                            val freqLabel = if (freqHz >= 1000) "${freqHz / 1000} kHz" else "$freqHz Hz"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = freqLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = SoftGrayText,
                                    modifier = Modifier.width(64.dp)
                                )
                                Slider(
                                    value = levelMb.toFloat(),
                                    onValueChange = { onEqualizerBandChange(idx, it.toInt()) },
                                    valueRange = equalizerState.minLevelMb.toFloat()..equalizerState.maxLevelMb.toFloat(),
                                    enabled = equalizerState.isEnabled,
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.primaryAccent,
                                        activeTrackColor = palette.primaryAccent
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${levelMb / 100} dB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OffWhiteText,
                                    modifier = Modifier.width(44.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Paramètres de lecture
            item {
                SettingsSectionCard(
                    title = "Lecture audio",
                    icon = Icons.Rounded.PlayCircle,
                    glassIntensity = preferences.glassIntensity
                ) {
                    SettingsSwitchRow(
                        title = "Lecture enchaînée (Gapless)",
                        subtitle = "Transitions sans coupure entre les pistes",
                        checked = preferences.gaplessPlayback,
                        onCheckedChange = onGaplessChange
                    )
                    HorizontalDivider(color = GlassBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Ignorer les silences",
                        subtitle = "Réduit les blancs en début et fin de piste",
                        checked = preferences.skipSilence,
                        onCheckedChange = onSkipSilenceChange
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Fondu enchaîné", style = MaterialTheme.typography.labelLarge, color = SoftGrayText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Désactivé", 2000 to "2 s", 5000 to "5 s").forEach { (ms, label) ->
                            FilterChip(
                                selected = preferences.crossfadeMs == ms,
                                onClick = { onCrossfadeChange(ms) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            // Gestion des paroles
            item {
                SettingsSectionCard(
                    title = "Paroles et synchronisation",
                    icon = Icons.Rounded.Lyrics,
                    glassIntensity = preferences.glassIntensity
                ) {
                    SettingsSwitchRow(
                        title = "Prioriser les fichiers .lrc locaux",
                        subtitle = "Lit les fichiers LRC présents à côté de l'audio",
                        checked = preferences.preferLocalLrc,
                        onCheckedChange = onPreferLocalLrcChange
                    )
                    HorizontalDivider(color = GlassBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                    SettingsSwitchRow(
                        title = "Recherche réseau automatique",
                        subtitle = "Télécharge et sauvegarde les paroles via LRCLIB hors ligne",
                        checked = preferences.autoFetchLyrics,
                        onCheckedChange = onAutoFetchLyricsChange
                    )
                }
            }

            // Stockage et cache
            item {
                SettingsSectionCard(
                    title = "Stockage et cache hors ligne",
                    icon = Icons.Rounded.Storage,
                    glassIntensity = preferences.glassIntensity
                ) {
                    SettingsSwitchRow(
                        title = "Recherche auto des pochettes manquantes",
                        subtitle = "iTunes, Deezer, MusicBrainz & Cover Art Archive en arrière-plan",
                        checked = preferences.autoFetchArtwork,
                        onCheckedChange = onAutoFetchArtworkChange
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pochettes en cache : ${formatByteSize(artworkCacheSizeBytes)} • Paroles sauvegardées : $cachedLyricsCount morceau(x)",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftGrayText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onClearArtworkCache,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("clear_artwork_cache_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Vider pochettes")
                        }
                        OutlinedButton(
                            onClick = onClearLyricsCache,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("clear_lyrics_cache_button")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Vider paroles")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onRescanLibrary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Relancer le scan de la bibliothèque")
                    }
                }
            }

            // Fournisseurs et Informations
            item {
                SettingsSectionCard(
                    title = "Fournisseurs & Informations",
                    icon = Icons.Rounded.Info,
                    glassIntensity = preferences.glassIntensity
                ) {
                    providerStatuses.forEach { (name, active) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(name, style = MaterialTheme.typography.bodyMedium, color = OffWhiteText)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (active) Icons.Rounded.CheckCircle else Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = if (active) MintSuccess else SoftGrayText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (active) "Actif" else "Clé requise",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) MintSuccess else SoftGrayText
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = GlassBorderSubtle, modifier = Modifier.padding(vertical = 10.dp))
                    Text(
                        text = "Aether v${BuildConfig.VERSION_NAME} • Architecture offline-first (Media3, Room, DataStore, Glance)",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftGrayText
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    glassIntensity: GlassIntensity,
    content: @Composable () -> Unit
) {
    val palette = LocalAetherPalette.current
    LiquidGlassSurface(
        glassIntensity = glassIntensity,
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = palette.primaryAccent, modifier = Modifier.size(20.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = OffWhiteText)
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAetherPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = OffWhiteText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = SoftGrayText)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBlack,
                checkedTrackColor = palette.primaryAccent
            )
        )
    }
}
