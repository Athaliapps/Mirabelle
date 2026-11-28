package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import io.ktor.http.content.TextContent
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.*
import io.ktor.server.testing.testApplication
import java.util.Base64
import kotlin.test.*
import kotlinx.serialization.json.*

class RecipePhotoRecognitionRoutesTest {
    @Test
    fun sendsAllRecipePagesInOneRequestInOrder() = testApplication {
        var calls = 0
        val sent = mutableListOf<String>()
        val provider =
            HttpClient(
                MockEngine { request ->
                    calls++
                    val body =
                        Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                    val parts =
                        body
                            .getValue("messages")
                            .jsonArray
                            .last()
                            .jsonObject
                            .getValue("content")
                            .jsonArray
                    sent.clear()
                    sent.addAll(
                        parts
                            .filter { it.jsonObject["type"]?.jsonPrimitive?.content == "image_url" }
                            .map {
                                it.jsonObject
                                    .getValue("image_url")
                                    .jsonObject
                                    .getValue("url")
                                    .jsonPrimitive
                                    .content
                            }
                    )
                    respond(
                        """{"choices":[{"message":{"content":"{}"}}]}""",
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            )
        application {
            install(ContentNegotiation) { json() }
            routing {
                route("/api/recipes") {
                    recipePhotoRecognitionRoute(WineAiEnrichmentService(provider, apiKey = "test"))
                }
            }
        }
        for (count in listOf(1, 2, 6)) {
            val photos =
                List(count) { byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10, it.toByte()) }
            val before = calls
            val response =
                client.post("/api/recipes/recognize-photo") {
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append("language", "fr")
                                photos.forEach { bytes ->
                                    append(
                                        "file",
                                        bytes,
                                        Headers.build {
                                            append(HttpHeaders.ContentType, "image/png")
                                            append(
                                                HttpHeaders.ContentDisposition,
                                                "filename=\"page.png\"",
                                            )
                                        },
                                    )
                                }
                            }
                        )
                    )
                }
            assertEquals(HttpStatusCode.OK, response.status, "photo count $count")
            assertEquals(before + 1, calls)
            assertEquals(
                photos.map { "data:image/png;base64," + Base64.getEncoder().encodeToString(it) },
                sent,
            )
        }
        provider.close()
    }

    @Test
    fun countAndByteLimitsRejectTheWholeRequestBeforeTheProvider() = testApplication {
        var calls = 0
        val provider =
            HttpClient(
                MockEngine {
                    calls++
                    error("must not call provider")
                }
            )
        application {
            install(ContentNegotiation) { json() }
            routing {
                route("/api/recipes") {
                    recipePhotoRecognitionRoute(WineAiEnrichmentService(provider, apiKey = "test"))
                }
            }
        }
        for (sizes in
            listOf(
                emptyList(),
                List(7) { 8 },
                listOf(12_582_913),
                listOf(12_582_912, 12_582_912, 8),
            )) {
            val response =
                client.post("/api/recipes/recognize-photo") {
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                sizes.forEach { size ->
                                    val bytes = ByteArray(size)
                                    byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10)
                                        .copyInto(bytes)
                                    append(
                                        "file",
                                        bytes,
                                        Headers.build {
                                            append(HttpHeaders.ContentType, "image/png")
                                            append(
                                                HttpHeaders.ContentDisposition,
                                                "filename=\"page.png\"",
                                            )
                                        },
                                    )
                                }
                            }
                        )
                    )
                }
            assertEquals(HttpStatusCode.BadRequest, response.status, "sizes: $sizes")
        }
        assertEquals(0, calls)
        provider.close()
    }

    @Test
    fun missingMultipleAndInvalidFilesDoNotReachProvider() = testApplication {
        var calls = 0
        val provider =
            HttpClient(
                MockEngine {
                    calls++
                    error("must not call provider")
                }
            )
        application {
            install(ContentNegotiation) { json() }
            routing {
                route("/api/recipes") {
                    recipePhotoRecognitionRoute(WineAiEnrichmentService(provider, apiKey = "test"))
                }
            }
        }
        for (count in listOf(0, 1, 2)) {
            val response =
                client.post("/api/recipes/recognize-photo") {
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append("language", "en")
                                repeat(count) {
                                    append(
                                        "file",
                                        "invalid".encodeToByteArray(),
                                        Headers.build {
                                            append(HttpHeaders.ContentType, "image/png")
                                            append(
                                                HttpHeaders.ContentDisposition,
                                                "filename=\"bottle.png\"",
                                            )
                                        },
                                    )
                                }
                            }
                        )
                    )
                }
            assertEquals(HttpStatusCode.BadRequest, response.status)
        }
        assertEquals(0, calls)
        provider.close()
    }
}
