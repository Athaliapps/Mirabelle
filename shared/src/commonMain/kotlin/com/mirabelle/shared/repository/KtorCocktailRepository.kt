package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.CocktailDto
import com.mirabelle.shared.dto.CocktailImportRequestDto
import com.mirabelle.shared.dto.CocktailImportResultDto
import com.mirabelle.shared.dto.CocktailMutationDto
import com.mirabelle.shared.dto.ImageUploadDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType

class KtorCocktailRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    CocktailRepository {
    private val media = MediaClient(httpClient, baseUrl)

    override suspend fun getCocktails(query: String?, sort: String?): List<CocktailDto> =
        httpClient
            .get("$baseUrl/api/cocktails") {
                query?.let { parameter("q", it) }
                sort?.let { parameter("sort", it) }
            }
            .body()

    override suspend fun getCocktail(id: String): CocktailDto =
        httpClient.get("$baseUrl/api/cocktails/$id").body()

    override suspend fun importCocktail(url: String): CocktailImportResultDto =
        httpClient
            .post("$baseUrl/api/cocktails/import") {
                contentType(ContentType.Application.Json)
                setBody(CocktailImportRequestDto(url))
            }
            .body()

    override suspend fun createCocktail(
        cocktail: CocktailMutationDto,
        images: List<ImageUploadDto>,
    ): CocktailDto {
        val resolved = cocktail.withUploadedImage(images)
        return httpClient
            .post("$baseUrl/api/cocktails") {
                contentType(ContentType.Application.Json)
                setBody(resolved)
            }
            .body()
    }

    override suspend fun updateCocktail(
        id: String,
        cocktail: CocktailMutationDto,
        images: List<ImageUploadDto>,
    ): CocktailDto {
        val resolved = cocktail.withUploadedImage(images)
        return httpClient
            .put("$baseUrl/api/cocktails/$id") {
                contentType(ContentType.Application.Json)
                setBody(resolved)
            }
            .body()
    }

    override suspend fun deleteCocktail(id: String) {
        try {
            httpClient.delete("$baseUrl/api/cocktails/$id")
        } catch (e: ResponseException) {
            throw e
        }
    }

    private suspend fun CocktailMutationDto.withUploadedImage(
        images: List<ImageUploadDto>
    ): CocktailMutationDto {
        if (images.isEmpty() || image?.uploadKey == null) return this
        return copy(image = media.resolveSingleRef(image, images))
    }
}

interface CocktailRepository {
    suspend fun getCocktails(query: String? = null, sort: String? = null): List<CocktailDto>

    suspend fun getCocktail(id: String): CocktailDto

    suspend fun importCocktail(url: String): CocktailImportResultDto

    suspend fun createCocktail(
        cocktail: CocktailMutationDto,
        images: List<ImageUploadDto>,
    ): CocktailDto

    suspend fun updateCocktail(
        id: String,
        cocktail: CocktailMutationDto,
        images: List<ImageUploadDto>,
    ): CocktailDto

    suspend fun deleteCocktail(id: String)
}
