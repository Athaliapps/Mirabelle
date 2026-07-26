package com.mirabelle.server.plugins

import com.mirabelle.server.config.ServerConfig
import com.mirabelle.server.observability.LogRedaction
import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import kotlinx.serialization.Serializable
import org.slf4j.LoggerFactory

@Serializable data class ApiErrorResponse(val error: String, val requestId: String? = null)

fun Application.configureStatusPages() {
    val logger = LoggerFactory.getLogger("com.mirabelle.server.errors")
    val debugErrorLogging =
        ServerConfig.value("MIRABELLE_ERROR_DEBUG_LOGGING", "false").toBooleanStrictOrNull()
            ?: false
    install(StatusPages) {
        exception<IllegalArgumentException> { call, cause ->
            val requestId = call.requestIdOrNull()
            val message = LogRedaction.safeClientMessage(cause.message, fallback = "Bad request")
            logger.warn(
                "event=bad_request requestId={} message={}",
                requestId.orEmpty(),
                LogRedaction.redact(cause.message),
            )
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(error = message, requestId = requestId),
            )
        }
        exception<Throwable> { call, cause ->
            val requestId = call.requestIdOrNull()
            logger.error(
                "event=server_error requestId={} exception={} message={}",
                requestId.orEmpty(),
                cause::class.qualifiedName.orEmpty(),
                LogRedaction.redact(cause.message),
            )
            if (debugErrorLogging) {
                logger.error("event=server_error_stack requestId={}", requestId.orEmpty(), cause)
            }
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiErrorResponse(error = "Internal server error", requestId = requestId),
            )
        }
    }
}
