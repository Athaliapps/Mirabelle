package com.mirabelle.server.ai

import com.mirabelle.shared.dto.DrinkEnrichmentRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import io.ktor.http.content.TextContent
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

class DrinkAiEnrichmentTest {
    @Test
    fun sendsStructuredLocalizedRequestAndSanitizesResponse() = runBlocking {
        val client =
            HttpClient(
                MockEngine { request ->
                    val body =
                        Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                    val prompt =
                        body
                            .getValue("messages")
                            .jsonArray
                            .first()
                            .jsonObject
                            .getValue("content")
                            .jsonPrimitive
                            .content
                    assertTrue(
                        prompt.contains("French", ignoreCase = true) ||
                            prompt.contains("français", ignoreCase = true)
                    )
                    val schema =
                        body
                            .getValue("response_format")
                            .jsonObject
                            .getValue("json_schema")
                            .jsonObject
                            .getValue("schema")
                            .jsonObject
                    assertFalse(schema.getValue("properties").jsonObject.containsKey("rating"))
                    assertFalse(schema.getValue("properties").jsonObject.containsKey("image"))
                    respond(
                        completion(
                            """{"name":" Gin ","category":"gin","abv":40,"origin":"France"}"""
                        ),
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            )
        client.use {
            val result =
                WineAiEnrichmentService(
                        it,
                        endpoint = "https://api.openai.com/v1/chat/completions",
                        apiKey = "test-key",
                        model = "test",
                    )
                    .enrichDrink(DrinkEnrichmentRequestDto(name = "Gin", language = "fr"))
            assertEquals("Gin", result.name)
            assertEquals(40.0, result.abv)
        }
    }

    @Test
    fun rejectsInvalidOrEmptyProviderSuggestions() = runBlocking {
        for (content in listOf("not JSON", "{}", """{"category":"invalid","abv":101}""")) {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            completion(content),
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                )
            client.use {
                val error =
                    assertFailsWith<WineEnrichmentServiceException> {
                        WineAiEnrichmentService(it, apiKey = "test-key")
                            .enrichDrink(DrinkEnrichmentRequestDto(name = "Gin"))
                    }
                assertEquals(HttpStatusCode.BadGateway, error.status)
            }
        }
    }

    private fun completion(content: String): String =
        buildJsonObject {
                put(
                    "choices",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("message", buildJsonObject { put("content", content) })
                            }
                        )
                    },
                )
            }
            .toString()
}
