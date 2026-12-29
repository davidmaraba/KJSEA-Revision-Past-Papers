package com.fedha.kjsearevision.data.remote.network

import okhttp3.OkHttpClient

object NetworkDebugConfig {
    fun configure(builder: OkHttpClient.Builder) {
        // No HTTP body/header logging in release builds
    }
}
