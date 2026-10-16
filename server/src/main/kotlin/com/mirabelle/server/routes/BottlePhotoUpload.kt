package com.mirabelle.server.routes

import com.mirabelle.server.images.UploadedImagePart
import io.ktor.http.content.PartData
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveMultipart

internal data class BottlePhotoRecognitionUpload(val image: UploadedImagePart, val language: String)

internal suspend fun ApplicationCall.receiveBottlePhotoRecognitionUpload():
    BottlePhotoRecognitionUpload {
    val maxBytes = System.getenv("MIRABELLE_MAX_IMAGE_BYTES")?.toLongOrNull() ?: 12_582_912L
    val multipart = receiveMultipart()
    var upload: UploadedImagePart? = null
    var language = "en"

    while (true) {
        val part = multipart.readPart() ?: break
        try {
            when (part) {
                is PartData.FileItem -> {
                    if (upload != null)
                        throw IllegalArgumentException("Only one image file is allowed")
                    val bytes =
                        part.readBytesWithLimit(
                            maxBytes = maxBytes,
                            tempPrefix = "mirabelle-wine-photo-",
                            tempSuffix = ".img",
                            tooLargeMessage = "Image file is too large",
                        )
                    upload =
                        UploadedImagePart(
                            uploadKey = part.name ?: "file",
                            fileName = part.originalFileName ?: "wine-photo",
                            contentType = part.contentType?.toString().orEmpty(),
                            bytes = bytes,
                        )
                }
                is PartData.FormItem -> {
                    if (part.name == "language") {
                        language = part.value.trim().ifBlank { "en" }
                    }
                }
                else -> Unit
            }
        } finally {
            part.release()
        }
    }

    return BottlePhotoRecognitionUpload(
        image = upload ?: throw IllegalArgumentException("Missing image file"),
        language = language,
    )
}
