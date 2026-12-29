package com.fedha.kjsearevision.data.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.fedha.kjsearevision.core.common.Constants
import com.fedha.kjsearevision.core.util.AnalyticsTracker
import com.fedha.kjsearevision.core.util.PdfFileValidator
import com.fedha.kjsearevision.data.download.FileStorageManager
import com.fedha.kjsearevision.data.local.dao.BookmarkDao
import com.fedha.kjsearevision.data.local.dao.DocumentDao
import com.fedha.kjsearevision.data.local.dao.RecentlyViewedDao
import com.fedha.kjsearevision.data.local.entities.RecentlyViewedEntity
import com.fedha.kjsearevision.data.local.preferences.UserPreferencesDataStore
import com.fedha.kjsearevision.data.mapper.CatalogMapper.toDomain
import com.fedha.kjsearevision.domain.model.BookmarkItem
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.DownloadState
import com.fedha.kjsearevision.domain.model.RecentItem
import com.fedha.kjsearevision.domain.model.StorageSummary
import com.fedha.kjsearevision.domain.model.ThemeMode
import com.fedha.kjsearevision.domain.repository.BookmarkRepository
import com.fedha.kjsearevision.domain.repository.DownloadRepository
import com.fedha.kjsearevision.domain.repository.RecentHistoryRepository
import com.fedha.kjsearevision.domain.repository.SettingsRepository
import com.fedha.kjsearevision.worker.DocumentDownloadWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Collections
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val documentDao: DocumentDao,
    private val fileStorageManager: FileStorageManager,
    private val analyticsTracker: AnalyticsTracker
) : DownloadRepository {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }
    private val openDocumentIds: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    override fun observeDownloads(): Flow<List<Document>> =
        documentDao.observeDownloads().map { rows -> rows.map { it.toDomain() } }

    override fun observeStorageSummary(): Flow<StorageSummary> =
        documentDao.observeDownloads().map { rows ->
            val downloaded = rows.filter { it.downloadState == DownloadState.DOWNLOADED.name }
            val totalBytes = downloaded.sumOf { row ->
                row.localPath?.let { path -> File(path).takeIf { it.exists() }?.length() }
                    ?: row.fileSizeBytes
                    ?: 0L
            }
            StorageSummary(downloadedCount = downloaded.size, totalBytes = totalBytes)
        }

    override suspend fun enqueueDownload(documentId: String) = withContext(Dispatchers.IO) {
        val doc = documentDao.getById(documentId) ?: return@withContext

        // Already downloaded and valid on disk — do not duplicate
        if (doc.downloadState == DownloadState.DOWNLOADED.name && doc.localPath != null) {
            val existingFile = File(doc.localPath)
            if (existingFile.exists() && PdfFileValidator.hasPdfHeader(existingFile)) {
                return@withContext
            }
        }

        if (!doc.isListedOnline) {
            documentDao.updateDownloadStatus(
                documentId = documentId,
                state = DownloadState.FAILED.name,
                progress = 0,
                error = "This document is no longer listed online."
            )
            return@withContext
        }

        val uniqueWorkName = Constants.WORK_KEY_DOWNLOAD_PREFIX + documentId
        val activeInfos = runCatching {
            workManager.getWorkInfosForUniqueWork(uniqueWorkName).get()
        }.getOrDefault(emptyList())

        val alreadyRunning = activeInfos.any {
            it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
        }
        if (alreadyRunning) return@withContext

        documentDao.updateDownloadStatus(
            documentId = documentId,
            state = DownloadState.QUEUED.name,
            progress = 0,
            error = null
        )

        val request = OneTimeWorkRequestBuilder<DocumentDownloadWorker>()
            .setInputData(workDataOf(DocumentDownloadWorker.KEY_DOCUMENT_ID to documentId))
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.SECONDS)
            .addTag(uniqueWorkName)
            .build()

        // ExistingWorkPolicy.KEEP avoids duplicate downloads for the same document
        workManager.enqueueUniqueWork(uniqueWorkName, ExistingWorkPolicy.KEEP, request)
        analyticsTracker.trackDownloadEvent(documentId, "download_started")
    }

    override suspend fun cancelDownload(documentId: String) = withContext(Dispatchers.IO) {
        val uniqueWorkName = Constants.WORK_KEY_DOWNLOAD_PREFIX + documentId
        workManager.cancelUniqueWork(uniqueWorkName)
        fileStorageManager.deleteFileQuietly(fileStorageManager.tempFileFor(documentId))
        val doc = documentDao.getById(documentId)
        if (doc != null && doc.downloadState != DownloadState.DOWNLOADED.name) {
            documentDao.updateDownloadStatus(
                documentId = documentId,
                state = DownloadState.NOT_DOWNLOADED.name,
                progress = 0,
                error = null
            )
        }
    }

    override suspend fun deleteDownload(documentId: String): Boolean = withContext(Dispatchers.IO) {
        if (isDocumentCurrentlyOpen(documentId)) return@withContext false

        val doc = documentDao.getById(documentId) ?: return@withContext false
        val targetFile = doc.localPath?.let { File(it) } ?: fileStorageManager.finalFileFor(documentId)
        val deleted = fileStorageManager.deleteFileQuietly(targetFile)
        fileStorageManager.deleteFileQuietly(fileStorageManager.tempFileFor(documentId))
        if (deleted) {
            documentDao.clearLocalDownload(documentId)
            documentDao.pruneOrphanedOfflineDocuments()
        }
        deleted
    }

    override suspend fun clearAllDownloads(): Int = withContext(Dispatchers.IO) {
        val downloaded = documentDao.getDownloadedSnapshot()
        var deletedCount = 0
        for (doc in downloaded) {
            if (isDocumentCurrentlyOpen(doc.id)) continue
            val file = doc.localPath?.let { File(it) } ?: fileStorageManager.finalFileFor(doc.id)
            if (fileStorageManager.deleteFileQuietly(file)) {
                documentDao.clearLocalDownload(doc.id)
                deletedCount++
            }
        }
        // Clean non-active temp files
        val activeIds = documentDao.getActiveDownloadsSnapshot().map { it.id }.toSet()
        fileStorageManager.listTempFiles().forEach { temp ->
            val matchesActive = activeIds.any { id -> temp.name.startsWith(fileStorageManager.tempFileFor(id).name) }
            if (!matchesActive) fileStorageManager.deleteFileQuietly(temp)
        }
        documentDao.pruneOrphanedOfflineDocuments()
        deletedCount
    }

    override suspend fun reconcileWithDisk() = withContext(Dispatchers.IO) {
        // 1. Validate every record marked DOWNLOADED actually exists and is a readable PDF
        val downloadedDocs = documentDao.getDownloadedSnapshot()
        for (doc in downloadedDocs) {
            val file = doc.localPath?.let { File(it) } ?: fileStorageManager.finalFileFor(doc.id)
            if (!file.exists() || !PdfFileValidator.hasPdfHeader(file)) {
                fileStorageManager.deleteFileQuietly(file)
                documentDao.clearLocalDownload(doc.id)
            } else if (doc.fileSizeBytes == null || doc.fileSizeBytes <= 0L) {
                documentDao.updateFileSize(doc.id, file.length())
            }
        }

        // 2. Recover stuck QUEUED/DOWNLOADING rows that no longer have an active WorkManager job
        val activeRows = documentDao.getActiveDownloadsSnapshot()
        val genuinelyActiveTempNames = mutableSetOf<String>()
        for (doc in activeRows) {
            val uniqueWorkName = Constants.WORK_KEY_DOWNLOAD_PREFIX + doc.id
            val infos = runCatching {
                workManager.getWorkInfosForUniqueWork(uniqueWorkName).get()
            }.getOrDefault(emptyList())
            val isAlive = infos.any {
                it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING
            }
            if (isAlive) {
                genuinelyActiveTempNames += fileStorageManager.tempFileFor(doc.id).name
            } else {
                documentDao.updateDownloadStatus(
                    documentId = doc.id,
                    state = DownloadState.FAILED.name,
                    progress = 0,
                    error = "Download was interrupted. Tap retry to continue."
                )
            }
        }

        // 3. Remove orphaned temporary files
        fileStorageManager.listTempFiles().forEach { tempFile ->
            if (tempFile.name !in genuinelyActiveTempNames) {
                fileStorageManager.deleteFileQuietly(tempFile)
            }
        }

        // 4. Trim viewer cache
        fileStorageManager.pruneOldViewerCache()
        documentDao.pruneOrphanedOfflineDocuments()
    }

    override fun markDocumentOpen(documentId: String) {
        openDocumentIds.add(documentId)
    }

    override fun markDocumentClosed(documentId: String) {
        openDocumentIds.remove(documentId)
    }

    override fun isDocumentCurrentlyOpen(documentId: String): Boolean =
        openDocumentIds.contains(documentId)
}

@Singleton
class BookmarkRepositoryImpl @Inject constructor(
    private val bookmarkDao: BookmarkDao,
    private val analyticsTracker: AnalyticsTracker
) : BookmarkRepository {

    override fun observeBookmarks(): Flow<List<BookmarkItem>> =
        bookmarkDao.observeAllBookmarks().map { rows -> rows.map { it.toDomain() } }

    override fun observeIsBookmarked(documentId: String): Flow<Boolean> =
        bookmarkDao.observeIsBookmarked(documentId)

    override suspend fun toggleBookmark(documentId: String): Boolean = withContext(Dispatchers.IO) {
        val added = bookmarkDao.toggle(documentId, System.currentTimeMillis())
        analyticsTracker.trackBookmarkToggled(documentId, added)
        added
    }
}

@Singleton
class RecentHistoryRepositoryImpl @Inject constructor(
    private val recentlyViewedDao: RecentlyViewedDao,
    private val documentDao: DocumentDao
) : RecentHistoryRepository {

    override fun observeRecentItems(limit: Int): Flow<List<RecentItem>> =
        recentlyViewedDao.observeRecent(limit).map { rows -> rows.map { it.toDomain() } }

    override suspend fun recordView(documentId: String) = withContext(Dispatchers.IO) {
        recentlyViewedDao.upsert(
            RecentlyViewedEntity(documentId = documentId, lastViewedAt = System.currentTimeMillis())
        )
        recentlyViewedDao.trimToLimit(Constants.MAX_RECENT_HISTORY)
    }

    override suspend fun clearHistory() = withContext(Dispatchers.IO) {
        recentlyViewedDao.clearAll()
        documentDao.pruneOrphanedOfflineDocuments()
    }
}

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore
) : SettingsRepository {

    override fun observeThemeMode(): Flow<ThemeMode> = preferencesDataStore.themeMode

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        preferencesDataStore.setThemeMode(themeMode)
    }
}
