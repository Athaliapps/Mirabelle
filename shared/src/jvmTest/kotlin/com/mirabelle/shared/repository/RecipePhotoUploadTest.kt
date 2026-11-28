package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class RecipePhotoUploadTest {
    @Test
    fun sendsRepeatedFilesInOrderAndKeepsTheSingleImageWrapper() = runBlocking {
        var calls = 0
        val http =
            HttpClient(
                MockEngine { request ->
                    val body = request.body.toByteArray().decodeToString()
                    assertEquals("/api/recipes/recognize-photo", request.url.encodedPath)
                    assertTrue(body.contains("fr"))
                    assertEquals(
                        if (calls == 0) 2 else 1,
                        Regex("name=\"file\"").findAll(body).count(),
                    )
                    assertTrue(body.contains("first-page"))
                    if (calls == 0)
                        assertTrue(body.indexOf("first-page") < body.indexOf("second-page"))
                    calls++
                    respond("{}", headers = headersOf(HttpHeaders.ContentType, "application/json"))
                }
            ) {
                install(ContentNegotiation) { json() }
            }
        val repository = KtorRecipeRepository(http, "https://example.test")
        fun photo(label: String) =
            ImageUploadDto(
                label,
                "page.png",
                "image/png",
                byteArrayOf(137.toByte(), 80, 78, 71, 13, 10, 26, 10) + label.encodeToByteArray(),
            )
        repository.recognizeRecipePhoto(listOf(photo("first-page"), photo("second-page")), "fr")
        repository.recognizeRecipePhoto(photo("first-page"), "fr")
        assertEquals(2, calls)
        assertFailsWith<IllegalArgumentException> {
            repository.recognizeRecipePhoto(emptyList(), "fr")
        }
        assertEquals(2, calls)
        http.close()
    }
}
