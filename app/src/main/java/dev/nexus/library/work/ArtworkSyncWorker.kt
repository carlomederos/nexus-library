package dev.nexus.library.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.nexus.library.core.data.artwork.ArtworkRepository
import dev.nexus.library.core.data.artwork.ArtworkSyncResult
import dev.nexus.library.core.data.info.GameInfoRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Descarga en segundo plano las carátulas y descripciones que faltan (solo con red disponible). */
@HiltWorker
class ArtworkSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val artwork: ArtworkRepository,
    private val info: GameInfoRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // Las descripciones no necesitan API key: se buscan siempre.
        val infoFailed = info.syncMissing()
        val artFailed = when (val result = artwork.syncMissing()) {
            ArtworkSyncResult.NoApiKey, ArtworkSyncResult.InvalidApiKey -> 0
            is ArtworkSyncResult.Done -> result.failed
        }
        return if (infoFailed + artFailed > 0 && runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
    }

    private companion object {
        const val MAX_RETRIES = 3
    }
}

@Singleton
class ArtworkScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun syncSoon() {
        val request = OneTimeWorkRequestBuilder<ArtworkSyncWorker>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.KEEP, request)
    }

    private companion object {
        const val UNIQUE_NAME = "artwork-sync"
    }
}
