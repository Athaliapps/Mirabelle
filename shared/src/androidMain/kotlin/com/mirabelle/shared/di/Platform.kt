@file:kotlin.jvm.JvmName("AndroidPlatformKt")

package com.mirabelle.shared.di

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.okhttp.OkHttp

actual fun providePlatformHttpClient(): HttpClientEngineFactory<HttpClientEngineConfig> {
    return OkHttp
}

actual fun provideBaseUrl(): String =
    System.getProperty("mirabelle.baseUrl")?.takeIf { it.isNotBlank() } ?: "http://10.0.2.2:8081"
