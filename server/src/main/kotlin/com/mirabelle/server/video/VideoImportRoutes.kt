package com.mirabelle.server.video

import com.mirabelle.server.auth.AuthService
import com.mirabelle.shared.dto.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.videoImportRoutes(service: VideoImportService, auth: AuthService) {
    route("/api/recipe-video-imports") {
        get("capabilities") { call.respond(service.capabilities()) }
        post {
            val owner =
                auth.authenticate(call)?.subject
                    ?: return@post call.respond(HttpStatusCode.Unauthorized)
            try {
                call.respond(
                    HttpStatusCode.Accepted,
                    service.create(owner, call.receive<VideoImportRequestDto>()),
                )
            } catch (e: VideoImportFailure) {
                call.respond(
                    when (e.code) {
                        "request_conflict" -> HttpStatusCode.Conflict
                        "concurrency_limit" -> HttpStatusCode.TooManyRequests
                        else -> HttpStatusCode.ServiceUnavailable
                    },
                    VideoImportErrorDto(e.code),
                )
            } catch (e: IllegalArgumentException) {
                call.respond(HttpStatusCode.BadRequest, VideoImportErrorDto("invalid_request"))
            }
        }
        get("{id}") {
            val owner =
                auth.authenticate(call)?.subject
                    ?: return@get call.respond(HttpStatusCode.Unauthorized)
            val job = service.get(owner, call.parameters["id"].orEmpty())
            if (job == null) call.respond(HttpStatusCode.NotFound, VideoImportErrorDto("not_found"))
            else call.respond(job)
        }
    }
}
