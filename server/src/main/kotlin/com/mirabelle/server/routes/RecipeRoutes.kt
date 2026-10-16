package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.ai.WineEnrichmentServiceException
import com.mirabelle.server.db.dao.CookingSessionDao
import com.mirabelle.server.db.dao.DinnerDao
import com.mirabelle.server.db.dao.RecipeDao
import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.server.importer.RecipeImporter
import com.mirabelle.server.observability.OperationalEvents
import com.mirabelle.server.plugins.requestIdOrNull
import com.mirabelle.shared.dto.DeleteConflictDto
import com.mirabelle.shared.dto.RecipeImportRequestDto
import com.mirabelle.shared.dto.RecipeMutationDto
import com.mirabelle.shared.dto.RecipeWinePairingRequestDto
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.recipeRoutes(
    dao: RecipeDao,
    dinnerDao: DinnerDao,
    cookingSessionDao: CookingSessionDao,
    importSettingsDao: RecipeImportSettingsDao,
    wineAiEnrichmentService: WineAiEnrichmentService,
    recipeImageSearch: com.mirabelle.server.images.RecipeImageSearchService? = null,
) {
    val importer = RecipeImporter(importSettingsDao, recipeImageSearch)
    route("/api/recipes") {
        recipePhotoRecognitionRoute(wineAiEnrichmentService)
        get {
            val query = call.request.queryParameters["q"]
            call.respond(dao.getAll(query))
        }

        get("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@get call.respondText("Missing id", status = HttpStatusCode.BadRequest)
            val recipe = dao.getById(id)
            if (recipe == null) {
                call.respondText("Recipe not found", status = HttpStatusCode.NotFound)
            } else {
                call.respond(recipe)
            }
        }

        post("import") {
            val request =
                try {
                    call.receive<RecipeImportRequestDto>()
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
                        mapOf("error" to (e.message ?: "Could not import recipe")),
                    )
                }
            call.respond(imported)
        }

        post("{id}/wine-pairing-notes/enrich") {
            val id =
                call.parameters["id"]
                    ?: return@post call.respondText(
                        "Missing id",
                        status = HttpStatusCode.BadRequest,
                    )
            val request =
                try {
                    call.receive<RecipeWinePairingRequestDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val recipe =
                dao.getById(id)
                    ?: return@post call.respondText(
                        "Recipe not found",
                        status = HttpStatusCode.NotFound,
                    )
            val suggestion =
                try {
                    wineAiEnrichmentService.suggestRecipeWinePairingNotes(
                        recipe = recipe,
                        language = request.language,
                    )
                } catch (e: WineEnrichmentServiceException) {
                    OperationalEvents.record(
                        event = "ai_recipe_wine_pairing",
                        outcome =
                            if (e.status == HttpStatusCode.TooManyRequests) "rate_limit"
                            else "failure",
                        requestId = call.requestIdOrNull(),
                        status = e.status.value,
                        detail = e.message,
                    )
                    return@post call.respond(e.status, mapOf("error" to e.message))
                }
            OperationalEvents.record(
                event = "ai_recipe_wine_pairing",
                outcome = "success",
                requestId = call.requestIdOrNull(),
                status = HttpStatusCode.OK.value,
            )
            call.respond(suggestion)
        }

        post {
            val dto =
                try {
                    call.receive<RecipeMutationDto>()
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
                    call.receive<RecipeMutationDto>()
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
                call.respondText("Recipe not found", status = HttpStatusCode.NotFound)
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
            val usedIn = dinnerDao.findDinnersUsingRecipe(id)
            if (usedIn.isNotEmpty()) {
                return@delete call.respond(
                    HttpStatusCode.Conflict,
                    DeleteConflictDto(error = "in_use", dinnerNames = usedIn),
                )
            }
            cookingSessionDao.deleteForRecipe(id)
            val success = dao.delete(id)
            if (success) {
                call.respondText("Deleted", status = HttpStatusCode.NoContent)
            } else {
                call.respondText("Recipe not found", status = HttpStatusCode.NotFound)
            }
        }
    }
}

private fun RecipeMutationDto.validationError(): String? =
    when {
        name.isBlank() -> "Recipe name is required"
        time <= 0 -> "Recipe time must be greater than zero"
        servings <= 0 -> "Recipe servings must be greater than zero"
        rating != null && rating !in 1..5 -> "Recipe rating must be between 1 and 5"
        ingredients.none { it.name.isNotBlank() } -> "At least one ingredient is required"
        ingredients.any { it.name.isBlank() } -> "Ingredient name is required"
        ingredients.any { it.qty < 0.0 } -> "Ingredient quantity cannot be negative"
        steps.none { it.text.isNotBlank() } -> "At least one step is required"
        steps.any { it.text.isBlank() } -> "Step text is required"
        else -> null
    }
