package com.fedha.kjsearevision.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.fedha.kjsearevision.data.local.entities.BookmarkEntity
import com.fedha.kjsearevision.data.local.entities.CatalogMetadataEntity
import com.fedha.kjsearevision.data.local.entities.DocumentEntity
import com.fedha.kjsearevision.data.local.entities.LearningAreaEntity
import com.fedha.kjsearevision.data.local.entities.PaperEntity
import com.fedha.kjsearevision.data.local.entities.RecentlyViewedEntity
import kotlinx.coroutines.flow.Flow

data class DocumentWithBookmark(
    val id: String,
    val paperId: String,
    val learningAreaId: String,
    val learningAreaName: String,
    val learningAreaCategory: String?,
    val year: Int,
    val paperNumber: Int,
    val paperTitle: String,
    val type: String,
    val title: String,
    val remoteUrl: String,
    val fileSizeBytes: Long?,
    val updatedAt: String?,
    val localPath: String?,
    val downloadState: String,
    val downloadProgress: Int,
    val downloadError: String?,
    val isListedOnline: Boolean,
    val isBookmarked: Boolean
)

data class BookmarkWithDocument(
    val id: String,
    val paperId: String,
    val learningAreaId: String,
    val learningAreaName: String,
    val learningAreaCategory: String?,
    val year: Int,
    val paperNumber: Int,
    val paperTitle: String,
    val type: String,
    val title: String,
    val remoteUrl: String,
    val fileSizeBytes: Long?,
    val updatedAt: String?,
    val localPath: String?,
    val downloadState: String,
    val downloadProgress: Int,
    val downloadError: String?,
    val isListedOnline: Boolean,
    val createdAt: Long
)

data class RecentWithDocument(
    val id: String,
    val paperId: String,
    val learningAreaId: String,
    val learningAreaName: String,
    val learningAreaCategory: String?,
    val year: Int,
    val paperNumber: Int,
    val paperTitle: String,
    val type: String,
    val title: String,
    val remoteUrl: String,
    val fileSizeBytes: Long?,
    val updatedAt: String?,
    val localPath: String?,
    val downloadState: String,
    val downloadProgress: Int,
    val downloadError: String?,
    val isListedOnline: Boolean,
    val isBookmarked: Boolean,
    val lastViewedAt: Long
)

data class LearningAreaSummaryRow(
    val id: String,
    val name: String,
    val category: String?,
    val iconKey: String?,
    val sortOrder: Int?,
    val yearCount: Int,
    val paperCount: Int,
    val documentCount: Int
)

@Dao
interface LearningAreaDao {
    @Query(
        """
        SELECT la.id, la.name, la.category, la.iconKey, la.sortOrder,
               COUNT(DISTINCT d.year) AS yearCount,
               COUNT(DISTINCT d.paperId) AS paperCount,
               COUNT(d.id) AS documentCount
        FROM learning_areas la
        INNER JOIN documents d ON d.learningAreaId = la.id AND d.isListedOnline = 1
        WHERE la.isListedOnline = 1
        GROUP BY la.id
        HAVING COUNT(d.id) > 0
        ORDER BY CASE WHEN la.sortOrder IS NULL THEN 1 ELSE 0 END, la.sortOrder ASC, la.name COLLATE NOCASE ASC
        """
    )
    fun observeNonEmptyLearningAreas(): Flow<List<LearningAreaSummaryRow>>

    @Upsert
    suspend fun upsertAll(items: List<LearningAreaEntity>)

    @Query("UPDATE learning_areas SET isListedOnline = 0 WHERE id NOT IN (:activeIds)")
    suspend fun markMissingOffline(activeIds: List<String>)

    @Query("SELECT COUNT(*) FROM learning_areas WHERE isListedOnline = 1")
    suspend fun countActive(): Int
}

@Dao
interface PaperDao {
    @Upsert
    suspend fun upsertAll(items: List<PaperEntity>)

    @Query("UPDATE papers SET isListedOnline = 0 WHERE id NOT IN (:activeIds)")
    suspend fun markMissingOffline(activeIds: List<String>)

    @Query(
        """
        SELECT * FROM papers
        WHERE learningAreaId = :learningAreaId AND isListedOnline = 1
        ORDER BY year DESC, paperNumber ASC
        """
    )
    fun observeByLearningArea(learningAreaId: String): Flow<List<PaperEntity>>
}

@Dao
interface DocumentDao {
    @Query(
        """
        SELECT d.*, CASE WHEN b.documentId IS NOT NULL THEN 1 ELSE 0 END AS isBookmarked
        FROM documents d
        LEFT JOIN bookmarks b ON b.documentId = d.id
        WHERE d.learningAreaId = :learningAreaId AND d.isListedOnline = 1
        ORDER BY d.year DESC, d.paperNumber ASC, d.type DESC
        """
    )
    fun observeDocumentsForLearningArea(learningAreaId: String): Flow<List<DocumentWithBookmark>>

    @Query(
        """
        SELECT d.*, CASE WHEN b.documentId IS NOT NULL THEN 1 ELSE 0 END AS isBookmarked
        FROM documents d
        LEFT JOIN bookmarks b ON b.documentId = d.id
        WHERE d.id = :documentId
        LIMIT 1
        """
    )
    fun observeDocumentById(documentId: String): Flow<DocumentWithBookmark?>

    @Query(
        """
        SELECT d.*, CASE WHEN b.documentId IS NOT NULL THEN 1 ELSE 0 END AS isBookmarked
        FROM documents d
        LEFT JOIN bookmarks b ON b.documentId = d.id
        WHERE d.id = :documentId
        LIMIT 1
        """
    )
    suspend fun getDocumentWithBookmarkById(documentId: String): DocumentWithBookmark?

    @Query("SELECT * FROM documents WHERE id = :documentId LIMIT 1")
    suspend fun getById(documentId: String): DocumentEntity?

    @Query("SELECT * FROM documents")
    suspend fun getAllSnapshot(): List<DocumentEntity>

    @Query(
        """
        SELECT d.*, CASE WHEN b.documentId IS NOT NULL THEN 1 ELSE 0 END AS isBookmarked
        FROM documents d
        LEFT JOIN bookmarks b ON b.documentId = d.id
        WHERE d.paperId = :paperId AND d.type = :type AND (d.isListedOnline = 1 OR d.downloadState = 'DOWNLOADED')
        ORDER BY d.isListedOnline DESC
        LIMIT 1
        """
    )
    suspend fun findCompanion(paperId: String, type: String): DocumentWithBookmark?

    @Query(
        """
        SELECT d.*, CASE WHEN b.documentId IS NOT NULL THEN 1 ELSE 0 END AS isBookmarked
        FROM documents d
        LEFT JOIN bookmarks b ON b.documentId = d.id
        WHERE d.isListedOnline = 1 OR d.downloadState = 'DOWNLOADED'
        ORDER BY d.learningAreaName COLLATE NOCASE ASC, d.year DESC, d.paperNumber ASC, d.type DESC
        """
    )
    fun observeSearchableDocuments(): Flow<List<DocumentWithBookmark>>

    @Query(
        """
        SELECT d.*, CASE WHEN b.documentId IS NOT NULL THEN 1 ELSE 0 END AS isBookmarked
        FROM documents d
        LEFT JOIN bookmarks b ON b.documentId = d.id
        WHERE d.downloadState IN ('QUEUED', 'DOWNLOADING', 'DOWNLOADED', 'FAILED')
        ORDER BY CASE d.downloadState
            WHEN 'DOWNLOADING' THEN 0
            WHEN 'QUEUED' THEN 1
            WHEN 'FAILED' THEN 2
            ELSE 3
        END, d.learningAreaName COLLATE NOCASE ASC, d.year DESC, d.paperNumber ASC
        """
    )
    fun observeDownloads(): Flow<List<DocumentWithBookmark>>

    @Query("SELECT * FROM documents WHERE downloadState = 'DOWNLOADED'")
    suspend fun getDownloadedSnapshot(): List<DocumentEntity>

    @Query("SELECT * FROM documents WHERE downloadState IN ('QUEUED', 'DOWNLOADING')")
    suspend fun getActiveDownloadsSnapshot(): List<DocumentEntity>

    @Upsert
    suspend fun upsertAll(items: List<DocumentEntity>)

    @Query("UPDATE documents SET isListedOnline = 0 WHERE id NOT IN (:activeIds)")
    suspend fun markMissingOffline(activeIds: List<String>)

    @Query(
        """
        UPDATE documents
        SET downloadState = :state,
            downloadProgress = :progress,
            downloadError = :error
        WHERE id = :documentId
        """
    )
    suspend fun updateDownloadStatus(
        documentId: String,
        state: String,
        progress: Int,
        error: String?
    )

    @Query(
        """
        UPDATE documents
        SET downloadState = 'DOWNLOADED',
            downloadProgress = 100,
            downloadError = NULL,
            localPath = :localPath,
            fileSizeBytes = :fileSizeBytes
        WHERE id = :documentId
        """
    )
    suspend fun markDownloaded(documentId: String, localPath: String, fileSizeBytes: Long)

    @Query(
        """
        UPDATE documents
        SET downloadState = 'NOT_DOWNLOADED',
            downloadProgress = 0,
            downloadError = NULL,
            localPath = NULL
        WHERE id = :documentId
        """
    )
    suspend fun clearLocalDownload(documentId: String)

    @Query("UPDATE documents SET fileSizeBytes = :sizeBytes WHERE id = :documentId AND :sizeBytes > 0")
    suspend fun updateFileSize(documentId: String, sizeBytes: Long)

    @Query(
        """
        DELETE FROM documents
        WHERE isListedOnline = 0
          AND downloadState = 'NOT_DOWNLOADED'
          AND localPath IS NULL
          AND id NOT IN (SELECT documentId FROM bookmarks)
          AND id NOT IN (SELECT documentId FROM recently_viewed)
        """
    )
    suspend fun pruneOrphanedOfflineDocuments()
}

@Dao
interface BookmarkDao {
    @Query(
        """
        SELECT d.*, b.createdAt
        FROM bookmarks b
        INNER JOIN documents d ON d.id = b.documentId
        ORDER BY b.createdAt DESC
        """
    )
    fun observeAllBookmarks(): Flow<List<BookmarkWithDocument>>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE documentId = :documentId)")
    fun observeIsBookmarked(documentId: String): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE documentId = :documentId)")
    suspend fun isBookmarked(documentId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE documentId = :documentId")
    suspend fun delete(documentId: String)

    @Transaction
    suspend fun toggle(documentId: String, nowMillis: Long): Boolean {
        return if (isBookmarked(documentId)) {
            delete(documentId)
            false
        } else {
            insert(BookmarkEntity(documentId = documentId, createdAt = nowMillis))
            true
        }
    }
}

@Dao
interface RecentlyViewedDao {
    @Query(
        """
        SELECT d.*,
               CASE WHEN b.documentId IS NOT NULL THEN 1 ELSE 0 END AS isBookmarked,
               r.lastViewedAt
        FROM recently_viewed r
        INNER JOIN documents d ON d.id = r.documentId
        LEFT JOIN bookmarks b ON b.documentId = d.id
        ORDER BY r.lastViewedAt DESC
        LIMIT :limit
        """
    )
    fun observeRecent(limit: Int): Flow<List<RecentWithDocument>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecentlyViewedEntity)

    @Query(
        """
        DELETE FROM recently_viewed
        WHERE documentId NOT IN (
            SELECT documentId FROM recently_viewed ORDER BY lastViewedAt DESC LIMIT :keepCount
        )
        """
    )
    suspend fun trimToLimit(keepCount: Int)

    @Query("DELETE FROM recently_viewed")
    suspend fun clearAll()
}

@Dao
interface CatalogMetadataDao {
    @Query("SELECT * FROM catalog_metadata WHERE id = 1 LIMIT 1")
    fun observeMetadata(): Flow<CatalogMetadataEntity?>

    @Query("SELECT * FROM catalog_metadata WHERE id = 1 LIMIT 1")
    suspend fun getMetadata(): CatalogMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CatalogMetadataEntity)
}
