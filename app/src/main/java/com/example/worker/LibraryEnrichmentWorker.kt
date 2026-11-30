package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.AetherApplication
import java.util.concurrent.TimeUnit

class LibraryEnrichmentWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? AetherApplication)?.container
            ?: return Result.failure()

        val prefs = container.preferencesRepository.getSnapshot()
        if (!prefs.autoFetchArtwork) {
            return Result.success()
        }

        val missingTracks = container.database.trackDao().getTracksMissingArtwork()
            .distinctBy { if (it.albumId > 0L && !it.album.equals("Album inconnu", true)) "album_${it.albumId}" else "track_${it.id}" }
            .take(25)

        for (entity in missingTracks) {
            container.artworkRepository.fetchMissingArtworkIfNeeded(entity.toDomain())
        }

        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "aether_library_enrichment_periodic"
        private const val ONETIME_WORK_NAME = "aether_library_enrichment_once"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<LibraryEnrichmentWorker>(
                12,
                TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediateEnrichment(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<LibraryEnrichmentWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                ONETIME_WORK_NAME,
                androidx.work.ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
