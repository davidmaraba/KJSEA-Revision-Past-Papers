package com.fedha.kjsearevision.di

import android.content.Context
import androidx.room.Room
import com.fedha.kjsearevision.BuildConfig
import com.fedha.kjsearevision.core.common.Constants
import com.fedha.kjsearevision.core.util.AnalyticsTracker
import com.fedha.kjsearevision.core.util.PrivacySafeAnalyticsTracker
import com.fedha.kjsearevision.data.local.dao.BookmarkDao
import com.fedha.kjsearevision.data.local.dao.CatalogMetadataDao
import com.fedha.kjsearevision.data.local.dao.DocumentDao
import com.fedha.kjsearevision.data.local.dao.LearningAreaDao
import com.fedha.kjsearevision.data.local.dao.PaperDao
import com.fedha.kjsearevision.data.local.dao.RecentlyViewedDao
import com.fedha.kjsearevision.data.local.database.KjseaDatabase
import com.fedha.kjsearevision.data.remote.api.CatalogApi
import com.fedha.kjsearevision.data.remote.network.NetworkDebugConfig
import com.fedha.kjsearevision.data.repository.BookmarkRepositoryImpl
import com.fedha.kjsearevision.data.repository.CatalogRepositoryImpl
import com.fedha.kjsearevision.data.repository.DownloadRepositoryImpl
import com.fedha.kjsearevision.data.repository.RecentHistoryRepositoryImpl
import com.fedha.kjsearevision.data.repository.SettingsRepositoryImpl
import com.fedha.kjsearevision.domain.repository.BookmarkRepository
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import com.fedha.kjsearevision.domain.repository.DownloadRepository
import com.fedha.kjsearevision.domain.repository.RecentHistoryRepository
import com.fedha.kjsearevision.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DownloadClient

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private val httpsOnlyInterceptor = Interceptor { chain ->
        val request = chain.request()
        if (!request.url.isHttps) {
            throw IOException("Blocked non-HTTPS request to ${request.url.host}")
        }
        val response = chain.proceed(request)
        if (!response.request.url.isHttps) {
            response.close()
            throw IOException("Blocked redirect to non-HTTPS URL")
        }
        response
    }

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(@ApplicationContext context: Context): OkHttpClient {
        val cacheDir = File(context.cacheDir, "http_cache")
        val builder = OkHttpClient.Builder()
            .cache(Cache(cacheDir, 10L * 1024L * 1024L))
            .connectTimeout(Constants.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(Constants.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followSslRedirects(true)
            .followRedirects(true)
            .addInterceptor(httpsOnlyInterceptor)
        NetworkDebugConfig.configure(builder)
        return builder.build()
    }

    @Provides
    @Singleton
    @DownloadClient
    fun provideDownloadOkHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(Constants.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(Constants.DOWNLOAD_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followSslRedirects(true)
            .followRedirects(true)
            .addInterceptor(httpsOnlyInterceptor)
        NetworkDebugConfig.configure(builder)
        return builder.build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(BuildConfig.CATALOG_BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideCatalogApi(retrofit: Retrofit): CatalogApi =
        retrofit.create(CatalogApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): KjseaDatabase =
        Room.databaseBuilder(context, KjseaDatabase::class.java, "kjsea_revision.db")
            .fallbackToDestructiveMigration(dropAllTables = false)
            .build()

    @Provides
    fun provideLearningAreaDao(db: KjseaDatabase): LearningAreaDao = db.learningAreaDao()

    @Provides
    fun providePaperDao(db: KjseaDatabase): PaperDao = db.paperDao()

    @Provides
    fun provideDocumentDao(db: KjseaDatabase): DocumentDao = db.documentDao()

    @Provides
    fun provideBookmarkDao(db: KjseaDatabase): BookmarkDao = db.bookmarkDao()

    @Provides
    fun provideRecentlyViewedDao(db: KjseaDatabase): RecentlyViewedDao = db.recentlyViewedDao()

    @Provides
    fun provideCatalogMetadataDao(db: KjseaDatabase): CatalogMetadataDao = db.catalogMetadataDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCatalogRepository(impl: CatalogRepositoryImpl): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindDownloadRepository(impl: DownloadRepositoryImpl): DownloadRepository

    @Binds
    @Singleton
    abstract fun bindBookmarkRepository(impl: BookmarkRepositoryImpl): BookmarkRepository

    @Binds
    @Singleton
    abstract fun bindRecentHistoryRepository(impl: RecentHistoryRepositoryImpl): RecentHistoryRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindAnalyticsTracker(impl: PrivacySafeAnalyticsTracker): AnalyticsTracker
}
