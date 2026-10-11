package com.mirabelle.shared.di

import com.mirabelle.shared.auth.HostedAuthRuntime
import com.mirabelle.shared.repository.AuthRequiredException
import com.mirabelle.shared.repository.ClientAuthStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

internal val SessionCredentials =
    createClientPlugin("SessionCredentials") {
        onRequest { request, _ ->
            val session = HostedAuthRuntime.session
            val url = request.url.buildString()
            if (session != null) {
                request.headers.remove(HttpHeaders.Authorization)
                session.authorizationHeader(url)?.let {
                    request.headers.append(HttpHeaders.Authorization, it)
                }
            } else if (!request.headers.contains(HttpHeaders.Authorization)) {
                ClientAuthStore.authorizationHeaderFor(url)?.let {
                    request.headers.append(HttpHeaders.Authorization, it)
                }
            }
        }
        onResponse { response ->
            if (response.status == HttpStatusCode.Unauthorized) {
                HostedAuthRuntime.session?.rejectAccess(
                    response.call.request.headers[HttpHeaders.Authorization]
                )
            }
        }
    }

fun provideHttpClient(): HttpClient {
    return HttpClient(providePlatformHttpClient()) {
        configurePlatformNetworking(this)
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
        // Credentials must never follow an API redirect to another origin.
        followRedirects = false
        install(SessionCredentials)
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

expect fun configurePlatformNetworking(config: io.ktor.client.HttpClientConfig<*>)
