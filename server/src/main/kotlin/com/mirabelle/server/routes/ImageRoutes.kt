package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.ImageDao
import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.server.network.SafeUrlFetcher
import com.mirabelle.server.observability.OperationalEvents
import com.mirabelle.server.plugins.requestIdOrNull
import com.mirabelle.shared.dto.ImageUrlImportRequestDto
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.respond
import io.ktor.server.routing.Routing
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Routing.imageRoutes(imageDao: ImageDao) {
    route("/api/images") {
        post {
            val upload =
                try {
                    call.receiveImageUpload()
                } catch (e: IllegalArgumentException) {
                    OperationalEvents.record(
                        event = "image_upload",
                        outcome = "failure",
                        requestId = call.requestIdOrNull(),
                        status = HttpStatusCode.BadRequest.value,
                        detail = e.message,
                    )
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }

            val image =
                try {
                    imageDao.insert(upload)
                } catch (e: IllegalArgumentException) {
                    OperationalEvents.record(
                        event = "image_upload",
                        outcome = "failure",
                        requestId = call.requestIdOrNull(),
                        status = HttpStatusCode.BadRequest.value,
                        detail = e.message,
                    )
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            OperationalEvents.record(
                event = "image_upload",
                outcome = "success",
                requestId = call.requestIdOrNull(),
                status = HttpStatusCode.Created.value,
            )
            call.respond(HttpStatusCode.Created, image)
        }

        post("from-url") {
            val request =
                try {
                    call.receive<ImageUrlImportRequestDto>()
                } catch (e: Exception) {
                    OperationalEvents.record(
                        event = "image_import",
                        outcome = "failure",
                        requestId = call.requestIdOrNull(),
                        status = HttpStatusCode.BadRequest.value,
                        detail = e.message,
                    )
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val upload =
                try {
                    downloadImageUpload(request.url)
                } catch (e: IllegalArgumentException) {
                    OperationalEvents.record(
                        event = "image_import",
                        outcome = "failure",
                        requestId = call.requestIdOrNull(),
                        status = HttpStatusCode.BadRequest.value,
                        detail = e.message,
                    )
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val image =
                try {
                    imageDao.insert(upload)
                } catch (e: IllegalArgumentException) {
                    OperationalEvents.record(
                        event = "image_import",
                        outcome = "failure",
                        requestId = call.requestIdOrNull(),
                        status = HttpStatusCode.BadRequest.value,
                        detail = e.message,
                    )
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            OperationalEvents.record(
                event = "image_import",
                outcome = "success",
                requestId = call.requestIdOrNull(),
                status = HttpStatusCode.Created.value,
            )
            call.respond(HttpStatusCode.Created, image)
        }
    }
}

private suspend fun downloadImageUpload(url: String): UploadedImagePart {
    val maxBytes = System.getenv("MIRABELLE_MAX_IMAGE_BYTES")?.toLongOrNull() ?: 12_582_912L
    val downloaded =
        SafeUrlFetcher.downloadBytes(
            url = url,
            userAgent =
                "Mozilla/5.0 (compatible; Mirabelle image importer; +https://mirabelle.local)",
            accept = SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER,
            maxBytes = maxBytes,
        )
    val fileName =
        downloaded.finalUrl.path?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "image"
    return UploadedImagePart(
        uploadKey = downloaded.finalUrl.toString(),
        fileName = fileName,
        contentType = downloaded.contentType.ifBlank { ContentType.Image.Any.toString() },
        bytes = downloaded.bytes,
    )
}

private suspend fun ApplicationCall.receiveImageUpload(): UploadedImagePart {
    val maxBytes = System.getenv("MIRABELLE_MAX_IMAGE_BYTES")?.toLongOrNull() ?: 12_582_912L
    val multipart = receiveMultipart()
    var upload: UploadedImagePart? = null

    while (true) {
        val part = multipart.readPart() ?: break
        try {
            if (part is PartData.FileItem) {
                if (upload != null) throw IllegalArgumentException("Only one image file is allowed")
                val bytes =
                    part.readBytesWithLimit(
                        maxBytes = maxBytes,
                        tempPrefix = "mirabelle-upload-",
                        tempSuffix = ".img",
                        tooLargeMessage = "Image file is too large",
                    )
                upload =
                    UploadedImagePart(
                        uploadKey = part.name ?: "file",
                        fileName = part.originalFileName ?: "image",
                        contentType = part.contentType?.toString().orEmpty(),
                        bytes = bytes,
                    )
            }
        } finally {
            part.release()
        }
    }

    return upload ?: throw IllegalArgumentException("Missing image file")
}

internal const val SUPPORTED_IMAGE_IMPORT_ACCEPT_HEADER = "image/jpeg,image/png,image/webp"
