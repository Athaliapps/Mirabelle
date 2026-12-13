package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.CookingSessionDao
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.shared.dto.DinnerMutationDto
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.dinnerRoutes(dao: DinnerDao, cookingSessionDao: CookingSessionDao) {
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
            call.handleMutation(DinnerMutationDto::validationError, dao::insert) {
                call.respond(HttpStatusCode.Created, it)
            }
        }

        put("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@put call.respondText("Missing id", status = HttpStatusCode.BadRequest)
            call.handleMutation(DinnerMutationDto::validationError, { dao.update(id, it) }) {
                updated ->
                if (updated == null) {
                    call.respondText("Dinner not found", status = HttpStatusCode.NotFound)
                } else {
                    call.respond(updated)
                }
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
