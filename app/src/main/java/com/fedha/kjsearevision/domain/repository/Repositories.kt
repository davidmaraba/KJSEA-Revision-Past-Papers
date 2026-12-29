package com.fedha.kjsearevision.domain.repository

import com.fedha.kjsearevision.domain.model.BookmarkItem
import com.fedha.kjsearevision.domain.model.CatalogInfo
import com.fedha.kjsearevision.domain.model.CatalogRefreshResult
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.LearningArea
import com.fedha.kjsearevision.domain.model.Paper
import com.fedha.kjsearevision.domain.model.RecentItem
import com.fedha.kjsearevision.domain.model.SearchResult
import com.fedha.kjsearevision.domain.model.StorageSummary
import com.fedha.kjsearevision.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface CatalogRepository {
    fun observeCatalogInfo(): Flow<CatalogInfo>
    fun observeLearningAreas(): Flow<List<LearningArea>>
    fun observePapersForLearningArea(learningAreaId: String): Flow<List<Paper>>
    fun observeDocument(documentId: String): Flow<Document?>
    suspend fun getDocumentById(documentId: String): Document?
    suspend fun getCompanionDocument(document: Document): Document?
    fun searchDocuments(query: String): Flow<List<SearchResult>>
    suspend fun refreshCatalog(force: Boolean = false): CatalogRefreshResult
    suspend fun hasCachedCatalog(): Boolean
}

interface DownloadRepository {
    fun observeDownloads(): Flow<List<Document>>
    fun observeStorageSummary(): Flow<StorageSummary>
    suspend fun enqueueDownload(documentId: String)
    suspend fun cancelDownload(documentId: String)
    suspend fun deleteDownload(documentId: String): Boolean
    suspend fun clearAllDownloads(): Int
    suspend fun reconcileWithDisk()
    fun markDocumentOpen(documentId: String)
    fun markDocumentClosed(documentId: String)
    fun isDocumentCurrentlyOpen(documentId: String): Boolean
}

interface BookmarkRepository {
    fun observeBookmarks(): Flow<List<BookmarkItem>>
    fun observeIsBookmarked(documentId: String): Flow<Boolean>
    suspend fun toggleBookmark(documentId: String): Boolean
}

interface RecentHistoryRepository {
    fun observeRecentItems(limit: Int = 20): Flow<List<RecentItem>>
    suspend fun recordView(documentId: String)
    suspend fun clearHistory()
}

interface SettingsRepository {
    fun observeThemeMode(): Flow<ThemeMode>
    suspend fun setThemeMode(themeMode: ThemeMode)
}
