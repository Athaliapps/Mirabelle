package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.ai.WineEnrichmentServiceException
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.DrinkDao
import com.mirabelle.server.observability.OperationalEvents
import com.mirabelle.server.observability.recordAiFailure
import com.mirabelle.server.plugins.requestIdOrNull
import com.mirabelle.shared.dto.DeleteConflictDto
import com.mirabelle.shared.dto.DrinkEnrichmentRequestDto
import com.mirabelle.shared.dto.DrinkMutationDto
import com.mirabelle.shared.dto.drinkCategoryCodes
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Route.drinkRoutes(
    drinkDao: DrinkDao,
    dinnerDao: DinnerDao,
    aiService: WineAiEnrichmentService,
) {
    route("/api/drinks") {
        drinkEnrichmentRoute(aiService)
        drinkPhotoRecognitionRoute(aiService)

        get {
            val sort = call.queryParameters["sort"]
            call.respond(drinkDao.getAll(sort = sort))
        }

        get("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@get call.respond(HttpStatusCode.BadRequest, "Missing id")
            val drink =
                drinkDao.getById(id)
                    ?: return@get call.respond(HttpStatusCode.NotFound, "Drink not found")
            call.respond(drink)
        }

        post {
            val dto =
                try {
                    call.receive<DrinkMutationDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            dto.validationError()?.let {
                return@post call.respond(HttpStatusCode.BadRequest, mapOf("error" to it))
            }
            val created =
                try {
                    drinkDao.insert(dto)
                } catch (e: IllegalArgumentException) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            call.respond(HttpStatusCode.Created, created)
        }

        put("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@put call.respond(HttpStatusCode.BadRequest, "Missing id")
            val dto =
                try {
                    call.receive<DrinkMutationDto>()
                } catch (e: Exception) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            dto.validationError()?.let {
                return@put call.respond(HttpStatusCode.BadRequest, mapOf("error" to it))
            }
            val updated =
                try {
                    drinkDao.update(id, dto)
                } catch (e: IllegalArgumentException) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                } ?: return@put call.respond(HttpStatusCode.NotFound, "Drink not found")
            call.respond(updated)
        }

        delete("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, "Missing id")
            val usedIn = dinnerDao.findDinnersUsingDrink(id)
            if (usedIn.isNotEmpty()) {
                return@delete call.respond(
                    HttpStatusCode.Conflict,
                    DeleteConflictDto(error = "in_use", dinnerNames = usedIn),
                )
            }
            if (drinkDao.delete(id)) {
                call.respond(HttpStatusCode.NoContent)
            } else {
                call.respond(HttpStatusCode.NotFound, "Drink not found")
            }
        }
    }
}

private fun DrinkMutationDto.validationError(): String? =
    when {
        name.isBlank() -> "Drink name is required"
        category !in drinkCategoryCodes -> "Drink category is invalid"
        abv !in 0.0..100.0 -> "ABV must be between 0 and 100"
        rating != null && rating !in 1..5 -> "Drink rating must be between 1 and 5"
        else -> null
    }

internal fun Route.drinkEnrichmentRoute(aiService: WineAiEnrichmentService) {
    post("/enrich") {
        val request =
            try {
                call.receive<DrinkEnrichmentRequestDto>()
            } catch (_: Exception) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to "Invalid drink enrichment request."),
                )
            }
        if (!request.isValid())
            return@post call.respond(
                HttpStatusCode.BadRequest,
                mapOf(
                    "error" to
                        "Enter a drink name or producer and keep drink details under 12000 characters."
                ),
            )
        val suggestion =
            try {
                aiService.enrichDrink(request)
            } catch (e: WineEnrichmentServiceException) {
                OperationalEvents.recordAiFailure(
                    event = "ai_drink_enrichment",
                    requestId = call.requestIdOrNull(),
                    exception = e,
                )
                return@post call.respond(e.status, mapOf("error" to e.message))
            }
        OperationalEvents.record(
            event = "ai_drink_enrichment",
            outcome = "success",
            requestId = call.requestIdOrNull(),
            status = HttpStatusCode.OK.value,
        )
        call.respond(suggestion)
    }
}

internal fun Route.drinkPhotoRecognitionRoute(aiService: WineAiEnrichmentService) {
    post("/recognize-photo") {
        val upload =
            try {
                call.receiveBottlePhotoRecognitionUpload()
            } catch (e: IllegalArgumentException) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to e.message.orEmpty()),
                )
            }
        val result =
            try {
                aiService.recognizeDrinkPhoto(upload.image, upload.language)
            } catch (e: IllegalArgumentException) {
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to e.message.orEmpty()),
                )
            } catch (e: WineEnrichmentServiceException) {
                OperationalEvents.recordAiFailure(
                    event = "ai_drink_photo_recognition",
                    requestId = call.requestIdOrNull(),
                    exception = e,
                )
                return@post call.respond(e.status, mapOf("error" to e.message))
            }
        OperationalEvents.record(
            event = "ai_drink_photo_recognition",
            outcome = "success",
            requestId = call.requestIdOrNull(),
            status = 200,
        )
        call.respond(result)
    }
}
