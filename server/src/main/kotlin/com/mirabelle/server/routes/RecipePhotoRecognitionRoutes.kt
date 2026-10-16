package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.ai.WineEnrichmentServiceException
import com.mirabelle.server.observability.OperationalEvents
import com.mirabelle.server.observability.recordAiFailure
import com.mirabelle.server.plugins.requestIdOrNull
import io.ktor.http.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

internal fun Route.recipePhotoRecognitionRoute(aiService: WineAiEnrichmentService) {
    post("/recognize-photo") {
        val upload =
            try {
                call.receivePhotoRecognitionUpload()
            } catch (e: IllegalArgumentException) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to e.message.orEmpty()),
                )
            }
        val result =
            try {
                aiService.recognizeRecipePhoto(upload.image, upload.language)
            } catch (e: IllegalArgumentException) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to e.message.orEmpty()),
                )
            } catch (e: WineEnrichmentServiceException) {
                OperationalEvents.recordAiFailure(
                    event = "ai_recipe_photo_recognition",
                    requestId = call.requestIdOrNull(),
                    exception = e,
                )
                return@post call.respond(e.status, mapOf("error" to e.message))
            }
        OperationalEvents.record(
            event = "ai_recipe_photo_recognition",
            outcome = "success",
            requestId = call.requestIdOrNull(),
            status = 200,
        )
        call.respond(result)
    }
}
