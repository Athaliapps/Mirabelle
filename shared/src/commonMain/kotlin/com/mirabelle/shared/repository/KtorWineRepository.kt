package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.DeleteConflictDto
import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.WineDto
import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import com.mirabelle.shared.dto.WineEnrichmentResponseDto
import com.mirabelle.shared.dto.WineMutationDto
import com.mirabelle.shared.dto.WinePhotoRecognitionResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.timeout
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class KtorWineRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    WineRepository {
    private val media = MediaClient(httpClient, baseUrl)
    private val json = Json {
        prettyPrint = true
        isLenient = true
        ignoreUnknownKeys = true
    }

    override suspend fun getWines(sort: String?): List<WineDto> {
        val response = httpClient.get("$baseUrl/api/wines") { sort?.let { parameter("sort", it) } }
        val bytes: ByteArray = response.body()
        val text = bytes.decodeToString()
        return json.decodeFromString(text)
    }

    override suspend fun getWine(id: String): WineDto {
        val response = httpClient.get("$baseUrl/api/wines/$id")
        val bytes: ByteArray = response.body()
        val text = bytes.decodeToString()
        return json.decodeFromString(text)
    }

    override suspend fun createWine(wine: WineMutationDto, images: List<ImageUploadDto>): WineDto {
        val resolved = wine.withUploadedImage(images)
        val response =
            httpClient.post("$baseUrl/api/wines") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(resolved))
            }
        val bytes: ByteArray = response.body()
        val text = bytes.decodeToString()
        return json.decodeFromString(text)
    }

    override suspend fun updateWine(
        id: String,
        wine: WineMutationDto,
        images: List<ImageUploadDto>,
    ): WineDto {
        val resolved = wine.withUploadedImage(images)
        val response =
            httpClient.put("$baseUrl/api/wines/$id") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(resolved))
            }
        val bytes: ByteArray = response.body()
        val text = bytes.decodeToString()
        return json.decodeFromString(text)
    }

    override suspend fun deleteWine(id: String) {
        try {
            httpClient.delete("$baseUrl/api/wines/$id")
        } catch (e: ResponseException) {
            if (e.response.status == HttpStatusCode.Conflict) {
                val conflict = json.decodeFromString<DeleteConflictDto>(e.response.bodyAsText())
                throw WineInUseException(conflict.dinnerNames)
            }
            throw e
        }
    }

    override suspend fun enrichWine(request: WineEnrichmentRequestDto): WineEnrichmentResponseDto {
        try {
            val response =
                httpClient.post("$baseUrl/api/wines/enrich") {
                    timeout {
                        requestTimeoutMillis = WINE_ENRICHMENT_TIMEOUT_MS
                        socketTimeoutMillis = WINE_ENRICHMENT_TIMEOUT_MS
                    }
                    contentType(ContentType.Application.Json)
                    setBody(json.encodeToString(request))
                }
            val bytes: ByteArray = response.body()
            val text = bytes.decodeToString()
            return json.decodeFromString(text)
        } catch (e: ResponseException) {
            throw WineEnrichmentException(readErrorMessage(e))
        }
    }

    override suspend fun recognizeWinePhoto(
        image: ImageUploadDto,
        language: String,
    ): WinePhotoRecognitionResponseDto {
        if (image.bytes == null) {
            throw IllegalArgumentException("Wine photo recognition requires image bytes.")
        }

        try {
            val response =
                httpClient.post("$baseUrl/api/wines/recognize-photo") {
                    timeout {
                        requestTimeoutMillis = WINE_ENRICHMENT_TIMEOUT_MS
                        socketTimeoutMillis = WINE_ENRICHMENT_TIMEOUT_MS
                    }
                    setBody(
                        MultiPartFormDataContent(
                            formData {
                                append("language", language)
                                append(
                                    key = "file",
                                    value = image.bytes,
                                    headers =
                                        Headers.build {
                                            append(HttpHeaders.ContentType, image.contentType)
                                            append(
                                                HttpHeaders.ContentDisposition,
                                                "filename=\"${image.fileName}\"",
                                            )
                                        },
                                )
                            }
                        )
                    )
                }
            val bytes: ByteArray = response.body()
            val text = bytes.decodeToString()
            return json.decodeFromString(text)
        } catch (e: ResponseException) {
            throw WinePhotoRecognitionException(readErrorMessage(e))
        }
    }

    private suspend fun readErrorMessage(e: ResponseException): String {
        val body = e.response.bodyAsText()
        return runCatching { json.decodeFromString<Map<String, String>>(body)["error"] }
            .getOrNull()
            ?.takeIf { it.isNotBlank() } ?: body.ifBlank { e.message.orEmpty() }
    }

    private suspend fun WineMutationDto.withUploadedImage(
        images: List<ImageUploadDto>
    ): WineMutationDto {
        if (images.isEmpty() || image?.uploadKey == null) return this
        return copy(image = media.resolveSingleRef(image, images))
    }
}

/**
 * Defines all data operations for wines.
 *
 * Same pattern as RecipeRepository:
 * - Interface lives in :shared (defines WHAT)
 * - Implementation also in :shared (defines HOW — via Ktor Client)
 * - ViewModels depend on this interface, never on the implementation
 */
interface WineRepository {
    /** @param sort One of "region", "type", "vintage", "rating". Null = server default. */
    suspend fun getWines(sort: String? = null): List<WineDto>

    suspend fun getWine(id: String): WineDto

    suspend fun createWine(wine: WineMutationDto, images: List<ImageUploadDto>): WineDto

    suspend fun updateWine(id: String, wine: WineMutationDto, images: List<ImageUploadDto>): WineDto

    suspend fun deleteWine(id: String)

    suspend fun enrichWine(request: WineEnrichmentRequestDto): WineEnrichmentResponseDto

    suspend fun recognizeWinePhoto(
        image: ImageUploadDto,
        language: String,
    ): WinePhotoRecognitionResponseDto
}

class WineEnrichmentException(message: String) : Exception(message)

class WinePhotoRecognitionException(message: String) : Exception(message)

private const val WINE_ENRICHMENT_TIMEOUT_MS = 210_000L
