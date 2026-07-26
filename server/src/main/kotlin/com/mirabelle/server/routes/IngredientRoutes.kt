package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.IngredientDao
import com.mirabelle.shared.dto.IngredientMergeRequestDto
import com.mirabelle.shared.dto.IngredientUpdateRequestDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.request.receive
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Routing.ingredientRoutes(dao: IngredientDao) {
    route("/api/ingredients") {
        get {
            val query = call.request.queryParameters["q"]
            call.respond(dao.search(query))
        }

        post("merge") {
            val request =
                try {
                    call.receive<IngredientMergeRequestDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }

            val merged =
                try {
                    dao.merge(sourceId = request.sourceId, targetId = request.targetId)
                } catch (e: IllegalArgumentException) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            call.respond(merged)
        }

        put("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Missing id"),
                    )
            val request =
                try {
                    call.receive<IngredientUpdateRequestDto>()
                } catch (e: Exception) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }

            val updated =
                try {
                    dao.updateDisplayName(id = id, name = request.name)
                } catch (e: IllegalArgumentException) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            call.respond(updated)
        }
    }
}
