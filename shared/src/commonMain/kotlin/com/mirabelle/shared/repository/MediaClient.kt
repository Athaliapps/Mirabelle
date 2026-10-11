package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.ImageRefDto
import com.mirabelle.shared.dto.ImageUploadDto
import com.mirabelle.shared.dto.ImageUrlImportRequestDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType

internal class MediaClient(private val httpClient: HttpClient, private val baseUrl: String) {
    suspend fun uploadImages(images: List<ImageUploadDto>): Map<String, String> =
        images.associate { image -> image.uploadKey to uploadImage(image).id }

    fun resolveRef(ref: ImageRefDto?, uploadedImageIds: Map<String, String>): ImageRefDto? =
        when {
            ref == null -> null
            ref.imageId != null -> ref
            ref.uploadKey != null ->
                ImageRefDto(
                    imageId =
                        uploadedImageIds[ref.uploadKey]
                            ?: throw IllegalArgumentException(
                                "Missing uploaded image: ${ref.uploadKey}"
                            )
                )
            else -> null
        }

    suspend fun resolveSingleRef(ref: ImageRefDto?, images: List<ImageUploadDto>): ImageRefDto? {
        if (ref?.uploadKey == null) return ref
        return resolveRef(ref, uploadImages(images))
    }

    suspend fun uploadImage(image: ImageUploadDto): ImageDto =
        if (image.candidateId != null) {
            httpClient
                .post("$baseUrl/api/recipe-images/import-cover") {
                    contentType(ContentType.Application.Json)
                    setBody(com.mirabelle.shared.dto.ApplyRecipeImageDto(image.candidateId))
                }
                .body()
        } else if (image.sourceUrl != null) {
            httpClient
                .post("$baseUrl/api/images/from-url") {
                    contentType(ContentType.Application.Json)
                    setBody(ImageUrlImportRequestDto(image.sourceUrl))
                }
                .body()
        } else {
            httpClient.post("$baseUrl/api/images") { setBody(imageUploadPayload(image)) }.body()
        }

    private fun imageUploadPayload(image: ImageUploadDto) =
        MultiPartFormDataContent(
            formData {
                append(
                    key = "file",
                    value = image.bytes ?: ByteArray(0),
                    headers =
                        Headers.build {
                            append(HttpHeaders.ContentType, image.contentType)
                            append(HttpHeaders.ContentDisposition, "filename=\"${image.fileName}\"")
                        },
                )
            }
        )
}
