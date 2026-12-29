package com.fedha.kjsearevision.data.local.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "learning_areas")
data class LearningAreaEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String? = null,
    val iconKey: String? = null,
    val sortOrder: Int? = null,
    val isListedOnline: Boolean = true
)

@Entity(
    tableName = "papers",
    foreignKeys = [
        ForeignKey(
            entity = LearningAreaEntity::class,
            parentColumns = ["id"],
            childColumns = ["learningAreaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("learningAreaId"), Index("year")]
)
data class PaperEntity(
    @PrimaryKey val id: String,
    val learningAreaId: String,
    val year: Int,
    val paperNumber: Int,
    val title: String,
    val paperCode: String? = null,
    val isListedOnline: Boolean = true
)

@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = PaperEntity::class,
            parentColumns = ["id"],
            childColumns = ["paperId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("paperId"), Index("downloadState"), Index("learningAreaId")]
)
data class DocumentEntity(
    @PrimaryKey val id: String,
    val paperId: String,
    val learningAreaId: String,
    val learningAreaName: String,
    val learningAreaCategory: String? = null,
    val year: Int,
    val paperNumber: Int,
    val paperTitle: String,
    val type: String,
    val title: String,
    val remoteUrl: String,
    val fileSizeBytes: Long? = null,
    val updatedAt: String? = null,
    val localPath: String? = null,
    val downloadState: String = "NOT_DOWNLOADED",
    val downloadProgress: Int = 0,
    val downloadError: String? = null,
    val isListedOnline: Boolean = true
)

@Entity(
    tableName = "bookmarks",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class BookmarkEntity(
    @PrimaryKey val documentId: String,
    val createdAt: Long
)

@Entity(
    tableName = "recently_viewed",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("lastViewedAt")]
)
data class RecentlyViewedEntity(
    @PrimaryKey val documentId: String,
    val lastViewedAt: Long
)

@Entity(tableName = "catalog_metadata")
data class CatalogMetadataEntity(
    @PrimaryKey val id: Int = 1,
    val catalogVersion: Int? = null,
    val updatedAt: String? = null,
    val lastSuccessfulFetchAt: Long = 0L,
    val etag: String? = null,
    val lastModifiedHeader: String? = null,
    val rawSchemaVersion: String? = null
)
