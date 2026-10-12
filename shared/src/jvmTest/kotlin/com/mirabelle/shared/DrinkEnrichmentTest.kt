package com.mirabelle.shared

import com.mirabelle.shared.dto.*
import com.mirabelle.shared.repository.KtorDrinkRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.*
import io.ktor.http.content.TextContent
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class DrinkEnrichmentTest {
    @Test
    fun sanitizesSuggestionsWithoutUserOwnedFields() {
        val dto =
            Json { ignoreUnknownKeys = true }
                .decodeFromString<DrinkEnrichmentResponseDto>(
                    """{"name":"  Juniper Gin  ","category":"GIN","abv":999,"confidence":2,"notes":"  ","rating":5,"image":{"id":"other"},"warnings":[" uncertain ","uncertain"]}"""
                )
                .sanitized()
        assertEquals("Juniper Gin", dto.name)
        assertEquals("gin", dto.category)
        assertNull(dto.abv)
        assertNull(dto.confidence)
        assertNull(dto.notes)
        assertEquals(listOf("uncertain"), dto.warnings)
        val encoded = Json.encodeToString(DrinkEnrichmentResponseDto.serializer(), dto)
        assertFalse(encoded.contains("rating"))
        assertFalse(encoded.contains("image"))
        assertFalse(
            DrinkEnrichmentResponseDto(category = "nonsense", abv = Double.NaN)
                .sanitized()
                .hasSuggestions()
        )
        assertEquals(0.0, DrinkEnrichmentResponseDto(abv = 0.0).sanitized().abv)
    }

    @Test
    fun requiresIdentityAndBoundsInput() {
        assertFalse(DrinkEnrichmentRequestDto().isValid())
        assertTrue(DrinkEnrichmentRequestDto(producer = "Producer").isValid())
        assertFalse(DrinkEnrichmentRequestDto(name = "Gin", notes = "x".repeat(12000)).isValid())
    }

    @Test
    fun repositoryPostsCurrentFieldsAndLanguage() = runBlocking {
        val client =
            HttpClient(
                MockEngine { request ->
                    assertEquals("/api/drinks/enrich", request.url.encodedPath)
                    assertEquals(HttpMethod.Post, request.method)
                    val body =
                        Json.decodeFromString<DrinkEnrichmentRequestDto>(
                            (request.body as TextContent).text
                        )
                    assertEquals("fr", body.language)
                    assertEquals("Gin", body.name)
                    respond(
                        """{"origin":"France","abv":40.0}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            ) {
                install(HttpTimeout)
            }
        client.use {
            val dto =
                KtorDrinkRepository(it, "http://localhost")
                    .enrichDrink(DrinkEnrichmentRequestDto(name = "Gin", language = "fr"))
            assertEquals("France", dto.origin)
            assertEquals(40.0, dto.abv)
        }
    }
}
