package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.DeleteConflictDto
import com.mirabelle.shared.dto.DrinkDto
import com.mirabelle.shared.dto.DrinkEnrichmentRequestDto
import com.mirabelle.shared.dto.DrinkEnrichmentResponseDto
import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.dto.DrinkPhotoRecognitionResponseDto
import com.mirabelle.shared.dto.ImageUploadDto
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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class KtorDrinkRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    DrinkRepository {
    private val media = MediaClient(httpClient, baseUrl)
    private val json = Json {
        prettyPrint = true
        isLenient = true
        ignoreUnknownKeys = true
    }

    override suspend fun recognizeDrinkPhoto(
        image: ImageUploadDto,
        language: String,
    ): DrinkPhotoRecognitionResponseDto {
        if (image.bytes == null) {
            throw IllegalArgumentException("Drink photo recognition requires image bytes.")
        }

        try {
            val response =
                httpClient.post("$baseUrl/api/drinks/recognize-photo") {
                    timeout {
                        requestTimeoutMillis = 210_000
                        socketTimeoutMillis = 210_000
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
            throw e
        }
    }

    override suspend fun enrichDrink(
        request: DrinkEnrichmentRequestDto
    ): DrinkEnrichmentResponseDto {
        val response =
            httpClient.post("$baseUrl/api/drinks/enrich") {
                timeout {
                    requestTimeoutMillis = 210_000
                    socketTimeoutMillis = 210_000
                }
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(request))
            }
        val bytes: ByteArray = response.body()
        return json.decodeFromString<DrinkEnrichmentResponseDto>(bytes.decodeToString()).sanitized()
    }

    override suspend fun getDrinks(sort: String?): List<DrinkDto> {
        val response = httpClient.get("$baseUrl/api/drinks") { sort?.let { parameter("sort", it) } }
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }

    override suspend fun getDrink(id: String): DrinkDto {
        val response = httpClient.get("$baseUrl/api/drinks/$id")
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }

    override suspend fun createDrink(
        drink: DrinkMutationDto,
        images: List<ImageUploadDto>,
    ): DrinkDto {
        val resolved = drink.withUploadedImage(images)
        val response =
            httpClient.post("$baseUrl/api/drinks") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(resolved))
            }
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }

    override suspend fun updateDrink(
        id: String,
        drink: DrinkMutationDto,
        images: List<ImageUploadDto>,
    ): DrinkDto {
        val resolved = drink.withUploadedImage(images)
        val response =
            httpClient.put("$baseUrl/api/drinks/$id") {
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(resolved))
            }
        val bytes: ByteArray = response.body()
        return json.decodeFromString(bytes.decodeToString())
    }

    override suspend fun deleteDrink(id: String) {
        try {
            httpClient.delete("$baseUrl/api/drinks/$id")
        } catch (e: ResponseException) {
            if (e.response.status == HttpStatusCode.Conflict) {
                val conflict = json.decodeFromString<DeleteConflictDto>(e.response.bodyAsText())
                throw DrinkInUseException(conflict.dinnerNames)
            }
            throw e
        }
    }

    private suspend fun DrinkMutationDto.withUploadedImage(
        images: List<ImageUploadDto>
    ): DrinkMutationDto {
        if (images.isEmpty() || image?.uploadKey == null) return this
        return copy(image = media.resolveSingleRef(image, images))
    }
}

interface DrinkRepository {
    suspend fun recognizeDrinkPhoto(
        image: ImageUploadDto,
        language: String,
    ): DrinkPhotoRecognitionResponseDto

    suspend fun enrichDrink(request: DrinkEnrichmentRequestDto): DrinkEnrichmentResponseDto

    suspend fun getDrinks(sort: String? = null): List<DrinkDto>

    suspend fun getDrink(id: String): DrinkDto

    suspend fun createDrink(drink: DrinkMutationDto, images: List<ImageUploadDto>): DrinkDto

    suspend fun updateDrink(
        id: String,
        drink: DrinkMutationDto,
        images: List<ImageUploadDto>,
    ): DrinkDto

    suspend fun deleteDrink(id: String)
}
