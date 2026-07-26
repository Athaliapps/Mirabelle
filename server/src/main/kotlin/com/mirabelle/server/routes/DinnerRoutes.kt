package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.CookingSessionDao
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.shared.dto.DinnerMutationDto
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Routing.dinnerRoutes(dao: DinnerDao, cookingSessionDao: CookingSessionDao) {
    route("/api/dinners") {
        get {
            val query = call.request.queryParameters["q"]
            call.respond(dao.getAll(query))
        }

        get("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@get call.respondText("Missing id", status = HttpStatusCode.BadRequest)
            val dinner = dao.getById(id)
            if (dinner == null) {
                call.respondText("Dinner not found", status = HttpStatusCode.NotFound)
            } else {
                call.respond(dinner)
            }
        }

        post {
            val dto =
                try {
                    call.receive<DinnerMutationDto>()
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
            val inserted =
                try {
                    dao.insert(dto)
                } catch (e: IllegalArgumentException) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            call.respond(HttpStatusCode.Created, inserted)
        }

        put("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@put call.respondText("Missing id", status = HttpStatusCode.BadRequest)
            val dto =
                try {
                    call.receive<DinnerMutationDto>()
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
                    dao.update(id, dto)
                } catch (e: IllegalArgumentException) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            if (updated == null) {
                call.respondText("Dinner not found", status = HttpStatusCode.NotFound)
            } else {
                call.respond(updated)
            }
        }

        delete("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@delete call.respondText(
                        "Missing id",
                        status = HttpStatusCode.BadRequest,
                    )
            cookingSessionDao.deleteForDinner(id)
            if (dao.delete(id)) {
                call.respondText("Deleted", status = HttpStatusCode.NoContent)
            } else {
                call.respondText("Dinner not found", status = HttpStatusCode.NotFound)
            }
        }
    }
}

private fun DinnerMutationDto.validationError(): String? =
    when {
        name.isBlank() -> "Dinner name is required"
        servings <= 0 -> "Dinner servings must be greater than zero"
        courses.isEmpty() && freeItems.none { it.name.isNotBlank() } ->
            "At least one recipe or free item is required"
        courses.any { it.recipeId.isBlank() } -> "Recipe id is required for every course"
        courses.any { course ->
            course.wineId?.isBlank() == true ||
                course.wineIds.any { it.isBlank() } ||
                course.drinkIds.any { it.isBlank() }
        } -> "Pairing ids must not be blank"
        freeItems.any { it.name.isBlank() } -> "Free item name is required"
        else -> null
    }
