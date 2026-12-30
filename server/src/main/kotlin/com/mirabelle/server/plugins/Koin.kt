package com.mirabelle.server.plugins

import com.mirabelle.server.ai.RemoteAiGatewayClient
import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.archive.ArchiveMediaStore
import com.mirabelle.server.archive.ArchiveService
import com.mirabelle.server.auth.AuthService
import com.mirabelle.server.auth.AuthSessionDao
import com.mirabelle.server.auth.ExternalJwksClient
import com.mirabelle.server.auth.ExternalJwtAuthenticator
import com.mirabelle.server.auth.HttpExternalJwksClient
import com.mirabelle.server.auth.HttpOidcJwtMetadataClient
import com.mirabelle.server.auth.OidcBearerAuthenticator
import com.mirabelle.server.auth.OidcBearerJwtVerifier
import com.mirabelle.server.auth.OidcClient
import com.mirabelle.server.auth.OidcJwtMetadataClient
import com.mirabelle.server.auth.ServerAuthConfig
import com.mirabelle.server.auth.jwksHttpClient
import com.mirabelle.server.config.ServerConfig
import com.mirabelle.server.db.dao.CocktailDao
import com.mirabelle.server.db.dao.CookingSessionDao
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.DrinkDao
import com.mirabelle.server.db.dao.ImageDao
import com.mirabelle.server.db.dao.IngredientDao
import com.mirabelle.server.db.dao.RecipeDao
import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.db.dao.ShoppingDao
import com.mirabelle.server.db.dao.UserSettingsDao
import com.mirabelle.server.db.dao.WineDao
import com.mirabelle.server.images.ImageStorage
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.ConnectionPool
import okhttp3.Protocol
import org.koin.core.qualifier.named
import org.koin.dsl.module
import org.koin.dsl.onClose
import org.koin.ktor.plugin.Koin

internal val gatewayHttp = named("hosted-gateway-http")

private fun aiHttpClient(hostedGateway: Boolean): HttpClient =
    HttpClient(OkHttp) {
        expectSuccess = false
        if (hostedGateway) {
            engine {
                config {
                    // A suspended tenant can retain an unusable gateway connection.
                    protocols(listOf(Protocol.HTTP_1_1))
                    connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
                    retryOnConnectionFailure(false)
                }
            }
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            val aiTimeout =
                ServerConfig.value("MIRABELLE_AI_REQUEST_TIMEOUT_MS", "180000").toLongOrNull()
                    ?: 180_000
            requestTimeoutMillis = aiTimeout
            socketTimeoutMillis = aiTimeout
        }
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
    }

val serverModule = module {
    single { aiHttpClient(hostedGateway = false) } onClose { it?.close() }
    single(gatewayHttp) { aiHttpClient(hostedGateway = true) } onClose { it?.close() }
    single { ServerAuthConfig.load() }
    single { AuthSessionDao(get()) }
    single { OidcClient(get(), get()) }
    single<OidcJwtMetadataClient> { HttpOidcJwtMetadataClient(get()) }
    single<OidcBearerAuthenticator> { OidcBearerJwtVerifier(get(), get()) }
    single(named("jwks-http")) { jwksHttpClient() } onClose { it?.close() }
    single<ExternalJwksClient> { HttpExternalJwksClient(get(named("jwks-http"))) }
    single { ExternalJwtAuthenticator(get(), get()) }
    single { AuthService(get(), get(), get(), get(), get()) }
    single { UserSettingsDao() }
    single { ImageStorage() }
    single { ImageDao(get()) }
    single { IngredientDao() }
    single { RecipeImportSettingsDao() }
    single { RecipeDao(get()) }
    single { WineDao(get()) }
    single { DrinkDao(get()) }
    single { CocktailDao(get()) }
    single { ShoppingDao(get(), get(), get()) }
    single { DinnerDao(get(), get(), get()) }
    single { CookingSessionDao(get(), get()) }
    single {
        val authConfig: ServerAuthConfig = get()
        val gateway =
            authConfig.remoteAiGateway?.let {
                RemoteAiGatewayClient(
                    http = get(gatewayHttp),
                    gateway = it,
                    tenant = requireNotNull(authConfig.externalJwt),
                )
            }
        WineAiEnrichmentService(get(), remoteGateway = gateway)
    }
    single {
        val auth: ServerAuthConfig = get()
        val remote =
            auth.remoteAiGateway?.let {
                RemoteAiGatewayClient(get(gatewayHttp), it, requireNotNull(auth.externalJwt))
            }
        com.mirabelle.server.images.RecipeImageSearchService(get(), get(), get(), remote)
    }
    single { ArchiveMediaStore(get(), get()) }
    single { ArchiveService(get(), get(), get(), get(), get(), get(), get(), get()) }
}

fun Application.configureKoin() {
    install(Koin) { modules(serverModule) }
}
