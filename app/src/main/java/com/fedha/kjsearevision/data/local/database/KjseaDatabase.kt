package com.fedha.kjsearevision.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.fedha.kjsearevision.data.local.dao.BookmarkDao
import com.fedha.kjsearevision.data.local.dao.CatalogMetadataDao
import com.fedha.kjsearevision.data.local.dao.DocumentDao
import com.fedha.kjsearevision.data.local.dao.LearningAreaDao
import com.fedha.kjsearevision.data.local.dao.PaperDao
import com.fedha.kjsearevision.data.local.dao.RecentlyViewedDao
import com.fedha.kjsearevision.data.local.entities.BookmarkEntity
import com.fedha.kjsearevision.data.local.entities.CatalogMetadataEntity
import com.fedha.kjsearevision.data.local.entities.DocumentEntity
import com.fedha.kjsearevision.data.local.entities.LearningAreaEntity
import com.fedha.kjsearevision.data.local.entities.PaperEntity
import com.fedha.kjsearevision.data.local.entities.RecentlyViewedEntity

@Database(
    entities = [
        LearningAreaEntity::class,
        PaperEntity::class,
        DocumentEntity::class,
        BookmarkEntity::class,
        RecentlyViewedEntity::class,
        CatalogMetadataEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KjseaDatabase : RoomDatabase() {
    abstract fun learningAreaDao(): LearningAreaDao
    abstract fun paperDao(): PaperDao
    abstract fun documentDao(): DocumentDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun recentlyViewedDao(): RecentlyViewedDao
    abstract fun catalogMetadataDao(): CatalogMetadataDao
}
