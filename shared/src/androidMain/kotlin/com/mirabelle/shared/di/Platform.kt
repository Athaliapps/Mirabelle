@file:kotlin.jvm.JvmName("AndroidPlatformKt")

package com.mirabelle.shared.di

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.okhttp.OkHttp

actual fun providePlatformHttpClient(): HttpClientEngineFactory<HttpClientEngineConfig> {
    return OkHttp
}

object AndroidConnection {
    var apiBaseUrl: String? = null
}

actual fun provideBaseUrl(): String =
    AndroidConnection.apiBaseUrl
        ?: System.getProperty("mirabelle.baseUrl")?.takeIf { it.isNotBlank() }
        ?: error("Android connection configuration was not initialized")

actual fun configurePlatformNetworking(config: io.ktor.client.HttpClientConfig<*>) {
    config.engine {
        (this as io.ktor.client.engine.okhttp.OkHttpConfig).config {
            retryOnConnectionFailure(false)
        }
    }
}
