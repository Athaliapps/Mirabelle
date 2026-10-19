package com.mirabelle.shared.di

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.engine.darwin.DarwinClientEngineConfig

object IosConnection {
    var apiBaseUrl: String? = null
}

actual fun providePlatformHttpClient(): HttpClientEngineFactory<HttpClientEngineConfig> = Darwin

actual fun provideBaseUrl(): String =
    IosConnection.apiBaseUrl ?: error("iOS configuration must precede DI")

actual fun configurePlatformNetworking(config: io.ktor.client.HttpClientConfig<*>) {
    config.engine {
        (this as DarwinClientEngineConfig).configureSession {
            URLCache = null
            HTTPShouldSetCookies = false
        }
    }
}
