package com.fedha.kjsearevision.data.remote.network

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

object NetworkDebugConfig {
    fun configure(builder: OkHttpClient.Builder) {
        val interceptor = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }
        builder.addInterceptor(interceptor)
    }
}
