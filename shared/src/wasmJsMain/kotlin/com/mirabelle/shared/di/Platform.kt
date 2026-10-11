package com.mirabelle.shared.di

import io.ktor.client.*
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.js.*
import io.ktor.client.plugins.api.*
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.withTimeout

actual fun providePlatformHttpClient(): HttpClientEngineFactory<HttpClientEngineConfig> {
    return Js
}

actual fun provideBaseUrl(): String {
    val configuredBaseUrl = configuredApiBaseUrl()

    return configuredBaseUrl.takeIf { it.isNotBlank() } ?: "http://localhost:8081"
}

@OptIn(ExperimentalWasmJsInterop::class)
@JsFun("() => globalThis.MIRABELLE_API_BASE_URL || ''")
private external fun configuredApiBaseUrl(): String

class CoroutineTimeoutConfig {
    var timeoutMillis: Long = 1_000L
}

val CoroutineTimeout =
    createClientPlugin("CoroutineTimeout", ::CoroutineTimeoutConfig) {
        val timeout = pluginConfig.timeoutMillis
        on(Send) { request -> withTimeout(timeout.milliseconds) { proceed(request) } }
    }

actual fun configurePlatformNetworking(config: io.ktor.client.HttpClientConfig<*>) = Unit
