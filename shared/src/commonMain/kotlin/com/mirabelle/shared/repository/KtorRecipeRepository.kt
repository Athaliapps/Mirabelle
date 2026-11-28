package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.DeleteConflictDto
import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.IngredientDto
import com.mirabelle.shared.dto.IngredientMergeRequestDto
import com.mirabelle.shared.dto.IngredientUpdateRequestDto
import com.mirabelle.shared.dto.MeasurementTokenDto
import com.mirabelle.shared.dto.MeasurementTokenRequestDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.RecipeImportRequestDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.dto.RecipePhotoRecognitionResponseDto
import com.mirabelle.shared.dto.RecipeStepMutationDto
import com.mirabelle.shared.dto.RecipeWinePairingRequestDto
import com.mirabelle.shared.dto.recipePhotoValidationError
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.delete
import io.ktor.client.request.forms.*
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.json.Json

class KtorRecipeRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    RecipeRepository {
    private val media = MediaClient(httpClient, baseUrl)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun getRecipes(query: String?): List<RecipeDto> {
        return httpClient.get("$baseUrl/api/recipes") { query?.let { parameter("q", it) } }.body()
    }

    override suspend fun getRecipeById(id: String): RecipeDto {
        return httpClient.get("$baseUrl/api/recipes/$id").body()
    }

    override suspend fun recognizeRecipePhoto(
        images: List<ImageUploadDto>,
        language: String,
    ): RecipePhotoRecognitionResponseDto {
        require(recipePhotoValidationError(images.map { it.bytes }) == null) {
            "Invalid recipe photo selection"
        }
        return httpClient
            .post("$baseUrl/api/recipes/recognize-photo") {
                timeout {
                    requestTimeoutMillis = 210_000
                    socketTimeoutMillis = 210_000
                }
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append("language", language)
                            images.forEach { image ->
                                append(
                                    "file",
                                    requireNotNull(image.bytes),
                                    Headers.build {
                                        append(HttpHeaders.ContentType, image.contentType)
                                        append(
                                            HttpHeaders.ContentDisposition,
                                            "filename=\"recipe-photo\"",
                                        )
                                    },
                                )
                            }
                        }
                    )
                )
            }
            .body()
    }

    override suspend fun importRecipe(url: String): RecipeMutationDto {
        return httpClient
            .post("$baseUrl/api/recipes/import") {
                contentType(ContentType.Application.Json)
                setBody(RecipeImportRequestDto(url))
            }
            .body()
    }

    override suspend fun searchIngredients(query: String?): List<IngredientDto> {
        return httpClient
            .get("$baseUrl/api/ingredients") { query?.let { parameter("q", it) } }
            .body()
    }

    override suspend fun getMeasurementTokens(): List<MeasurementTokenDto> {
        return httpClient.get("$baseUrl/api/recipe-import/measurement-tokens").body()
    }

    override suspend fun addMeasurementToken(token: String): MeasurementTokenDto {
        return httpClient
            .post("$baseUrl/api/recipe-import/measurement-tokens") {
                contentType(ContentType.Application.Json)
                setBody(MeasurementTokenRequestDto(token))
            }
            .body()
    }

    override suspend fun deleteMeasurementToken(token: String) {
        httpClient.delete("$baseUrl/api/recipe-import/measurement-tokens/$token")
    }

    override suspend fun mergeIngredients(sourceId: String, targetId: String): IngredientDto {
        return httpClient
            .post("$baseUrl/api/ingredients/merge") {
                contentType(ContentType.Application.Json)
                setBody(IngredientMergeRequestDto(sourceId = sourceId, targetId = targetId))
            }
            .body()
    }

    override suspend fun updateIngredientName(id: String, name: String): IngredientDto {
        return httpClient
            .put("$baseUrl/api/ingredients/$id") {
                contentType(ContentType.Application.Json)
                setBody(IngredientUpdateRequestDto(name = name))
            }
            .body()
    }

    override suspend fun createRecipe(
        recipe: RecipeMutationDto,
        images: List<ImageUploadDto>,
    ): RecipeDto {
        val resolved = recipe.withUploadedImages(images)
        return httpClient
            .post("$baseUrl/api/recipes") {
                contentType(ContentType.Application.Json)
                setBody(resolved)
            }
            .body()
    }

    override suspend fun updateRecipe(
        id: String,
        recipe: RecipeMutationDto,
        images: List<ImageUploadDto>,
    ): RecipeDto {
        val resolved = recipe.withUploadedImages(images)
        return httpClient
            .put("$baseUrl/api/recipes/$id") {
                contentType(ContentType.Application.Json)
                setBody(resolved)
            }
            .body()
    }

    override suspend fun deleteRecipe(id: String) {
        try {
            httpClient.delete("$baseUrl/api/recipes/$id")
        } catch (e: ResponseException) {
            if (e.response.status == HttpStatusCode.Conflict) {
                val conflict = json.decodeFromString<DeleteConflictDto>(e.response.bodyAsText())
                throw RecipeInUseException(conflict.dinnerNames)
            }
            throw e
        }
    }

    override suspend fun enrichWinePairingNotes(id: String, language: String): String {
        val response =
            httpClient
                .post("$baseUrl/api/recipes/$id/wine-pairing-notes/enrich") {
                    contentType(ContentType.Application.Json)
                    setBody(RecipeWinePairingRequestDto(language))
                }
                .body<com.mirabelle.shared.dto.RecipeWinePairingNotesDto>()
        return response.notes
    }

    private suspend fun RecipeMutationDto.withUploadedImages(
        images: List<ImageUploadDto>
    ): RecipeMutationDto {
        if (images.isEmpty()) return this
        val uploaded = media.uploadImages(images)
        return copy(
            image = media.resolveRef(image, uploaded),
            steps =
                steps.map { step ->
                    RecipeStepMutationDto(
                        text = step.text,
                        images = step.images.mapNotNull { media.resolveRef(it, uploaded) },
                    )
                },
        )
    }
}

interface RecipeRepository {
    suspend fun getRecipes(query: String? = null): List<RecipeDto>

    suspend fun getRecipeById(id: String): RecipeDto

    suspend fun recognizeRecipePhoto(
        image: ImageUploadDto,
        language: String,
    ): RecipePhotoRecognitionResponseDto = recognizeRecipePhoto(listOf(image), language)

    suspend fun recognizeRecipePhoto(
        images: List<ImageUploadDto>,
        language: String,
    ): RecipePhotoRecognitionResponseDto

    suspend fun importRecipe(url: String): RecipeMutationDto

    suspend fun searchIngredients(query: String? = null): List<IngredientDto>

    suspend fun getMeasurementTokens(): List<MeasurementTokenDto>

    suspend fun addMeasurementToken(token: String): MeasurementTokenDto

    suspend fun deleteMeasurementToken(token: String)

    suspend fun mergeIngredients(sourceId: String, targetId: String): IngredientDto

    suspend fun updateIngredientName(id: String, name: String): IngredientDto

    suspend fun createRecipe(recipe: RecipeMutationDto, images: List<ImageUploadDto>): RecipeDto

    suspend fun updateRecipe(
        id: String,
        recipe: RecipeMutationDto,
        images: List<ImageUploadDto>,
    ): RecipeDto

    suspend fun deleteRecipe(id: String)

    suspend fun enrichWinePairingNotes(id: String, language: String): String
}
