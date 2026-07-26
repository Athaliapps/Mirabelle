package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.CocktailDao
import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.importer.CocktailImporter
import com.mirabelle.shared.dto.CocktailImportRequestDto
import com.mirabelle.shared.dto.CocktailMutationDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Routing.cocktailRoutes(cocktailDao: CocktailDao, importSettingsDao: RecipeImportSettingsDao) {
    val importer = CocktailImporter(importSettingsDao)
    route("/api/cocktails") {
        get {
            val query = call.queryParameters["q"]
            val sort = call.queryParameters["sort"]
            call.respond(cocktailDao.getAll(query = query, sort = sort))
        }

        get("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@get call.respond(HttpStatusCode.BadRequest, "Missing id")
            val cocktail =
                cocktailDao.getById(id)
                    ?: return@get call.respond(HttpStatusCode.NotFound, "Cocktail not found")
            call.respond(cocktail)
        }

        post("/import") {
            val request =
                try {
                    call.receive<CocktailImportRequestDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val imported =
                try {
                    importer.import(request.url)
                } catch (e: IllegalArgumentException) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadGateway,
                        mapOf("error" to (e.message ?: "Could not import cocktail")),
                    )
                }
            call.respond(imported)
        }

        post {
            val dto =
                try {
                    call.receive<CocktailMutationDto>()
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
                    cocktailDao.insert(dto)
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
                    call.receive<CocktailMutationDto>()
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
                    cocktailDao.update(id, dto)
                } catch (e: IllegalArgumentException) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                } ?: return@put call.respond(HttpStatusCode.NotFound, "Cocktail not found")
            call.respond(updated)
        }

        delete("/{id}") {
            val id =
                call.parameters["id"]
                    ?: return@delete call.respond(HttpStatusCode.BadRequest, "Missing id")
            if (cocktailDao.delete(id)) {
                call.respond(HttpStatusCode.NoContent)
            } else {
                call.respond(HttpStatusCode.NotFound, "Cocktail not found")
            }
        }
    }
}

private fun CocktailMutationDto.validationError(): String? =
    when {
        name.isBlank() -> "Cocktail name is required"
        rating != null && rating !in 1..5 -> "Cocktail rating must be between 1 and 5"
        ingredients.none { it.name.isNotBlank() } -> "Add at least one ingredient"
        steps.none { it.text.isNotBlank() } -> "Add at least one step"
        else -> null
    }
