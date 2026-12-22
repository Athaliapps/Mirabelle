package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class WineEnrichmentRepositoryTest {
    @Test
    fun sendsCurrentWineFieldsAndDecodesSuggestion() = runBlocking {
        val client =
            HttpClient(
                MockEngine { request ->
                    assertEquals(HttpMethod.Post, request.method)
                    assertEquals("/api/wines/enrich", request.url.encodedPath)
                    val body =
                        Json.decodeFromString<WineEnrichmentRequestDto>(
                            (request.body as TextContent).text
                        )
                    assertEquals("fr", body.language)
                    assertEquals("Existing wine", body.name)
                    assertEquals("Existing notes", body.notes)
                    respond(
                        """{"name":"Suggested wine","organo":{"acidity":3},"rating":5,"image":{"id":"other"}}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            ) {
                install(HttpTimeout)
            }
        client.use {
            val result =
                KtorWineRepository(it, "http://localhost")
                    .enrichWine(
                        WineEnrichmentRequestDto(
                            language = "fr",
                            name = "Existing wine",
                            notes = "Existing notes",
                        )
                    )
            assertEquals("Suggested wine", result.name)
            assertEquals(3, result.organo?.acidity)
            assertNull(result.type)
        }
    }

    @Test
    fun mapsProviderErrorToWineEnrichmentError() = runBlocking {
        val client =
            HttpClient(
                MockEngine {
                    respond(
                        """{"error":"Provider unavailable"}""",
                        status = HttpStatusCode.ServiceUnavailable,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            ) {
                expectSuccess = true
                install(HttpTimeout)
            }
        client.use {
            val error =
                assertFailsWith<WineEnrichmentException> {
                    KtorWineRepository(it, "http://localhost")
                        .enrichWine(WineEnrichmentRequestDto(name = "Wine"))
                }
            assertEquals("Provider unavailable", error.message)
        }
    }

    @Test
    fun malformedSuggestionFailsWithoutProducingPreview() =
        runBlocking<Unit> {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            """{"name":42,"organo":{"acidity":"high"}}""",
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                ) {
                    install(HttpTimeout)
                }
            client.use {
                assertFailsWith<Exception> {
                    KtorWineRepository(it, "http://localhost")
                        .enrichWine(WineEnrichmentRequestDto(name = "Wine"))
                }
            }
        }
}
