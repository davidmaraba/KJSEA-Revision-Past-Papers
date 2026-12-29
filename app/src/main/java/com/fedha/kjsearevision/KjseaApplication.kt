package com.fedha.kjsearevision

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.fedha.kjsearevision.core.common.Constants
import com.fedha.kjsearevision.domain.usecase.ReconcileDownloadsUseCase
import com.fedha.kjsearevision.worker.CatalogRefreshWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class KjseaApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var reconcileDownloadsUseCase: ReconcileDownloadsUseCase

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // Reconcile database download state against actual files on disk & remove orphan .tmp files
        appScope.launch {
            runCatching { reconcileDownloadsUseCase() }
        }
        schedulePeriodicCatalogRefresh()
    }

    private fun schedulePeriodicCatalogRefresh() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<CatalogRefreshWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            Constants.WORK_KEY_CATALOG_REFRESH,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }
}
