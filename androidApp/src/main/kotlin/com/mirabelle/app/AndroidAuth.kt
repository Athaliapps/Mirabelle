package com.mirabelle.app

import android.util.Base64
import com.mirabelle.app.auth.AuthCredentialStore
import com.mirabelle.shared.auth.*
import com.mirabelle.shared.di.AndroidConnection
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import java.security.MessageDigest
import java.security.SecureRandom
import kotlinx.serialization.json.Json

internal fun initializeAndroidAuth() {
    AndroidConnection.apiBaseUrl = BuildConfig.API_ORIGIN
    if (BuildConfig.ENVIRONMENT !in setOf("staging", "production")) return
    val config =
        HostedAuthConfig(
            BuildConfig.ENVIRONMENT,
            BuildConfig.IDENTITY_ORIGIN,
            BuildConfig.API_ORIGIN,
            BuildConfig.OAUTH_CLIENT_ID,
            BuildConfig.OAUTH_REDIRECT_URI,
        )
    val client =
        HttpClient(OkHttp) {
            expectSuccess = false
            followRedirects = false
            engine { config { retryOnConnectionFailure(false) } }
            install(HttpTimeout) {
                requestTimeoutMillis = 30_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 30_000
            }
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }
    fun encode(bytes: ByteArray) =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    val random = SecureRandom()
    HostedAuthRuntime.initialize(
        HostedSession(
            config,
            object : HostedSessionStorage {
                override fun read() = AuthCredentialStore.readHostedSession()

                override fun write(record: HostedSessionRecord?) =
                    AuthCredentialStore.writeHostedSession(record)
            },
            KtorHostedOAuthApi(client, config, System::currentTimeMillis),
            System::currentTimeMillis,
            { encode(ByteArray(32).also(random::nextBytes)) },
            {
                encode(
                    MessageDigest.getInstance("SHA-256").digest(it.toByteArray(Charsets.US_ASCII))
                )
            },
        )
    )
}
