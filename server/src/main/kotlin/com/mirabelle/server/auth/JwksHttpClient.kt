package com.mirabelle.server.auth

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Protocol

internal fun jwksHttpClient(): HttpClient =
    HttpClient(OkHttp) {
        expectSuccess = false
        engine {
            config {
                // Keys are cached by the authenticator for five minutes. Open a fresh connection
                // for refreshes: a suspended tenant can retain a dead HTTP/2 connection
                // indefinitely.
                protocols(listOf(Protocol.HTTP_1_1))
                connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
            }
        }
        install(HttpTimeout) {
            connectTimeoutMillis = JWKS_REQUEST_TIMEOUT_MILLIS
            requestTimeoutMillis = JWKS_REQUEST_TIMEOUT_MILLIS
            socketTimeoutMillis = JWKS_REQUEST_TIMEOUT_MILLIS
        }
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }
