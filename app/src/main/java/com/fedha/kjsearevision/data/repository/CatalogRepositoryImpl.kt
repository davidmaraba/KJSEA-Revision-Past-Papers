package com.fedha.kjsearevision.data.repository

import androidx.room.withTransaction
import com.fedha.kjsearevision.BuildConfig
import com.fedha.kjsearevision.core.common.Constants
import com.fedha.kjsearevision.core.util.AnalyticsTracker
import com.fedha.kjsearevision.core.util.NetworkMonitor
import com.fedha.kjsearevision.data.local.dao.CatalogMetadataDao
import com.fedha.kjsearevision.data.local.dao.DocumentDao
import com.fedha.kjsearevision.data.local.dao.LearningAreaDao
import com.fedha.kjsearevision.data.local.dao.PaperDao
import com.fedha.kjsearevision.data.local.database.KjseaDatabase
import com.fedha.kjsearevision.data.local.entities.CatalogMetadataEntity
import com.fedha.kjsearevision.data.mapper.CatalogMapper
import com.fedha.kjsearevision.data.mapper.CatalogMapper.toDomain
import com.fedha.kjsearevision.data.remote.api.CatalogApi
import com.fedha.kjsearevision.data.remote.dto.CatalogDto
import com.fedha.kjsearevision.domain.model.CatalogInfo
import com.fedha.kjsearevision.domain.model.CatalogRefreshResult
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.DocumentType
import com.fedha.kjsearevision.domain.model.LearningArea
import com.fedha.kjsearevision.domain.model.Paper
import com.fedha.kjsearevision.domain.model.SearchResult
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CatalogRepositoryImpl @Inject constructor(
    private val database: KjseaDatabase,
    private val learningAreaDao: LearningAreaDao,
    private val paperDao: PaperDao,
    private val documentDao: DocumentDao,
    private val metadataDao: CatalogMetadataDao,
    private val catalogApi: CatalogApi,
    private val json: Json,
    private val networkMonitor: NetworkMonitor,
    private val analyticsTracker: AnalyticsTracker
) : CatalogRepository {

    private val refreshMutex = Mutex()
    private val isRefreshing = MutableStateFlow(false)
    private val lastStatusMessage = MutableStateFlow<String?>(null)

    override fun observeCatalogInfo(): Flow<CatalogInfo> = combine(
        metadataDao.observeMetadata(),
        isRefreshing,
        networkMonitor.isOnline,
        lastStatusMessage
    ) { meta, refreshing, online, statusMsg ->
        CatalogInfo(
            catalogVersion = meta?.catalogVersion,
            lastUpdated = meta?.updatedAt,
            lastSuccessfulFetchAt = meta?.lastSuccessfulFetchAt ?: 0L,
            isRefreshing = refreshing,
            isOffline = !online,
            statusMessage = statusMsg
        )
    }

    override fun observeLearningAreas(): Flow<List<LearningArea>> =
        learningAreaDao.observeNonEmptyLearningAreas()
            .map { rows -> rows.map { it.toDomain() } }

    override fun observePapersForLearningArea(learningAreaId: String): Flow<List<Paper>> =
        combine(
            paperDao.observeByLearningArea(learningAreaId),
            documentDao.observeDocumentsForLearningArea(learningAreaId)
        ) { paperEntities, docRows ->
            val docsByPaper = docRows.map { it.toDomain() }.groupBy { it.paperId }
            paperEntities.mapNotNull { entity ->
                val docs = docsByPaper[entity.id].orEmpty()
                if (docs.isEmpty()) {
                    null
                } else {
                    Paper(
                        id = entity.id,
                        learningAreaId = entity.learningAreaId,
                        learningAreaName = docs.first().learningAreaName,
                        year = entity.year,
                        paperNumber = entity.paperNumber,
                        title = entity.title,
                        paperCode = entity.paperCode,
                        documents = docs.sortedBy { it.type.ordinal }
                    )
                }
            }
        }

    override fun observeDocument(documentId: String): Flow<Document?> =
        documentDao.observeDocumentById(documentId).map { it?.toDomain() }

    override suspend fun getDocumentById(documentId: String): Document? =
        withContext(Dispatchers.IO) {
            documentDao.getDocumentWithBookmarkById(documentId)?.toDomain()
        }

    override suspend fun getCompanionDocument(document: Document): Document? =
        withContext(Dispatchers.IO) {
            val targetType = if (document.type == DocumentType.QUESTION_PAPER) {
                DocumentType.MARKING_SCHEME
            } else {
                DocumentType.QUESTION_PAPER
            }
            documentDao.findCompanion(document.paperId, targetType.wireValue)?.toDomain()
        }

    override fun searchDocuments(query: String): Flow<List<SearchResult>> =
        documentDao.observeSearchableDocuments()
            .map { rows ->
                val trimmed = query.trim().lowercase()
                if (trimmed.isEmpty()) return@map emptyList()
                val tokens = trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }

                rows.mapNotNull { row ->
                    val typeSynonyms = when (DocumentType.fromWire(row.type)) {
                        DocumentType.QUESTION_PAPER -> "question paper past paper qp exam"
                        DocumentType.MARKING_SCHEME -> "marking scheme ms answers solutions"
                    }
                    val haystack = buildString {
                        append(row.learningAreaName.lowercase()).append(' ')
                        append(row.learningAreaCategory.orEmpty().lowercase()).append(' ')
                        append(row.year).append(' ')
                        append(row.paperTitle.lowercase()).append(' ')
                        append("paper ").append(row.paperNumber).append(' ')
                        append("p").append(row.paperNumber).append(' ')
                        append(typeSynonyms)
                    }
                    if (tokens.all { token -> haystack.contains(token) }) {
                        val reason = when {
                            tokens.any { row.learningAreaName.lowercase().contains(it) } -> row.learningAreaName
                            tokens.any { row.year.toString() == it } -> "${row.year} paper"
                            tokens.any { row.paperTitle.lowercase().contains(it) } -> row.paperTitle
                            else -> DocumentType.fromWire(row.type).displayLabel
                        }
                        SearchResult(document = row.toDomain(), matchedReason = reason)
                    } else {
                        null
                    }
                }
            }
            .flowOn(Dispatchers.Default)

    override suspend fun hasCachedCatalog(): Boolean = withContext(Dispatchers.IO) {
        learningAreaDao.countActive() > 0
    }

    override suspend fun refreshCatalog(force: Boolean): CatalogRefreshResult =
        withContext(Dispatchers.IO) {
            if (!refreshMutex.tryLock()) {
                return@withContext CatalogRefreshResult.Success(
                    subjectCount = learningAreaDao.countActive(),
                    notModified = true
                )
            }
            val hasCache = learningAreaDao.countActive() > 0
            try {
                isRefreshing.value = true
                val existingMeta = metadataDao.getMetadata()
                val response = catalogApi.fetchCatalogRaw(
                    ifNoneMatch = if (force) null else existingMeta?.etag,
                    ifModifiedSince = if (force) null else existingMeta?.lastModifiedHeader
                )

                val now = System.currentTimeMillis()
                if (response.code() == 304 && hasCache) {
                    metadataDao.upsert(
                        (existingMeta ?: CatalogMetadataEntity()).copy(lastSuccessfulFetchAt = now)
                    )
                    lastStatusMessage.value = null
                    val count = learningAreaDao.countActive()
                    analyticsTracker.trackCatalogRefresh(success = true, subjectCount = count, reason = "304")
                    return@withContext CatalogRefreshResult.Success(subjectCount = count, notModified = true)
                }

                if (!response.isSuccessful) {
                    val msg = if (response.code() == 404) {
                        "Catalogue is temporarily unavailable (404)."
                    } else {
                        "Could not reach catalogue server (HTTP ${response.code()})."
                    }
                    lastStatusMessage.value = if (hasCache) "Showing saved catalogue. $msg" else msg
                    analyticsTracker.trackCatalogRefresh(success = false, reason = "http_${response.code()}")
                    return@withContext CatalogRefreshResult.Failure(msg, hasCachedData = hasCache)
                }

                val rawJson = response.body()?.string().orEmpty()
                if (rawJson.isBlank()) {
                    val msg = "Received an empty catalogue response."
                    lastStatusMessage.value = if (hasCache) "Showing saved catalogue. $msg" else msg
                    analyticsTracker.trackCatalogRefresh(success = false, reason = "empty_body")
                    return@withContext CatalogRefreshResult.Failure(msg, hasCachedData = hasCache)
                }

                val dto = runCatching {
                    json.decodeFromString<CatalogDto>(rawJson)
                }.getOrElse {
                    val msg = "Catalogue data could not be read. Keeping your saved list."
                    lastStatusMessage.value = msg
                    analyticsTracker.trackCatalogRefresh(success = false, reason = "invalid_json")
                    return@withContext CatalogRefreshResult.Failure(msg, hasCachedData = hasCache)
                }

                val existingDocsById = documentDao.getAllSnapshot().associateBy { it.id }
                val parsed = CatalogMapper.mapCatalog(
                    dto = dto,
                    baseUrl = BuildConfig.CATALOG_BASE_URL,
                    existingDocumentsById = existingDocsById
                ) ?: run {
                    val msg = "Catalogue returned no valid subjects. Keeping your saved list."
                    lastStatusMessage.value = msg
                    analyticsTracker.trackCatalogRefresh(success = false, reason = "validation_failed")
                    return@withContext CatalogRefreshResult.Failure(msg, hasCachedData = hasCache)
                }

                database.withTransaction {
                    learningAreaDao.upsertAll(parsed.learningAreas)
                    paperDao.upsertAll(parsed.papers)
                    documentDao.upsertAll(parsed.documents)

                    val activeSubjectIds = parsed.learningAreas.map { it.id }
                    val activePaperIds = parsed.papers.map { it.id }
                    val activeDocIds = parsed.documents.map { it.id }

                    learningAreaDao.markMissingOffline(activeSubjectIds)
                    paperDao.markMissingOffline(activePaperIds)
                    documentDao.markMissingOffline(activeDocIds)
                    documentDao.pruneOrphanedOfflineDocuments()

                    metadataDao.upsert(
                        CatalogMetadataEntity(
                            id = 1,
                            catalogVersion = parsed.version,
                            updatedAt = parsed.lastUpdated,
                            lastSuccessfulFetchAt = now,
                            etag = response.headers()["ETag"],
                            lastModifiedHeader = response.headers()["Last-Modified"],
                            rawSchemaVersion = parsed.version?.toString()
                        )
                    )
                }

                lastStatusMessage.value = null
                analyticsTracker.trackCatalogRefresh(success = true, subjectCount = parsed.learningAreas.size)
                CatalogRefreshResult.Success(subjectCount = parsed.learningAreas.size)
            } catch (e: UnknownHostException) {
                val msg = if (hasCache) {
                    "You are offline. Showing your saved catalogue."
                } else {
                    "No internet connection. Connect to load the catalogue."
                }
                lastStatusMessage.value = msg
                analyticsTracker.trackCatalogRefresh(success = false, reason = "offline")
                CatalogRefreshResult.Failure(msg, hasCachedData = hasCache)
            } catch (e: IOException) {
                val msg = if (hasCache) {
                    "Connection issue. Showing your saved catalogue."
                } else {
                    "Could not connect to the catalogue server. Check your internet and try again."
                }
                lastStatusMessage.value = msg
                analyticsTracker.trackCatalogRefresh(success = false, reason = "io_error")
                CatalogRefreshResult.Failure(msg, hasCachedData = hasCache)
            } catch (e: Exception) {
                val msg = "Unable to refresh catalogue right now."
                lastStatusMessage.value = if (hasCache) "Showing saved catalogue." else msg
                analyticsTracker.trackCatalogRefresh(success = false, reason = "unexpected")
                CatalogRefreshResult.Failure(msg, hasCachedData = hasCache)
            } finally {
                isRefreshing.value = false
                refreshMutex.unlock()
            }
        }
}
