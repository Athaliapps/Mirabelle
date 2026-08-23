package com.mirabelle.server.ai

import com.mirabelle.server.auth.ExternalJwtAuthConfig
import com.mirabelle.server.auth.RemoteAiGatewayConfig
import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class RemoteAiGatewayClientTest {
    @Test
    fun `tenant service exchanges origin credential and reuses typed service token`() =
        runBlocking {
            val tokenExchanges = AtomicInteger()
            val enrichments = AtomicInteger()
            val engine = MockEngine { request ->
                when (request.url.encodedPath) {
                    "/v1/ai/service-token" -> {
                        tokenExchanges.incrementAndGet()
                        assertEquals(
                            "Mirabelle-Origin origin-credential-at-least-32-characters",
                            request.headers[HttpHeaders.Authorization],
                        )
                        respond(
                            """{"accessToken":"scoped-service-token","tokenType":"Bearer","expiresAt":"2099-01-01T00:00:00Z","scope":"ai:wine-enrichment:v1"}""",
                            HttpStatusCode.OK,
                            headersOf(
                                HttpHeaders.ContentType,
                                ContentType.Application.Json.toString(),
                            ),
                        )
                    }
                    "/v1/ai/v1/wine/enrich" -> {
                        enrichments.incrementAndGet()
                        assertEquals(
                            "Bearer scoped-service-token",
                            request.headers[HttpHeaders.Authorization],
                        )
                        respond(
                            """{"result":{"region":"Loire","notes":"Mineral"},"quota":{"limit":100,"used":1,"remaining":99,"periodStart":"2026-08-01T00:00:00Z","periodEnd":"2026-09-01T00:00:00Z"}}""",
                            HttpStatusCode.OK,
                            headersOf(
                                HttpHeaders.ContentType,
                                ContentType.Application.Json.toString(),
                            ),
                        )
                    }
                    else -> error("Unexpected gateway path ${request.url.encodedPath}")
                }
            }
            val http =
                HttpClient(engine) {
                    expectSuccess = false
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val gateway =
                RemoteAiGatewayClient(
                    http,
                    RemoteAiGatewayConfig("https://mirabelle.test", "mirabelle-ai-gateway"),
                    ExternalJwtAuthConfig(
                        tenantId = "018f3b3f-47ca-7f89-88aa-35f747a7a321",
                        issuer = "https://id.mirabelle.test",
                        audience = "mirabelle-tenant",
                        jwksUrl = "https://id.mirabelle.test/.well-known/jwks.json",
                        originCredential = "origin-credential-at-least-32-characters",
                    ),
                )
            val service = WineAiEnrichmentService(http, remoteGateway = gateway, apiKey = null)

            assertEquals(
                "Loire",
                service.enrich(WineEnrichmentRequestDto(name = "Sancerre"), "request-0001").region,
            )
            assertEquals(
                "Mineral",
                service.enrich(WineEnrichmentRequestDto(name = "Sancerre"), "request-0002").notes,
            )
            assertEquals(1, tokenExchanges.get())
            assertEquals(2, enrichments.get())
            http.close()
        }
}
