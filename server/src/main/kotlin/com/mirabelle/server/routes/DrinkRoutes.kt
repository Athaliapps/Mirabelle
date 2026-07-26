package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.DrinkDao
import com.mirabelle.shared.dto.DeleteConflictDto
import com.mirabelle.shared.dto.DrinkMutationDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Routing.drinkRoutes(drinkDao: DrinkDao, dinnerDao: DinnerDao) {
    route("/api/drinks") {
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

private val validDrinkCategories =
    setOf(
        "whiskey",
        "rum",
        "gin",
        "tequila",
        "brandy",
        "liqueur",
        "cocktail",
        "beer",
        "cider",
        "non_alcoholic",
        "other",
    )

private fun DrinkMutationDto.validationError(): String? =
    when {
        name.isBlank() -> "Drink name is required"
        category !in validDrinkCategories -> "Drink category is invalid"
        abv !in 0.0..100.0 -> "ABV must be between 0 and 100"
        rating != null && rating !in 1..5 -> "Drink rating must be between 1 and 5"
        else -> null
    }
