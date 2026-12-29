package com.fedha.kjsearevision.data.mapper

import com.fedha.kjsearevision.core.common.SafeUrlResolver
import com.fedha.kjsearevision.data.local.dao.BookmarkWithDocument
import com.fedha.kjsearevision.data.local.dao.DocumentWithBookmark
import com.fedha.kjsearevision.data.local.dao.LearningAreaSummaryRow
import com.fedha.kjsearevision.data.local.dao.RecentWithDocument
import com.fedha.kjsearevision.data.local.entities.DocumentEntity
import com.fedha.kjsearevision.data.local.entities.LearningAreaEntity
import com.fedha.kjsearevision.data.local.entities.PaperEntity
import com.fedha.kjsearevision.data.remote.dto.CatalogDto
import com.fedha.kjsearevision.domain.model.BookmarkItem
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.DocumentType
import com.fedha.kjsearevision.domain.model.DownloadState
import com.fedha.kjsearevision.domain.model.LearningArea
import com.fedha.kjsearevision.domain.model.RecentItem

data class ParsedCatalog(
    val version: Int?,
    val lastUpdated: String?,
    val learningAreas: List<LearningAreaEntity>,
    val papers: List<PaperEntity>,
    val documents: List<DocumentEntity>
)

/**
 * Validates and maps the live JSON catalogue schema into Room entities while preserving
 * deterministic IDs and enforcing HTTPS-only resolved document URLs.
 */
object CatalogMapper {

    fun mapCatalog(
        dto: CatalogDto,
        baseUrl: String,
        existingDocumentsById: Map<String, DocumentEntity> = emptyMap()
    ): ParsedCatalog? {
        if (dto.subjects.isEmpty()) return null

        val learningAreas = mutableListOf<LearningAreaEntity>()
        val papers = mutableListOf<PaperEntity>()
        val documents = mutableListOf<DocumentEntity>()
        val seenSubjectIds = mutableSetOf<String>()
        val seenPaperIds = mutableSetOf<String>()
        val seenDocumentIds = mutableSetOf<String>()

        for (subject in dto.subjects) {
            val subjectId = subject.id?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: continue
            val subjectName = subject.name?.trim()?.takeIf { it.isNotEmpty() } ?: continue
            if (!seenSubjectIds.add(subjectId)) continue

            val subjectPapers = mutableListOf<PaperEntity>()
            val subjectDocs = mutableListOf<DocumentEntity>()

            for (yearDto in subject.years) {
                val year = yearDto.year?.takeIf { it in 2000..2100 } ?: continue
                for (paperDto in yearDto.papers) {
                    val paperNumber = paperDto.paper?.takeIf { it > 0 } ?: continue
                    val paperId = "$subjectId-$year-paper-$paperNumber"
                    if (!seenPaperIds.add(paperId)) continue

                    val paperTitle = paperDto.title?.trim()?.takeIf { it.isNotEmpty() }
                        ?: "Paper $paperNumber"

                    val docsForPaper = mutableListOf<DocumentEntity>()

                    val qpUrl = SafeUrlResolver.resolvePdfUrl(baseUrl, paperDto.pastPaper)
                    if (qpUrl != null) {
                        val docId = "$paperId-${DocumentType.QUESTION_PAPER.wireValue}"
                        if (seenDocumentIds.add(docId)) {
                            val existing = existingDocumentsById[docId]
                            docsForPaper += DocumentEntity(
                                id = docId,
                                paperId = paperId,
                                learningAreaId = subjectId,
                                learningAreaName = subjectName,
                                learningAreaCategory = subject.category?.trim()?.takeIf { it.isNotEmpty() },
                                year = year,
                                paperNumber = paperNumber,
                                paperTitle = paperTitle,
                                type = DocumentType.QUESTION_PAPER.wireValue,
                                title = "$subjectName $year $paperTitle - Question Paper",
                                remoteUrl = qpUrl,
                                fileSizeBytes = existing?.fileSizeBytes,
                                updatedAt = dto.lastUpdated,
                                localPath = existing?.localPath,
                                downloadState = existing?.downloadState ?: DownloadState.NOT_DOWNLOADED.name,
                                downloadProgress = existing?.downloadProgress ?: 0,
                                downloadError = existing?.downloadError,
                                isListedOnline = true
                            )
                        }
                    }

                    val msUrl = SafeUrlResolver.resolvePdfUrl(baseUrl, paperDto.markingScheme)
                    if (msUrl != null) {
                        val docId = "$paperId-${DocumentType.MARKING_SCHEME.wireValue}"
                        if (seenDocumentIds.add(docId)) {
                            val existing = existingDocumentsById[docId]
                            docsForPaper += DocumentEntity(
                                id = docId,
                                paperId = paperId,
                                learningAreaId = subjectId,
                                learningAreaName = subjectName,
                                learningAreaCategory = subject.category?.trim()?.takeIf { it.isNotEmpty() },
                                year = year,
                                paperNumber = paperNumber,
                                paperTitle = paperTitle,
                                type = DocumentType.MARKING_SCHEME.wireValue,
                                title = "$subjectName $year $paperTitle - Marking Scheme",
                                remoteUrl = msUrl,
                                fileSizeBytes = existing?.fileSizeBytes,
                                updatedAt = dto.lastUpdated,
                                localPath = existing?.localPath,
                                downloadState = existing?.downloadState ?: DownloadState.NOT_DOWNLOADED.name,
                                downloadProgress = existing?.downloadProgress ?: 0,
                                downloadError = existing?.downloadError,
                                isListedOnline = true
                            )
                        }
                    }

                    if (docsForPaper.isNotEmpty()) {
                        subjectPapers += PaperEntity(
                            id = paperId,
                            learningAreaId = subjectId,
                            year = year,
                            paperNumber = paperNumber,
                            title = paperTitle,
                            paperCode = paperDto.paperCode?.trim()?.takeIf { it.isNotEmpty() },
                            isListedOnline = true
                        )
                        subjectDocs += docsForPaper
                    }
                }
            }

            // Do not include empty learning areas (PRD Section 6.2)
            if (subjectDocs.isNotEmpty()) {
                learningAreas += LearningAreaEntity(
                    id = subjectId,
                    name = subjectName,
                    category = subject.category?.trim()?.takeIf { it.isNotEmpty() },
                    iconKey = subjectId,
                    sortOrder = subject.sortOrder,
                    isListedOnline = true
                )
                papers += subjectPapers
                documents += subjectDocs
            }
        }

        if (learningAreas.isEmpty() || documents.isEmpty()) return null

        return ParsedCatalog(
            version = dto.version,
            lastUpdated = dto.lastUpdated?.trim()?.takeIf { it.isNotEmpty() },
            learningAreas = learningAreas,
            papers = papers,
            documents = documents
        )
    }

    fun LearningAreaSummaryRow.toDomain(): LearningArea = LearningArea(
        id = id,
        name = name,
        category = category,
        iconKey = iconKey,
        sortOrder = sortOrder,
        yearCount = yearCount,
        paperCount = paperCount,
        documentCount = documentCount
    )

    fun DocumentWithBookmark.toDomain(): Document = Document(
        id = id,
        paperId = paperId,
        learningAreaId = learningAreaId,
        learningAreaName = learningAreaName,
        year = year,
        paperNumber = paperNumber,
        paperTitle = paperTitle,
        type = DocumentType.fromWire(type),
        title = title,
        remoteUrl = remoteUrl,
        fileSizeBytes = fileSizeBytes,
        updatedAt = updatedAt,
        localPath = localPath,
        downloadState = runCatching { DownloadState.valueOf(downloadState) }
            .getOrDefault(DownloadState.NOT_DOWNLOADED),
        downloadProgress = downloadProgress,
        downloadError = downloadError,
        isListedOnline = isListedOnline,
        isBookmarked = isBookmarked
    )

    fun BookmarkWithDocument.toDomain(): BookmarkItem = BookmarkItem(
        document = Document(
            id = id,
            paperId = paperId,
            learningAreaId = learningAreaId,
            learningAreaName = learningAreaName,
            year = year,
            paperNumber = paperNumber,
            paperTitle = paperTitle,
            type = DocumentType.fromWire(type),
            title = title,
            remoteUrl = remoteUrl,
            fileSizeBytes = fileSizeBytes,
            updatedAt = updatedAt,
            localPath = localPath,
            downloadState = runCatching { DownloadState.valueOf(downloadState) }
                .getOrDefault(DownloadState.NOT_DOWNLOADED),
            downloadProgress = downloadProgress,
            downloadError = downloadError,
            isListedOnline = isListedOnline,
            isBookmarked = true
        ),
        createdAt = createdAt
    )

    fun RecentWithDocument.toDomain(): RecentItem = RecentItem(
        document = Document(
            id = id,
            paperId = paperId,
            learningAreaId = learningAreaId,
            learningAreaName = learningAreaName,
            year = year,
            paperNumber = paperNumber,
            paperTitle = paperTitle,
            type = DocumentType.fromWire(type),
            title = title,
            remoteUrl = remoteUrl,
            fileSizeBytes = fileSizeBytes,
            updatedAt = updatedAt,
            localPath = localPath,
            downloadState = runCatching { DownloadState.valueOf(downloadState) }
                .getOrDefault(DownloadState.NOT_DOWNLOADED),
            downloadProgress = downloadProgress,
            downloadError = downloadError,
            isListedOnline = isListedOnline,
            isBookmarked = isBookmarked
        ),
        lastViewedAt = lastViewedAt
    )
}
