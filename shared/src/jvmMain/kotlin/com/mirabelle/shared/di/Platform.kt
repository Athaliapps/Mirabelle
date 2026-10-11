@file:kotlin.jvm.JvmName("JvmPlatformKt")

package com.mirabelle.shared.di

import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.okhttp.OkHttp

actual fun providePlatformHttpClient(): HttpClientEngineFactory<HttpClientEngineConfig> {
    return OkHttp
}

actual fun provideBaseUrl(): String = "http://localhost:8081"

actual fun configurePlatformNetworking(config: io.ktor.client.HttpClientConfig<*>) = Unit
