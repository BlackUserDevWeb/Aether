package com.example.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.R
import com.example.player.PlaybackService
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class WidgetPlaybackSnapshot(
    val hasTrack: Boolean = false,
    val title: String = "Aucune lecture en cours",
    val artist: String = "Appuyez pour ouvrir Aether",
    val isPlaying: Boolean = false,
    val artworkPath: String? = null
)

object WidgetStateStore {
    private const val PREFS_NAME = "aether_widget_state"
    private const val KEY_HAS_TRACK = "has_track"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_IS_PLAYING = "is_playing"
    private const val KEY_ARTWORK_PATH = "artwork_path"

    fun save(context: Context, snapshot: WidgetPlaybackSnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HAS_TRACK, snapshot.hasTrack)
            .putString(KEY_TITLE, snapshot.title)
            .putString(KEY_ARTIST, snapshot.artist)
            .putBoolean(KEY_IS_PLAYING, snapshot.isPlaying)
            .putString(KEY_ARTWORK_PATH, snapshot.artworkPath)
            .apply()
    }

    fun load(context: Context): WidgetPlaybackSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return WidgetPlaybackSnapshot(
            hasTrack = prefs.getBoolean(KEY_HAS_TRACK, false),
            title = prefs.getString(KEY_TITLE, "Aucune lecture en cours") ?: "Aucune lecture en cours",
            artist = prefs.getString(KEY_ARTIST, "Appuyez pour ouvrir Aether") ?: "Appuyez pour ouvrir Aether",
            isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false),
            artworkPath = prefs.getString(KEY_ARTWORK_PATH, null)
        )
    }

    suspend fun updateAllWidgets(context: Context) {
        val manager = GlanceAppWidgetManager(context)
        runCatching {
            val compactIds = manager.getGlanceIds(CompactPlayerWidget::class.java)
            compactIds.forEach { CompactPlayerWidget().update(context, it) }
        }
        runCatching {
            val expandedIds = manager.getGlanceIds(ExpandedPlayerWidget::class.java)
            expandedIds.forEach { ExpandedPlayerWidget().update(context, it) }
        }
    }
}

private val ActionCommandKey = ActionParameters.Key<String>("command")

class WidgetPlaybackActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val command = parameters[ActionCommandKey] ?: return
        val intent = Intent(context, PlaybackService::class.java).apply {
            action = command
        }
        ContextCompat.startForegroundService(context, intent)
    }
}

class CompactPlayerWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateStore.load(context)
        provideContent {
            CompactWidgetContent(snapshot)
        }
    }

    @Composable
    private fun CompactWidgetContent(snapshot: WidgetPlaybackSnapshot) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_glass_bg))
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = snapshot.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF2F5F9)),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = snapshot.artist,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFD0D9E6)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    )
                )
            }

            Spacer(GlanceModifier.width(8.dp))

            WidgetTransportControls(isPlaying = snapshot.isPlaying)
        }
    }
}

class ExpandedPlayerWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStateStore.load(context)
        val artworkBitmap = loadBoundedBitmap(snapshot.artworkPath)
        provideContent {
            ExpandedWidgetContent(snapshot, artworkBitmap)
        }
    }

    private suspend fun loadBoundedBitmap(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        val file = File(path)
        if (!file.exists()) return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 256 || bounds.outHeight / sampleSize > 256) {
                sampleSize *= 2
            }
            val decode = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(path, decode)
        }.getOrNull()
    }

    @Composable
    private fun ExpandedWidgetContent(
        snapshot: WidgetPlaybackSnapshot,
        artworkBitmap: Bitmap?
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ImageProvider(R.drawable.widget_glass_bg))
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val artProvider = if (artworkBitmap != null) {
                ImageProvider(artworkBitmap)
            } else {
                ImageProvider(R.drawable.img_default_cover)
            }

            Image(
                provider = artProvider,
                contentDescription = "Pochette d'album",
                modifier = GlanceModifier
                    .size(72.dp)
                    .cornerRadius(14.dp),
                contentScale = ContentScale.Crop
            )

            Spacer(GlanceModifier.width(12.dp))

            Column(
                modifier = GlanceModifier.defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = snapshot.title,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFF2F5F9)),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = snapshot.artist,
                    maxLines = 1,
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFD0D9E6)),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal
                    )
                )
                Spacer(GlanceModifier.height(10.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WidgetTransportControls(isPlaying = snapshot.isPlaying)
                }
            }
        }
    }
}

@Composable
private fun WidgetTransportControls(isPlaying: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier
                .size(40.dp)
                .cornerRadius(20.dp)
                .clickable(
                    actionRunCallback<WidgetPlaybackActionCallback>(
                        actionParametersOf(ActionCommandKey to PlaybackService.ACTION_PREVIOUS)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_previous),
                contentDescription = "Morceau précédent",
                modifier = GlanceModifier.size(22.dp),
                colorFilter = ColorFilter.tint(ColorProvider(Color(0xFFF2F5F9)))
            )
        }

        Spacer(GlanceModifier.width(4.dp))

        Box(
            modifier = GlanceModifier
                .size(42.dp)
                .cornerRadius(21.dp)
                .background(ColorProvider(Color(0x4036D9F5)))
                .clickable(
                    actionRunCallback<WidgetPlaybackActionCallback>(
                        actionParametersOf(ActionCommandKey to PlaybackService.ACTION_TOGGLE_PLAY_PAUSE)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(
                    if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
                ),
                contentDescription = if (isPlaying) "Pause" else "Lire",
                modifier = GlanceModifier.size(24.dp),
                colorFilter = ColorFilter.tint(ColorProvider(Color(0xFF80DFFF)))
            )
        }

        Spacer(GlanceModifier.width(4.dp))

        Box(
            modifier = GlanceModifier
                .size(40.dp)
                .cornerRadius(20.dp)
                .clickable(
                    actionRunCallback<WidgetPlaybackActionCallback>(
                        actionParametersOf(ActionCommandKey to PlaybackService.ACTION_NEXT)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_next),
                contentDescription = "Morceau suivant",
                modifier = GlanceModifier.size(22.dp),
                colorFilter = ColorFilter.tint(ColorProvider(Color(0xFFF2F5F9)))
            )
        }
    }
}

class CompactPlayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CompactPlayerWidget()
}

class ExpandedPlayerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpandedPlayerWidget()
}
