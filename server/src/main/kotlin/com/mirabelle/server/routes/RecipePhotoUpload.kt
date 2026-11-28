package com.mirabelle.server.routes

import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.shared.dto.*
import io.ktor.http.content.PartData
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveMultipart

internal data class RecipePhotoUpload(val images: List<UploadedImagePart>, val language: String)

internal suspend fun ApplicationCall.receiveRecipePhotoUpload(): RecipePhotoUpload {
    val maxImageBytes =
        System.getenv("MIRABELLE_MAX_IMAGE_BYTES")?.toLongOrNull() ?: MAX_RECIPE_PHOTO_BYTES
    val multipart = receiveMultipart()
    val images = mutableListOf<UploadedImagePart>()
    var totalBytes = 0L
    var language = "en"
    while (true) {
        val part = multipart.readPart() ?: break
        try {
            when (part) {
                is PartData.FileItem -> {
                    require(images.size < MAX_RECIPE_PHOTOS) { "Choose up to 6 photos" }
                    val remaining = MAX_RECIPE_PHOTOS_BYTES - totalBytes
                    val bytes =
                        part.readBytesWithLimit(
                            maxBytes = minOf(maxImageBytes, remaining),
                            tempPrefix = "mirabelle-recipe-photo-",
                            tempSuffix = ".img",
                            tooLargeMessage =
                                if (remaining < maxImageBytes) "Recipe photos exceed 24 MiB"
                                else "Image file is too large",
                        )
                    totalBytes += bytes.size
                    images.add(
                        UploadedImagePart(
                            part.name ?: "file",
                            part.originalFileName ?: "photo",
                            part.contentType?.toString().orEmpty(),
                            bytes,
                        )
                    )
                }
                is PartData.FormItem ->
                    if (part.name == "language") language = part.value.trim().ifBlank { "en" }
                else -> Unit
            }
        } finally {
            part.release()
        }
    }
    require(recipePhotoValidationError(images.map { it.bytes }, maxImageBytes) == null) {
        "Choose 1 to 6 valid JPEG, PNG or WebP photos"
    }
    return RecipePhotoUpload(images, language)
}
