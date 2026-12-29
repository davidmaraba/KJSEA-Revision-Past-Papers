package com.fedha.kjsearevision.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.fedha.kjsearevision.core.common.SafeUrlResolver
import com.fedha.kjsearevision.core.util.AnalyticsTracker
import com.fedha.kjsearevision.core.util.PdfFileValidator
import com.fedha.kjsearevision.data.download.FileStorageManager
import com.fedha.kjsearevision.data.local.dao.DocumentDao
import com.fedha.kjsearevision.di.DownloadClient
import com.fedha.kjsearevision.domain.model.DownloadState
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.FileOutputStream
import java.io.IOException

@HiltWorker
class DocumentDownloadWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    @param:DownloadClient private val okHttpClient: OkHttpClient,
    private val documentDao: DocumentDao,
    private val fileStorageManager: FileStorageManager,
    private val analyticsTracker: AnalyticsTracker
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val documentId = inputData.getString(KEY_DOCUMENT_ID)
            ?: return@withContext Result.failure()

        val document = documentDao.getById(documentId)
            ?: return@withContext Result.failure()

        if (!SafeUrlResolver.isSafeHttpsUrl(document.remoteUrl)) {
            markFailed(documentId, "Document link is not a valid HTTPS address.")
            return@withContext Result.failure()
        }

        val finalFile = fileStorageManager.finalFileFor(documentId)
        val tempFile = fileStorageManager.tempFileFor(documentId)

        // Avoid re-downloading an already valid file
        if (finalFile.exists() && PdfFileValidator.hasPdfHeader(finalFile)) {
            documentDao.markDownloaded(documentId, finalFile.absolutePath, finalFile.length())
            return@withContext Result.success()
        }

        documentDao.updateDownloadStatus(
            documentId = documentId,
            state = DownloadState.DOWNLOADING.name,
            progress = 0,
            error = null
        )

        try {
            val request = Request.Builder()
                .url(document.remoteUrl)
                .get()
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                val code = response.code
                if (!response.isSuccessful) {
                    fileStorageManager.deleteFileQuietly(tempFile)
                    // Avoid retry loops on permanent errors like 404 / 403 / 410
                    return@withContext if (code in listOf(400, 401, 403, 404, 410)) {
                        val msg = if (code == 404) {
                            "Document unavailable on server (404)."
                        } else {
                            "Could not download document (HTTP $code)."
                        }
                        markFailed(documentId, msg)
                        Result.failure()
                    } else if (runAttemptCount < MAX_RETRIES) {
                        Result.retry()
                    } else {
                        markFailed(documentId, "Server error (HTTP $code). Please retry later.")
                        Result.failure()
                    }
                }

                val body = response.body ?: run {
                    markFailed(documentId, "Server returned an empty file.")
                    return@withContext Result.failure()
                }

                val contentLength = body.contentLength().takeIf { it > 0L }
                if (!fileStorageManager.hasSufficientSpace(contentLength)) {
                    markFailed(documentId, "Insufficient storage space. Free up space in Downloads.")
                    return@withContext Result.failure()
                }

                if (contentLength != null) {
                    documentDao.updateFileSize(documentId, contentLength)
                }

                fileStorageManager.deleteFileQuietly(tempFile)
                var totalRead = 0L
                var lastReportedProgress = -1

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            if (isStopped) {
                                fileStorageManager.deleteFileQuietly(tempFile)
                                return@withContext Result.failure()
                            }
                            output.write(buffer, 0, read)
                            totalRead += read

                            val progress = if (contentLength != null) {
                                ((totalRead * 100L) / contentLength).toInt().coerceIn(0, 99)
                            } else {
                                -1
                            }
                            if (progress >= 0 && progress != lastReportedProgress && (progress - lastReportedProgress >= 4 || progress == 99)) {
                                lastReportedProgress = progress
                                setProgress(workDataOf(KEY_PROGRESS to progress))
                                documentDao.updateDownloadStatus(
                                    documentId = documentId,
                                    state = DownloadState.DOWNLOADING.name,
                                    progress = progress,
                                    error = null
                                )
                            }
                        }
                        output.flush()
                    }
                }

                // Validate completeness and PDF magic header before atomic rename
                if (!PdfFileValidator.isValidPdfFile(tempFile, expectedContentLength = contentLength)) {
                    fileStorageManager.deleteFileQuietly(tempFile)
                    markFailed(documentId, "Downloaded file was incomplete or corrupted. Please retry.")
                    return@withContext Result.failure()
                }

                if (finalFile.exists()) {
                    finalFile.delete()
                }
                val renamed = tempFile.renameTo(finalFile)
                if (!renamed) {
                    fileStorageManager.deleteFileQuietly(tempFile)
                    markFailed(documentId, "Could not save downloaded file on device.")
                    return@withContext Result.failure()
                }

                documentDao.markDownloaded(
                    documentId = documentId,
                    localPath = finalFile.absolutePath,
                    fileSizeBytes = finalFile.length()
                )
                setProgress(workDataOf(KEY_PROGRESS to 100))
                analyticsTracker.trackDownloadEvent(documentId, "download_completed")
                Result.success()
            }
        } catch (e: IOException) {
            fileStorageManager.deleteFileQuietly(tempFile)
            return@withContext if (runAttemptCount < MAX_RETRIES) {
                Result.retry()
            } else {
                markFailed(documentId, "Download interrupted. Check your connection and retry.")
                Result.failure()
            }
        } catch (e: Exception) {
            fileStorageManager.deleteFileQuietly(tempFile)
            markFailed(documentId, "Download failed. Please retry.")
            Result.failure()
        }
    }

    private suspend fun markFailed(documentId: String, message: String) {
        documentDao.updateDownloadStatus(
            documentId = documentId,
            state = DownloadState.FAILED.name,
            progress = 0,
            error = message
        )
        analyticsTracker.trackDownloadEvent(documentId, "download_failed")
    }

    companion object {
        const val KEY_DOCUMENT_ID = "document_id"
        const val KEY_PROGRESS = "progress"
        private const val MAX_RETRIES = 2
    }
}
