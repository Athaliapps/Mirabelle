package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.expectSuccess
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import kotlinx.serialization.json.Json

class RecipeImageException(val code: String) : RuntimeException(code)

interface RecipeImageRepository {
    suspend fun status(): ImageSearchStatusDto

    suspend fun search(recipeId: String, input: ImageSearchRequestDto): RecipeImageSuggestionsDto

    suspend fun apply(
        recipeId: String,
        candidateId: String,
        expectedImageId: String? = null,
    ): RecipeDto
}

class KtorRecipeImageRepository(private val http: HttpClient, private val baseUrl: String) :
    RecipeImageRepository {
    override suspend fun status(): ImageSearchStatusDto =
        http.get("$baseUrl/api/recipe-images/status").body()

    override suspend fun search(
        recipeId: String,
        input: ImageSearchRequestDto,
    ): RecipeImageSuggestionsDto = request("/api/recipes/$recipeId/image-suggestions", input)

    override suspend fun apply(
        recipeId: String,
        candidateId: String,
        expectedImageId: String?,
    ): RecipeDto =
        request("/api/recipes/$recipeId/cover", ApplyRecipeImageDto(candidateId, expectedImageId))

    private suspend inline fun <reified T, reified B> request(path: String, body: B): T {
        val response =
            http.post("$baseUrl$path") {
                expectSuccess = false
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        if (response.status.value !in 200..299)
            throw RecipeImageException(
                runCatching {
                        Json.decodeFromString<ImageSearchErrorDto>(response.bodyAsText()).error
                    }
                    .getOrDefault("unavailable")
            )
        return response.body()
    }
}
