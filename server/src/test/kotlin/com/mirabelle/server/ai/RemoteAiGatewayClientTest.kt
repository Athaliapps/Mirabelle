package com.mirabelle.server.ai

import com.mirabelle.server.auth.ExternalJwtAuthConfig
import com.mirabelle.server.auth.RemoteAiGatewayConfig
import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.RemoteAiCompletionRequestDto
import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

class RemoteAiGatewayClientTest {
    @Test
    fun `tenant service exchanges origin credential and reuses typed service token`() =
        runBlocking {
            val tokenExchanges = AtomicInteger()
            val enrichments = AtomicInteger()
            val completions = mutableListOf<RemoteAiCompletionRequestDto>()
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
                    "/v1/ai/v1/completions" -> {
                        assertEquals(
                            "Bearer scoped-service-token",
                            request.headers[HttpHeaders.Authorization],
                        )
                        val payload =
                            Json.decodeFromString<RemoteAiCompletionRequestDto>(
                                (request.body as TextContent).text
                            )
                        completions += payload
                        val content =
                            if (payload.operation == "drink_enrichment")
                                "{\"name\":\"Gin\",\"abv\":40}"
                            else if (payload.operation == "recipe_photo_recognition")
                                """{"status":"single","name":"Photo recipe","warnings":[]}"""
                            else if (payload.operation == "recipe_wine_pairing")
                                "{\"notes\":\"Loire white\"}"
                            else
                                "{\"candidates\":[],\"extracted\":{\"id\":null,\"name\":\"Sancerre\"},\"warnings\":[]}"
                        val escaped =
                            Json.encodeToString(kotlinx.serialization.serializer<String>(), content)
                        respond(
                            """{"content":$escaped,"quota":{"limit":100,"used":3,"remaining":97,"periodStart":"2026-08-01T00:00:00Z","periodEnd":"2026-09-01T00:00:00Z"}}""",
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
            val recipe =
                RecipeDto(
                    "test-recipe",
                    "Roast chicken",
                    30,
                    2,
                    ingredients = emptyList(),
                    steps = emptyList(),
                )
            assertEquals("Loire white", service.suggestRecipeWinePairingNotes(recipe, "en").notes)
            val winePhoto =
                service.recognizePhoto(
                    UploadedImagePart("photo", "label.jpg", "image/jpeg", byteArrayOf(1, 2, 3)),
                    "en",
                )
            assertEquals("Sancerre", winePhoto.extracted?.name)
            assertEquals("extracted", winePhoto.extracted?.id)
            assertEquals(
                40.0,
                service
                    .enrichDrink(com.mirabelle.shared.dto.DrinkEnrichmentRequestDto(name = "Gin"))
                    .abv,
            )
            assertEquals(
                "Photo recipe",
                service
                    .recognizeRecipePhoto(
                        listOf(
                            UploadedImagePart(
                                "first",
                                "page1.jpg",
                                "image/jpeg",
                                byteArrayOf(255.toByte(), 216.toByte(), 255.toByte()),
                            ),
                            UploadedImagePart(
                                "second",
                                "page2.jpg",
                                "image/jpeg",
                                byteArrayOf(255.toByte(), 216.toByte(), 255.toByte(), 1),
                            ),
                        ),
                        "en",
                    )
                    .name,
            )
            assertEquals(
                listOf(
                    "recipe_wine_pairing",
                    "wine_photo_recognition",
                    "drink_enrichment",
                    "recipe_photo_recognition",
                ),
                completions.map { it.operation },
            )
            assertTrue(
                completions
                    .single { it.operation == "wine_photo_recognition" }
                    .messages
                    .toString()
                    .contains("data:image/jpeg;base64,AQID")
            )
            val recipeParts =
                completions
                    .single { it.operation == "recipe_photo_recognition" }
                    .messages
                    .last()
                    .jsonObject
                    .getValue("content")
                    .jsonArray
            assertEquals(
                listOf("data:image/jpeg;base64,/9j/", "data:image/jpeg;base64,/9j/AQ=="),
                recipeParts.drop(1).map {
                    it.jsonObject
                        .getValue("image_url")
                        .jsonObject
                        .getValue("url")
                        .jsonPrimitive
                        .content
                },
            )
            assertTrue(completions.all { it.tenantId == "018f3b3f-47ca-7f89-88aa-35f747a7a321" })
            assertEquals(1, tokenExchanges.get())
            assertEquals(2, enrichments.get())
            http.close()
        }
}
