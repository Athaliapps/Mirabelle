package com.mirabelle.server.video

import com.mirabelle.shared.dto.*
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.bodyAsChannel
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray
import kotlinx.serialization.json.*

class VideoImportFailure(val code: String, val retryable: Boolean = false) : RuntimeException(code)

interface VideoSourceProvider {
    suspend fun metadata(url: String, requestId: String): VideoSourceDto

    suspend fun transcript(
        url: String,
        requestId: String,
        jobId: String? = null,
    ): VideoTranscriptResultDto
}

/**
 * Self-hosted deployments may configure the same isolated yt-dlp/OpenAI worker as hosted tenants.
 */
class WorkerVideoSourceProvider(
    private val http: HttpClient,
    private val baseUrl: String,
    private val token: String,
) : VideoSourceProvider {
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun request(
        path: String,
        url: String,
        id: String,
        job: String? = null,
    ): String {
        val response =
            http.post("${baseUrl.trimEnd('/')}/$path") {
                header("Authorization", "Bearer $token")
                header("Content-Type", "application/json")
                setBody(
                    buildJsonObject {
                            put("url", VideoUrls.normalize(url))
                            put("requestId", id)
                            job?.let { put("jobId", it) }
                        }
                        .toString()
                )
            }
        val bytes = response.bodyAsChannel().readRemaining(1_000_001).readByteArray()
        if (bytes.size > 1_000_000) throw VideoImportFailure("source_too_large")
        val body = bytes.decodeToString()
        if (response.status.value !in 200..299) {
            val code =
                runCatching {
                        json.parseToJsonElement(body).jsonObject["error"]?.jsonPrimitive?.content
                    }
                    .getOrNull()
            throw VideoImportFailure(code ?: "provider_unavailable")
        }
        return body
    }

    override suspend fun metadata(url: String, requestId: String): VideoSourceDto =
        json.decodeFromString(request("metadata", url, requestId))

    override suspend fun transcript(
        url: String,
        requestId: String,
        jobId: String?,
    ): VideoTranscriptResultDto =
        json.decodeFromString(request("transcript", url, requestId, jobId))
}
