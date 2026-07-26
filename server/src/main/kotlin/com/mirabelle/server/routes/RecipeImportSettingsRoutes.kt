package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.RecipeImportSettingsDao
import com.mirabelle.shared.dto.MeasurementTokenRequestDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Routing.recipeImportSettingsRoutes(dao: RecipeImportSettingsDao) {
    route("/api/recipe-import/measurement-tokens") {
        get { call.respond(dao.measurementTokens()) }

        post {
            val request =
                try {
                    call.receive<MeasurementTokenRequestDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val token =
                try {
                    dao.addMeasurementToken(request.token)
                } catch (e: IllegalArgumentException) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            call.respond(HttpStatusCode.Created, token)
        }

        delete("{token}") {
            val token =
                call.parameters["token"]
                    ?: return@delete call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Missing token"),
                    )
            try {
                dao.deleteMeasurementToken(token)
            } catch (e: IllegalArgumentException) {
                return@delete call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to e.message.orEmpty()),
                )
            }
            call.respondText("Deleted", status = HttpStatusCode.NoContent)
        }
    }
}
