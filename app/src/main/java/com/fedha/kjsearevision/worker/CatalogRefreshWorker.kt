package com.fedha.kjsearevision.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.fedha.kjsearevision.domain.model.CatalogRefreshResult
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class CatalogRefreshWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val catalogRepository: CatalogRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return when (catalogRepository.refreshCatalog(force = false)) {
            is CatalogRefreshResult.Success -> Result.success()
            is CatalogRefreshResult.Failure -> {
                if (runAttemptCount < 2) Result.retry() else Result.failure()
            }
        }
    }
}
