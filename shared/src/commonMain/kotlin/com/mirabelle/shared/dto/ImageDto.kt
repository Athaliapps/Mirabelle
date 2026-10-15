package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable data class ImageDto(val id: String, val url: String)

@Serializable
data class ImageRefDto(val imageId: String? = null, @Transient val uploadKey: String? = null)

data class ImageUploadDto(
    val uploadKey: String,
    val fileName: String,
    val contentType: String,
    val bytes: ByteArray? = null,
    val sourceUrl: String? = null,
    val candidateId: String? = null,
)

@Serializable data class ImageUrlImportRequestDto(val url: String)
