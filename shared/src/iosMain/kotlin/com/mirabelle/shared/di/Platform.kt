package com.mirabelle.shared.di

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.darwin.Darwin

actual fun providePlatformHttpClient(): HttpClientEngineFactory<HttpClientEngineConfig> {
    return Darwin
}

actual fun provideBaseUrl(): String = "http://localhost:8081"

actual fun configurePlatformNetworking(config: io.ktor.client.HttpClientConfig<*>) = Unit
