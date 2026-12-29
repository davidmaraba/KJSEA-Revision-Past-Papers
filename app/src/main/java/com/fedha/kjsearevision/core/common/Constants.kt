package com.fedha.kjsearevision.core.common

object Constants {
    const val MAX_RECENT_HISTORY = 20
    const val CONNECT_TIMEOUT_SECONDS = 20L
    const val READ_TIMEOUT_SECONDS = 45L
    const val DOWNLOAD_READ_TIMEOUT_SECONDS = 120L
    const val MIN_FREE_STORAGE_BUFFER_BYTES = 5L * 1024L * 1024L // 5 MB safety buffer
    const val PDF_DIR_NAME = "pdfs"
    const val PDF_TEMP_SUFFIX = ".tmp"
    const val PDF_CACHE_DIR_NAME = "pdf_cache"
    const val WORK_KEY_CATALOG_REFRESH = "catalog_refresh_work"
    const val WORK_KEY_DOWNLOAD_PREFIX = "download_doc_"
}
