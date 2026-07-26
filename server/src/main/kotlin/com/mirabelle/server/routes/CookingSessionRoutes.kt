package com.mirabelle.server.routes

import com.mirabelle.server.db.dao.CookingSessionDao
import com.mirabelle.shared.dto.StartCookingSessionRequestDto
import com.mirabelle.shared.dto.UpdateCookingProgressRequestDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Routing
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Routing.cookingSessionRoutes(dao: CookingSessionDao) {
    route("/api/cooking-sessions") {
        post {
            val request =
                try {
                    call.receive<StartCookingSessionRequestDto>()
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val session =
                try {
                    dao.startOrResume(request)
                } catch (e: IllegalArgumentException) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            call.respond(HttpStatusCode.Created, session)
        }

        get("active") {
            val sourceType =
                call.request.queryParameters["sourceType"]
                    ?: return@get call.respondText(
                        "Missing sourceType",
                        status = HttpStatusCode.BadRequest,
                    )
            val sourceId =
                call.request.queryParameters["sourceId"]
                    ?: return@get call.respondText(
                        "Missing sourceId",
                        status = HttpStatusCode.BadRequest,
                    )
            val session = dao.getActive(sourceType, sourceId)
            if (session == null) {
                call.respondText("Cooking session not found", status = HttpStatusCode.NotFound)
            } else {
                call.respond(session)
            }
        }

        get("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@get call.respondText("Missing id", status = HttpStatusCode.BadRequest)
            val session = dao.getById(id)
            if (session == null) {
                call.respondText("Cooking session not found", status = HttpStatusCode.NotFound)
            } else {
                call.respond(session)
            }
        }

        put("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@put call.respondText("Missing id", status = HttpStatusCode.BadRequest)
            val request =
                try {
                    call.receive<UpdateCookingProgressRequestDto>()
                } catch (e: Exception) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val session = dao.update(id, request)
            if (session == null) {
                call.respondText("Cooking session not found", status = HttpStatusCode.NotFound)
            } else {
                call.respond(session)
            }
        }

        delete("{id}") {
            val id =
                call.parameters["id"]
                    ?: return@delete call.respondText(
                        "Missing id",
                        status = HttpStatusCode.BadRequest,
                    )
            if (dao.delete(id)) {
                call.respondText("Deleted", status = HttpStatusCode.NoContent)
            } else {
                call.respondText("Cooking session not found", status = HttpStatusCode.NotFound)
            }
        }
    }
}
