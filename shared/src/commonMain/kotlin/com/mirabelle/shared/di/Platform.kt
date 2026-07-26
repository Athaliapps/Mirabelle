package com.mirabelle.shared.di

import com.mirabelle.shared.repository.AuthRequiredException
import com.mirabelle.shared.repository.ClientAuthStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

fun provideHttpClient(): HttpClient {
    return HttpClient(providePlatformHttpClient()) {
        expectSuccess = true
        install(HttpTimeout) {
            connectTimeoutMillis = 3_000
            requestTimeoutMillis = 210_000
            socketTimeoutMillis = 210_000
        }
        install(ContentNegotiation) {
            json(
                Json {
                    prettyPrint = true
                    isLenient = true
                    ignoreUnknownKeys = true
                }
            )
        }
        defaultRequest {
            ClientAuthStore.authorizationHeader()?.let {
                headers.append(HttpHeaders.Authorization, it)
            }
        }
        HttpResponseValidator {
            handleResponseExceptionWithRequest { exception, _ ->
                if (
                    exception is ClientRequestException &&
                        exception.response.status == HttpStatusCode.Unauthorized
                ) {
                    throw AuthRequiredException()
                }
            }
        }
    }
}

expect fun providePlatformHttpClient(): HttpClientEngineFactory<HttpClientEngineConfig>

expect fun provideBaseUrl(): String
