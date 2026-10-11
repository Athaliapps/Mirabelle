package com.mirabelle.app.images

import com.mirabelle.shared.dto.ImageDto
import com.mirabelle.shared.dto.ImageRefDto
import com.mirabelle.shared.dto.ImageUploadDto

data class EditableImage(
    val existing: ImageDto? = null,
    val picked: PickedImage? = null,
    val candidate: com.mirabelle.shared.dto.RecipeImageCandidateDto? = null,
) {
    val label: String
        get() = picked?.fileName ?: existing?.url?.substringAfterLast('/') ?: ""

    fun ref(): ImageRefDto? =
        when {
            candidate != null -> ImageRefDto(uploadKey = candidate.id)
            picked != null -> ImageRefDto(uploadKey = picked.uploadKey)
            existing != null -> ImageRefDto(imageId = existing.id)
            else -> null
        }

    fun upload(): ImageUploadDto? =
        candidate?.let {
            ImageUploadDto(
                uploadKey = it.id,
                fileName = "cover",
                contentType = "image/webp",
                candidateId = it.id,
            )
        }
            ?: picked?.let {
                ImageUploadDto(
                    uploadKey = it.uploadKey,
                    fileName = it.fileName,
                    contentType = it.contentType,
                    bytes = it.bytes,
                    sourceUrl = it.sourceUrl,
                )
            }
}
