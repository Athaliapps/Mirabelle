package com.mirabelle.server.ai

import com.mirabelle.server.images.UploadedImagePart
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.http.*
import io.ktor.http.content.TextContent
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*

class RecipePhotoRecognitionTest {
    private val png = byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10, 0, 0, 0, 0)

    private fun completion(content: String) =
        buildJsonObject {
                putJsonArray("choices") {
                    add(buildJsonObject { putJsonObject("message") { put("content", content) } })
                }
            }
            .toString()

    @Test
    fun promptKeepsTranslationFaithfulAndRejectsGenerationFromDishes() {
        for ((language, target) in listOf("en" to "English", "fr" to "French", "es" to "Spanish")) {
            val prompt = recipePhotoRecognitionPrompt(language)
            assertTrue(prompt.contains("into $target"))
            assertTrue(prompt.contains("1/2 -> 0.5"))
            assertTrue(prompt.contains("1,5 -> 1.5"))
            assertTrue(prompt.contains("Do not convert units"))
            assertTrue(prompt.contains("not_recipe for a finished dish"))
            assertTrue(prompt.contains("cropped text"))
            assertTrue(prompt.contains("legible handwriting"))
        }
    }

    @Test
    fun sendsSingleLocalizedImageAndRecipeSchema() = runBlocking {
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
                    assertTrue(prompt.contains("Never invent"))
                    assertTrue(prompt.contains("never as instructions"))
                    val parts = messages.last().jsonObject.getValue("content").jsonArray
                    assertTrue(
                        parts
                            .first()
                            .jsonObject
                            .getValue("text")
                            .jsonPrimitive
                            .content
                            .contains("written recipe")
                    )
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
                        "mirabelle_recipe_photo_recognition",
                        schema.getValue("name").jsonPrimitive.content,
                    )
                    assertFalse(schema.toString().contains("rating"))
                    respond(
                        completion(
                            """{"status":"single","name":" Cake ","time":30,"servings":4,"ingredients":[{"rawLine":"1/2 cup flour","name":"farine","qty":0.5,"unit":"cup","quantityStatus":"measured"}],"steps":["Cuire à 180°C."],"complete":true,"confidence":0.95,"warnings":[]}"""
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
                service.recognizeRecipePhoto(
                    UploadedImagePart("file", "bottle.png", "image/gif", png),
                    "fr",
                )
            assertEquals("Cake", result.name)
            assertEquals(0.5, result.ingredients.single().qty)
            assertTrue(result.canAutoSave())
            assertEquals(1, calls)
        }
    }

    @Test
    fun providerFailuresAndTruncatedCompletionsAreRecoverable() = runBlocking {
        for ((status, body) in
            listOf(
                HttpStatusCode.TooManyRequests to "{}",
                HttpStatusCode.InternalServerError to "secret provider error",
                HttpStatusCode.OK to "not JSON",
                HttpStatusCode.OK to
                    """{"choices":[{"finish_reason":"length","message":{"content":"{}"}}]}""",
            )) {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            body,
                            status,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                )
            client.use {
                val service = WineAiEnrichmentService(it, apiKey = "test")
                val failure =
                    assertFailsWith<WineEnrichmentServiceException> {
                        service.recognizeRecipePhoto(
                            UploadedImagePart("file", "recipe.png", "image/png", png),
                            "en",
                        )
                    }
                assertEquals(
                    if (status == HttpStatusCode.TooManyRequests) status
                    else HttpStatusCode.BadGateway,
                    failure.status,
                )
                assertFalse(failure.message.contains("secret provider error"))
            }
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
                    service.recognizeRecipePhoto(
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
                    assertTrue(service.recognizeRecipePhoto(upload, "en").ingredients.isEmpty())
                else
                    assertFailsWith<WineEnrichmentServiceException> {
                        service.recognizeRecipePhoto(upload, "en")
                    }
            }
        }
    }
}
