package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import com.mirabelle.server.auth.AuthService
import com.mirabelle.server.config.ServerInfo
import com.mirabelle.server.db.DatabaseFactory
import com.mirabelle.server.images.ImageStorage
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.serialization.Serializable

@Serializable data class HealthResponse(val status: String, val version: String)

@Serializable
data class ReadinessResponse(
    val status: String,
    val version: String,
    val checks: List<ReadinessCheckResponse>,
)

@Serializable data class ReadinessCheckResponse(val name: String, val status: String)

fun Routing.healthRoutes(
    imageStorage: ImageStorage,
    authService: AuthService,
    wineAiEnrichmentService: WineAiEnrichmentService,
) {
    get("/health") { call.respond(HealthResponse(status = "ok", version = ServerInfo.version)) }
    get("/ready") {
        val checks =
            listOf(
                databaseReadiness(),
                imageRootReadiness(imageStorage),
                authReadiness(authService),
                aiReadiness(wineAiEnrichmentService),
            )
        val ready = checks.none { it.status == "error" }
        call.respond(
            if (ready) HttpStatusCode.OK else HttpStatusCode.ServiceUnavailable,
            ReadinessResponse(
                status = if (ready) "ready" else "not_ready",
                version = ServerInfo.version,
                checks = checks.map { it.toResponse() },
            ),
        )
    }
}

private data class ReadinessCheck(val name: String, val status: String)

private fun ReadinessCheck.toResponse(): ReadinessCheckResponse =
    ReadinessCheckResponse(name = name, status = status)

private fun databaseReadiness(): ReadinessCheck {
    val check = DatabaseFactory.readinessCheck()
    return ReadinessCheck(name = "database", status = if (check.ok) "ok" else "error")
}

private fun imageRootReadiness(imageStorage: ImageStorage): ReadinessCheck =
    runCatching {
            imageStorage.ensureWritable()
            ReadinessCheck(name = "imageRoot", status = "ok")
        }
        .getOrElse { ReadinessCheck(name = "imageRoot", status = "error") }

private fun authReadiness(authService: AuthService): ReadinessCheck {
    val configured = authService.config.mode.name.isNotBlank()
    return ReadinessCheck(name = "auth", status = if (configured) "ok" else "error")
}

private fun aiReadiness(service: WineAiEnrichmentService): ReadinessCheck {
    val check = service.readinessCheck()
    return ReadinessCheck(name = "ai", status = check.status)
}
