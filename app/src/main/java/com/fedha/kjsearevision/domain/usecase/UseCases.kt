package com.fedha.kjsearevision.domain.usecase

import com.fedha.kjsearevision.domain.model.CatalogRefreshResult
import com.fedha.kjsearevision.domain.model.SearchResult
import com.fedha.kjsearevision.domain.repository.BookmarkRepository
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import com.fedha.kjsearevision.domain.repository.DownloadRepository
import com.fedha.kjsearevision.domain.repository.RecentHistoryRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class RefreshCatalogUseCase @Inject constructor(
    private val catalogRepository: CatalogRepository
) {
    suspend operator fun invoke(force: Boolean = false): CatalogRefreshResult =
        catalogRepository.refreshCatalog(force = force)
}

class SearchDocumentsUseCase @Inject constructor(
    private val catalogRepository: CatalogRepository
) {
    operator fun invoke(query: String): Flow<List<SearchResult>> =
        catalogRepository.searchDocuments(query)
}

class DownloadDocumentUseCase @Inject constructor(
    private val downloadRepository: DownloadRepository
) {
    suspend operator fun invoke(documentId: String) =
        downloadRepository.enqueueDownload(documentId)
}

class CancelDownloadUseCase @Inject constructor(
    private val downloadRepository: DownloadRepository
) {
    suspend operator fun invoke(documentId: String) =
        downloadRepository.cancelDownload(documentId)
}

class DeleteDownloadUseCase @Inject constructor(
    private val downloadRepository: DownloadRepository
) {
    suspend operator fun invoke(documentId: String): Boolean =
        downloadRepository.deleteDownload(documentId)
}

class ClearAllDownloadsUseCase @Inject constructor(
    private val downloadRepository: DownloadRepository
) {
    suspend operator fun invoke(): Int =
        downloadRepository.clearAllDownloads()
}

class ToggleBookmarkUseCase @Inject constructor(
    private val bookmarkRepository: BookmarkRepository
) {
    suspend operator fun invoke(documentId: String): Boolean =
        bookmarkRepository.toggleBookmark(documentId)
}

class RecordRecentViewUseCase @Inject constructor(
    private val recentHistoryRepository: RecentHistoryRepository
) {
    suspend operator fun invoke(documentId: String) =
        recentHistoryRepository.recordView(documentId)
}

class ReconcileDownloadsUseCase @Inject constructor(
    private val downloadRepository: DownloadRepository
) {
    suspend operator fun invoke() =
        downloadRepository.reconcileWithDisk()
}
