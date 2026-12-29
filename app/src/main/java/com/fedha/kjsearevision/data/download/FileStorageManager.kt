package com.fedha.kjsearevision.data.download

import android.content.Context
import android.os.StatFs
import com.fedha.kjsearevision.core.common.Constants
import com.fedha.kjsearevision.core.common.FormatUtils
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages app-specific storage for downloaded PDFs and temporary viewer cache files.
 */
@Singleton
class FileStorageManager @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    val pdfDirectory: File
        get() = File(context.filesDir, Constants.PDF_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    val pdfCacheDirectory: File
        get() = File(context.cacheDir, Constants.PDF_CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun finalFileFor(documentId: String): File =
        File(pdfDirectory, FormatUtils.sanitizeFileName(documentId))

    fun tempFileFor(documentId: String): File =
        File(pdfDirectory, FormatUtils.sanitizeFileName(documentId) + Constants.PDF_TEMP_SUFFIX)

    fun viewerCacheFileFor(documentId: String): File =
        File(pdfCacheDirectory, FormatUtils.sanitizeFileName(documentId))

    fun availableBytes(): Long = runCatching {
        val stat = StatFs(pdfDirectory.absolutePath)
        stat.availableBlocksLong * stat.blockSizeLong
    }.getOrDefault(Long.MAX_VALUE)

    fun hasSufficientSpace(expectedContentLength: Long?): Boolean {
        val required = (expectedContentLength?.takeIf { it > 0L } ?: 0L) +
            Constants.MIN_FREE_STORAGE_BUFFER_BYTES
        return availableBytes() >= required
    }

    fun deleteFileQuietly(file: File?): Boolean {
        if (file == null || !file.exists()) return true
        return runCatching { file.delete() }.getOrDefault(false)
    }

    fun listTempFiles(): List<File> =
        pdfDirectory.listFiles { file -> file.isFile && file.name.endsWith(Constants.PDF_TEMP_SUFFIX) }
            ?.toList()
            .orEmpty()

    fun pruneOldViewerCache(maxFiles: Int = 5, maxTotalBytes: Long = 80L * 1024L * 1024L) {
        val files = pdfCacheDirectory.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }
            ?: return
        var runningSize = 0L
        files.forEachIndexed { index, file ->
            runningSize += file.length()
            if (index >= maxFiles || runningSize > maxTotalBytes) {
                deleteFileQuietly(file)
            }
        }
    }
}
