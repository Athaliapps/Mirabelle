package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.ai.WineEnrichmentServiceException
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.WineDao
import com.mirabelle.server.images.UploadedImagePart
import com.mirabelle.server.observability.OperationalEvents
import com.mirabelle.server.plugins.requestIdOrNull
import com.mirabelle.shared.dto.DeleteConflictDto
import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import com.mirabelle.shared.dto.WineMutationDto
import io.ktor.http.*
import io.ktor.http.content.PartData
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.*
import io.ktor.server.routing.*

/**
 * Defines all HTTP endpoints for wines.
 *
 * These routes follow the same pattern as recipe routes. If you understood those, these will look
 * very familiar.
 */
fun Route.wineRoutes(
    wineDao: WineDao,
    dinnerDao: DinnerDao,
    wineEnrichmentService: WineAiEnrichmentService,
) {
    route("/api/wines") {
        post("/enrich") {
            val request =
                try {
                    call.receive<WineEnrichmentRequestDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }

            if (request.name.isBlank() && request.producer.isBlank()) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to "Enter a wine name or producer before using AI autofill."),
                )
            }

            val enriched =
                try {
                    wineEnrichmentService.enrich(request, call.requestIdOrNull())
                } catch (e: WineEnrichmentServiceException) {
                    OperationalEvents.recordAiFailure(
                        event = "ai_wine_enrichment",
                        requestId = call.requestIdOrNull(),
                        exception = e,
                    )
                    return@post call.respond(e.status, mapOf("error" to e.message))
                }
            OperationalEvents.record(
                event = "ai_wine_enrichment",
                outcome = "success",
                requestId = call.requestIdOrNull(),
                status = HttpStatusCode.OK.value,
            )
            call.respond(enriched)
        }

        post("/recognize-photo") {
            val upload =
                try {
                    call.receiveWinePhotoRecognitionUpload()
                } catch (e: IllegalArgumentException) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }

            val recognized =
                try {
                    wineEnrichmentService.recognizePhoto(
                        upload = upload.image,
                        language = upload.language,
                    )
                } catch (e: WineEnrichmentServiceException) {
                    OperationalEvents.recordAiFailure(
                        event = "ai_wine_photo_recognition",
                        requestId = call.requestIdOrNull(),
                        exception = e,
                    )
                    return@post call.respond(e.status, mapOf("error" to e.message))
                }
            OperationalEvents.record(
                event = "ai_wine_photo_recognition",
                outcome = "success",
                requestId = call.requestIdOrNull(),
                status = HttpStatusCode.OK.value,
            )
            call.respond(recognized)
        }

        /**
         * GET /api/wines?sort=region
         *
         * Returns all wines, sorted by the specified field. Valid sort values: "region" (default),
         * "type", "vintage", "rating"
         */
        get {
            val sort = call.queryParameters["sort"]
            val wines = wineDao.getAll(sort = sort)
            call.respond(wines)
        }

        /**
         * GET /api/wines/{id}
         *
         * Returns a single wine by its UUID. Returns 404 if not found.
         */
        get("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@get call.respond(HttpStatusCode.BadRequest, "Missing id")

            val wine =
                wineDao.getById(id)
                    ?: return@get call.respond(HttpStatusCode.NotFound, "Wine not found")

            call.respond(wine)
        }

        /**
         * POST /api/wines
         *
         * Creates a new wine. The server generates the UUID. Returns 201 Created with the complete
         * wine object.
         */
        post {
            val dto =
                try {
                    call.receive<WineMutationDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val validationError = dto.validationError()
            if (validationError != null) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to validationError),
                )
            }

            val created = wineDao.insert(dto)
            call.respond(HttpStatusCode.Created, created)
        }

        /**
         * PUT /api/wines/{id}
         *
         * Updates an existing wine. Returns the updated wine, or 404 if not found.
         */
        put("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@put call.respond(HttpStatusCode.BadRequest, "Missing id")

            val dto =
                try {
                    call.receive<WineMutationDto>()
                } catch (e: Exception) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val validationError = dto.validationError()
            if (validationError != null) {
                return@put call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to validationError),
                )
            }

            val updated =
                try {
                    wineDao.update(id, dto)
                } catch (e: IllegalArgumentException) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                } ?: return@put call.respond(HttpStatusCode.NotFound, "Wine not found")

            call.respond(updated)
        }

        /**
         * DELETE /api/wines/{id}
         *
         * Deletes a wine. Returns 204 No Content on success, 404 if not found.
         */
        delete("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, "Missing id")

            val usedIn = dinnerDao.findDinnersUsingWine(id)
            if (usedIn.isNotEmpty()) {
                return@delete call.respond(
                    HttpStatusCode.Conflict,
                    DeleteConflictDto(error = "in_use", dinnerNames = usedIn),
                )
            }

            if (wineDao.delete(id)) {
                call.respond(HttpStatusCode.NoContent)
            } else {
                call.respond(HttpStatusCode.NotFound, "Wine not found")
            }
        }
    }
}

private fun OperationalEvents.recordAiFailure(
    event: String,
    requestId: String?,
    exception: WineEnrichmentServiceException,
) {
    record(
        event = event,
        outcome =
            if (exception.status == HttpStatusCode.TooManyRequests) "rate_limit" else "failure",
        requestId = requestId,
        status = exception.status.value,
        detail = exception.message,
    )
}

private data class WinePhotoRecognitionUpload(val image: UploadedImagePart, val language: String)

private suspend fun ApplicationCall.receiveWinePhotoRecognitionUpload():
    WinePhotoRecognitionUpload {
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

    return WinePhotoRecognitionUpload(
        image = upload ?: throw IllegalArgumentException("Missing image file"),
        language = language,
    )
}

private val validWineTypes = setOf("red", "white", "rose", "sparkling")

private fun WineMutationDto.validationError(): String? =
    when {
        name.isBlank() -> "Wine name is required"
        producer.isBlank() -> "Wine producer is required"
        country.isBlank() -> "Wine country is required"
        type !in validWineTypes -> "Wine type is invalid"
        rating != null && rating !in 1..5 -> "Wine rating must be between 1 and 5"
        !Regex("^#[0-9a-fA-F]{6}$").matches(color.trim()) -> "Wine color must use #RRGGBB"
        organo.acidity !in 0..5 -> "Wine acidity must be between 0 and 5"
        organo.tannin !in 0..5 -> "Wine tannin must be between 0 and 5"
        organo.body !in 0..5 -> "Wine body must be between 0 and 5"
        organo.fruit !in 0..5 -> "Wine fruit must be between 0 and 5"
        organo.finish !in 0..5 -> "Wine finish must be between 0 and 5"
        else -> null
    }
