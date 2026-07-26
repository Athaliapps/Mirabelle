package com.mirabelle.server.routes

import com.mirabelle.server.archive.ArchiveService
import com.mirabelle.server.observability.OperationalEvents
import com.mirabelle.server.plugins.requestIdOrNull
import com.mirabelle.shared.dto.ImportModeDto
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.PartData
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveMultipart
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.routing.Routing
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import java.time.LocalDate

fun Routing.archiveRoutes(service: ArchiveService) {
    get("/api/export") {
        val fileName = "mirabelle-archive-${LocalDate.now()}.zip"
        call.response.header(
            HttpHeaders.ContentDisposition,
            ContentDisposition.Attachment.withParameter(
                    ContentDisposition.Parameters.FileName,
                    fileName,
                )
                .toString(),
        )
        val archive =
            try {
                service.exportArchive()
            } catch (e: Exception) {
                OperationalEvents.record(
                    event = "archive_export",
                    outcome = "failure",
                    requestId = call.requestIdOrNull(),
                    detail = e.message,
                )
                throw e
            }
        OperationalEvents.record(
            event = "archive_export",
            outcome = "success",
            requestId = call.requestIdOrNull(),
            status = HttpStatusCode.OK.value,
            detail = "bytes=${archive.size}",
        )
        call.respondBytes(archive, ContentType.parse("application/zip"))
    }

    post("/api/import") {
        val mode =
            when (call.request.queryParameters["mode"]?.lowercase()) {
                null,
                "",
                "merge" -> ImportModeDto.Merge
                "replace",
                "restore" -> ImportModeDto.Replace
                else -> return@post call.respondUnsupportedArchiveMode()
            }
        val event = if (mode == ImportModeDto.Replace) "archive_restore" else "archive_import"
        val archive =
            try {
                call.receiveArchiveUpload()
            } catch (e: IllegalArgumentException) {
                OperationalEvents.record(
                    event = event,
                    outcome = "failure",
                    requestId = call.requestIdOrNull(),
                    status = HttpStatusCode.BadRequest.value,
                    detail = e.message,
                )
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf("error" to e.message.orEmpty()),
                )
            }
        val summary =
            try {
                service.importArchive(archive, mode)
            } catch (e: Exception) {
                OperationalEvents.record(
                    event = event,
                    outcome = "failure",
                    requestId = call.requestIdOrNull(),
                    status = HttpStatusCode.BadRequest.value,
                    detail = e.message,
                )
                return@post call.respond(
                    HttpStatusCode.BadRequest,
                    mapOf(
                        "error" to
                            (e.message
                                ?: if (mode == ImportModeDto.Replace) "Could not restore archive"
                                else "Could not import archive")
                    ),
                )
            }
        OperationalEvents.record(
            event = event,
            outcome = "success",
            requestId = call.requestIdOrNull(),
            status = HttpStatusCode.OK.value,
        )
        call.respond(summary)
    }
}

private suspend fun ApplicationCall.respondUnsupportedArchiveMode() {
    OperationalEvents.record(
        event = "archive_import",
        outcome = "failure",
        requestId = requestIdOrNull(),
        status = HttpStatusCode.BadRequest.value,
        detail = "Unsupported import mode",
    )
    respond(HttpStatusCode.BadRequest, mapOf("error" to "Unsupported import mode"))
}

private suspend fun ApplicationCall.receiveArchiveUpload(): ByteArray {
    val maxBytes = System.getenv("MIRABELLE_MAX_IMPORT_BYTES")?.toLongOrNull() ?: 104_857_600L
    val multipart = receiveMultipart()
    var upload: ByteArray? = null

    while (true) {
        val part = multipart.readPart() ?: break
        try {
            if (part is PartData.FileItem) {
                if (upload != null) throw IllegalArgumentException("Only one archive is allowed")
                val bytes =
                    part.readBytesWithLimit(
                        maxBytes = maxBytes,
                        tempPrefix = "mirabelle-import-",
                        tempSuffix = ".zip",
                        tooLargeMessage = "Archive is too large",
                    )
                upload = bytes
            }
        } finally {
            part.release()
        }
    }

    return upload ?: throw IllegalArgumentException("Missing archive file")
}
