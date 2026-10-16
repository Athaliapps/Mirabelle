package com.mirabelle.server.ai

import com.mirabelle.server.images.UploadedImagePart
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import io.ktor.http.content.TextContent
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

class DrinkPhotoRecognitionTest {
    private val png = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 0)

    private fun completion(content: String) =
        buildJsonObject {
                putJsonArray("choices") {
                    add(buildJsonObject { putJsonObject("message") { put("content", content) } })
                }
            }
            .toString()

    @Test
    fun sendsSingleLocalizedImageAndDrinkSchema() = runBlocking {
        var calls = 0
        val client =
            HttpClient(
                MockEngine { request ->
                    calls++
                    val body =
                        Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                    val messages = body.getValue("messages").jsonArray
                    val prompt =
                        messages.first().jsonObject.getValue("content").jsonPrimitive.content
                    assertTrue(prompt.contains("French", true) || prompt.contains("français", true))
                    assertTrue(prompt.contains("ABV"))
                    val parts = messages.last().jsonObject.getValue("content").jsonArray
                    assertEquals(
                        1,
                        parts.count { it.jsonObject["type"]?.jsonPrimitive?.content == "image_url" },
                    )
                    assertTrue(
                        parts
                            .last()
                            .jsonObject
                            .getValue("image_url")
                            .jsonObject
                            .getValue("url")
                            .jsonPrimitive
                            .content
                            .startsWith("data:image/png;base64,")
                    )
                    val schema =
                        body
                            .getValue("response_format")
                            .jsonObject
                            .getValue("json_schema")
                            .jsonObject
                    assertEquals(
                        "mirabelle_drink_photo_recognition",
                        schema.getValue("name").jsonPrimitive.content,
                    )
                    assertFalse(schema.toString().contains("rating"))
                    respond(
                        completion(
                            """{"candidates":[{"name":" Gin ","category":"GIN","abv":40,"confidence":0.95}],"warnings":[]}"""
                        ),
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            )
        client.use {
            val service =
                WineAiEnrichmentService(
                    it,
                    endpoint = "https://api.openai.com/v1/chat/completions",
                    apiKey = "test",
                    model = "test",
                )
            val result =
                service.recognizeDrinkPhoto(
                    UploadedImagePart("file", "bottle.png", "image/gif", png),
                    "fr",
                )
            assertEquals("Gin", result.candidates.single().name)
            assertEquals("gin", result.candidates.single().category)
            assertEquals(1, calls)
        }
    }

    @Test
    fun malformedAndOversizedImagesNeverCallProvider() = runBlocking {
        val client = HttpClient(MockEngine { error("must not call provider") })
        client.use {
            val service = WineAiEnrichmentService(it, apiKey = "test")
            for (bytes in
                listOf(byteArrayOf(), "not an image".encodeToByteArray(), ByteArray(12_582_913))) {
                assertFailsWith<IllegalArgumentException> {
                    service.recognizeDrinkPhoto(
                        UploadedImagePart("file", "bad.png", "image/png", bytes),
                        "en",
                    )
                }
            }
        }
    }

    @Test
    fun unreadableLabelReturnsManualFallbackAndInvalidJsonFailsCleanly() = runBlocking {
        for (content in listOf("{}", "not json")) {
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
                val service = WineAiEnrichmentService(it, apiKey = "test")
                val upload = UploadedImagePart("file", "bottle.png", "image/png", png)
                if (content == "{}")
                    assertTrue(service.recognizeDrinkPhoto(upload, "en").candidates.isEmpty())
                else
                    assertFailsWith<WineEnrichmentServiceException> {
                        service.recognizeDrinkPhoto(upload, "en")
                    }
            }
        }
    }
}
