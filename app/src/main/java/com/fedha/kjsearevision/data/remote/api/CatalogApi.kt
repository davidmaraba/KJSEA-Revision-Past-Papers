package com.fedha.kjsearevision.data.remote.api

import com.fedha.kjsearevision.BuildConfig
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

interface CatalogApi {
    @GET(BuildConfig.CATALOG_ENDPOINT)
    suspend fun fetchCatalogRaw(
        @Header("If-None-Match") ifNoneMatch: String? = null,
        @Header("If-Modified-Since") ifModifiedSince: String? = null
    ): Response<ResponseBody>
}
