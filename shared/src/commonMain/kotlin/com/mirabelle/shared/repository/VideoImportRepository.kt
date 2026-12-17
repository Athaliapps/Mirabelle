package com.mirabelle.shared.repository

import com.mirabelle.shared.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.ResponseException
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import kotlinx.serialization.json.Json

class KtorVideoImportRepository(private val http: HttpClient, private val baseUrl: String) :
    VideoImportRepository {
    override suspend fun capabilities(): VideoImportCapabilitiesDto = decode {
        http.get("$baseUrl/api/recipe-video-imports/capabilities")
    }

    override suspend fun create(input: VideoImportRequestDto): VideoImportJobDto = decode {
        http.post("$baseUrl/api/recipe-video-imports") {
            contentType(ContentType.Application.Json)
            setBody(input)
        }
    }

    override suspend fun get(id: String): VideoImportJobDto = decode {
        http.get("$baseUrl/api/recipe-video-imports/$id")
    }

    private suspend inline fun <reified T> decode(block: () -> HttpResponse): T {
        val response =
            try {
                block()
            } catch (e: ResponseException) {
                e.response
            }
        if (response.status.value !in 200..299) {
            val code =
                runCatching {
                        Json.decodeFromString<VideoImportErrorDto>(response.bodyAsText()).code
                    }
                    .getOrDefault("connection_failed")
            throw VideoImportException(code)
        }
        return response.body()
    }
}

class VideoImportException(val code: String) : Exception(code)

interface VideoImportRepository {
    suspend fun capabilities(): VideoImportCapabilitiesDto

    suspend fun create(input: VideoImportRequestDto): VideoImportJobDto

    suspend fun get(id: String): VideoImportJobDto

    companion object {
        fun isVideoUrl(raw: String): Boolean =
            runCatching {
                    val host = Url(raw.trim()).host.lowercase()
                    VideoSite.entries.any { host in it.pageHosts }
                }
                .getOrDefault(false)

        fun hasRecipeText(text: String): Boolean {
            val words = text.replace(Regex("""(?:https?://|[#@])\S+"""), "").trim()
            return words.count { it.isLetter() } >= 12 &&
                (words.any { it.isDigit() } || words.length >= 100)
        }
    }
}
