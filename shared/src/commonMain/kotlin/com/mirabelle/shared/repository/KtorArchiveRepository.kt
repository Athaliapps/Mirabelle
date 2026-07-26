package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.ArchiveImportSummaryDto
import com.mirabelle.shared.dto.ImportModeDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders

class KtorArchiveRepository(private val httpClient: HttpClient, private val baseUrl: String) :
    ArchiveRepository {
    override suspend fun exportArchive(): ByteArray = httpClient.get("$baseUrl/api/export").body()

    override suspend fun importArchive(
        fileName: String,
        bytes: ByteArray,
        mode: ImportModeDto,
    ): ArchiveImportSummaryDto =
        httpClient
            .post("$baseUrl/api/import") {
                parameter("mode", mode.name.lowercase())
                setBody(
                    MultiPartFormDataContent(
                        formData {
                            append(
                                key = "file",
                                value = bytes,
                                headers =
                                    Headers.build {
                                        append(HttpHeaders.ContentType, "application/zip")
                                        append(
                                            HttpHeaders.ContentDisposition,
                                            "filename=\"${fileName.ifBlank { "mirabelle-archive.zip" }}\"",
                                        )
                                    },
                            )
                        }
                    )
                )
            }
            .body()
}

interface ArchiveRepository {
    suspend fun exportArchive(): ByteArray

    suspend fun importArchive(
        fileName: String,
        bytes: ByteArray,
        mode: ImportModeDto = ImportModeDto.Merge,
    ): ArchiveImportSummaryDto
}
