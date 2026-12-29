package com.fedha.kjsearevision.domain.model

enum class DocumentType(val wireValue: String, val displayLabel: String, val shortLabel: String) {
    QUESTION_PAPER("question_paper", "Question Paper", "QP"),
    MARKING_SCHEME("marking_scheme", "Marking Scheme", "MS");

    companion object {
        fun fromWire(value: String): DocumentType = when (value.lowercase()) {
            "marking_scheme", "markingscheme" -> MARKING_SCHEME
            else -> QUESTION_PAPER
        }
    }
}

enum class DownloadState {
    NOT_DOWNLOADED,
    QUEUED,
    DOWNLOADING,
    DOWNLOADED,
    FAILED;

    val isActive: Boolean
        get() = this == QUEUED || this == DOWNLOADING
}

enum class ThemeMode(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

data class Document(
    val id: String,
    val paperId: String,
    val learningAreaId: String,
    val learningAreaName: String,
    val year: Int,
    val paperNumber: Int,
    val paperTitle: String,
    val type: DocumentType,
    val title: String,
    val remoteUrl: String,
    val fileSizeBytes: Long? = null,
    val updatedAt: String? = null,
    val localPath: String? = null,
    val downloadState: DownloadState = DownloadState.NOT_DOWNLOADED,
    val downloadProgress: Int = 0,
    val downloadError: String? = null,
    val isListedOnline: Boolean = true,
    val isBookmarked: Boolean = false
)

data class Paper(
    val id: String,
    val learningAreaId: String,
    val learningAreaName: String,
    val year: Int,
    val paperNumber: Int,
    val title: String,
    val paperCode: String? = null,
    val documents: List<Document>
) {
    val questionPaper: Document?
        get() = documents.firstOrNull { it.type == DocumentType.QUESTION_PAPER && it.isListedOnline }
            ?: documents.firstOrNull { it.type == DocumentType.QUESTION_PAPER }

    val markingScheme: Document?
        get() = documents.firstOrNull { it.type == DocumentType.MARKING_SCHEME && it.isListedOnline }
            ?: documents.firstOrNull { it.type == DocumentType.MARKING_SCHEME }
}

data class LearningArea(
    val id: String,
    val name: String,
    val category: String? = null,
    val iconKey: String? = null,
    val sortOrder: Int? = null,
    val yearCount: Int = 0,
    val paperCount: Int = 0,
    val documentCount: Int = 0
)

data class BookmarkItem(
    val document: Document,
    val createdAt: Long
)

data class RecentItem(
    val document: Document,
    val lastViewedAt: Long
)

data class SearchResult(
    val document: Document,
    val matchedReason: String
)

data class StorageSummary(
    val downloadedCount: Int,
    val totalBytes: Long
)

data class CatalogInfo(
    val catalogVersion: Int?,
    val lastUpdated: String?,
    val lastSuccessfulFetchAt: Long,
    val isRefreshing: Boolean = false,
    val isOffline: Boolean = false,
    val statusMessage: String? = null
)

sealed interface CatalogRefreshResult {
    data class Success(val subjectCount: Int, val notModified: Boolean = false) : CatalogRefreshResult
    data class Failure(val message: String, val hasCachedData: Boolean) : CatalogRefreshResult
}
