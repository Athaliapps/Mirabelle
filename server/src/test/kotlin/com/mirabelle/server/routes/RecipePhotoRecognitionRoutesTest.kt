package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.*
import io.ktor.server.testing.testApplication
import kotlin.test.*

class RecipePhotoRecognitionRoutesTest {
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
