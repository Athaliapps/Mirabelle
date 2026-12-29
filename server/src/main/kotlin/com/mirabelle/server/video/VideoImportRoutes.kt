package com.mirabelle.server.video

import com.mirabelle.server.auth.AuthService
import com.mirabelle.shared.dto.*
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import kotlinx.serialization.json.Json

fun Route.videoImportRoutes(service: VideoImportService, auth: AuthService) {
    route("/api/recipe-video-imports") {
        get("capabilities") {
            try {
                call.respond(service.capabilities())
            } catch (_: VideoImportFailure) {
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    VideoImportErrorDto("gateway_unavailable"),
                )
            }
        }
        post {
            val owner =
                auth.authenticate(call)?.subject
                    ?: return@post call.respond(HttpStatusCode.Unauthorized)
            try {
                if (!call.request.contentType().match(ContentType.Application.Json))
                    return@post call.respond(
                        HttpStatusCode.UnsupportedMediaType,
                        VideoImportErrorDto("invalid_request"),
                    )
                val body = call.receiveChannel().readRemaining(1_000_001).readByteArray()
                if (body.size > 1_000_000) throw VideoImportFailure("source_too_large")
                call.respond(
                    HttpStatusCode.Accepted,
                    service.create(
                        owner,
                        Json.decodeFromString<VideoImportRequestDto>(body.decodeToString()),
                    ),
                )
            } catch (e: VideoImportFailure) {
                call.respond(
                    when (e.code) {
                        "request_conflict" -> HttpStatusCode.Conflict
                        "concurrency_limit" -> HttpStatusCode.TooManyRequests
                        "source_required",
                        "source_too_large",
                        "invalid_segment",
                        "duration_unavailable",
                        "video_too_long" -> HttpStatusCode.BadRequest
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
