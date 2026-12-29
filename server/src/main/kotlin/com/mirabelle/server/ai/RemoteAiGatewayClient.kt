package com.mirabelle.server.ai

import com.mirabelle.server.auth.ExternalJwtAuthConfig
import com.mirabelle.server.auth.RemoteAiGatewayConfig
import com.mirabelle.server.video.VideoImportFailure
import com.mirabelle.shared.dto.RemoteAiCompletionRequestDto
import com.mirabelle.shared.dto.RemoteAiCompletionResponseDto
import com.mirabelle.shared.dto.RemoteAiGatewayErrorDto
import com.mirabelle.shared.dto.RemoteAiServiceTokenRequestDto
import com.mirabelle.shared.dto.RemoteAiServiceTokenResponseDto
import com.mirabelle.shared.dto.RemoteAiWineEnrichmentRequestDto
import com.mirabelle.shared.dto.RemoteAiWineEnrichmentResponseDto
import com.mirabelle.shared.dto.WineEnrichmentRequestDto
import com.mirabelle.shared.dto.WineEnrichmentResponseDto
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import java.io.IOException
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

private const val SERVICE_TOKEN_TIMEOUT_MS = 5_000L

class RemoteAiGatewayClient(
    private val http: HttpClient,
    private val gateway: RemoteAiGatewayConfig,
    private val tenant: ExternalJwtAuthConfig,
) {
    private val tokenMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var cachedToken: CachedServiceToken? = null

    suspend fun enrich(
        request: WineEnrichmentRequestDto,
        requestId: String = UUID.randomUUID().toString(),
    ): WineEnrichmentResponseDto {
        val token = serviceToken()
        val response =
            http.post("${gateway.url}/v1/ai/v1/wine/enrich") {
                header(HttpHeaders.Authorization, "Bearer ${token.value}")
                contentType(ContentType.Application.Json)
                setBody(
                    RemoteAiWineEnrichmentRequestDto(
                        tenantId = tenant.tenantId,
                        requestId = requestId,
                        input = request,
                    )
                )
            }
        if (response.status.value !in 200..299) {
            val error =
                runCatching {
                        json.decodeFromString<RemoteAiGatewayErrorDto>(response.bodyAsText())
                    }
                    .getOrNull()
            throw WineEnrichmentServiceException(
                status = mapGatewayStatus(response.status),
                message = gatewayErrorMessage(error?.error),
            )
        }
        return response.body<RemoteAiWineEnrichmentResponseDto>().result
    }

    suspend fun complete(
        operation: String,
        messages: JsonArray,
        responseFormat: JsonObject,
        requestId: String = UUID.randomUUID().toString(),
    ): String {
        val token = serviceToken()
        val response =
            http.post("${gateway.url}/v1/ai/v1/completions") {
                header(HttpHeaders.Authorization, "Bearer ${token.value}")
                contentType(ContentType.Application.Json)
                setBody(
                    RemoteAiCompletionRequestDto(
                        tenant.tenantId,
                        requestId,
                        operation,
                        messages,
                        responseFormat,
                    )
                )
            }
        if (response.status.value !in 200..299) {
            val error =
                runCatching {
                        json.decodeFromString<RemoteAiGatewayErrorDto>(response.bodyAsText())
                    }
                    .getOrNull()
            throw WineEnrichmentServiceException(
                mapGatewayStatus(response.status),
                gatewayErrorMessage(error?.error),
            )
        }
        return response.body<RemoteAiCompletionResponseDto>().content
    }

    suspend fun videoRequest(input: com.mirabelle.shared.dto.VideoGatewayRequestDto): String {
        val token =
            try {
                serviceToken()
            } catch (_: WineEnrichmentServiceException) {
                throw VideoImportFailure("gateway_unavailable")
            }
        val response =
            http.post("${gateway.url}/v1/ai/v1/video/source") {
                header(HttpHeaders.Authorization, "Bearer ${token.value}")
                contentType(ContentType.Application.Json)
                setBody(input.copy(tenantId = tenant.tenantId))
            }
        val body = response.bodyAsText()
        if (response.status.value !in 200..299) {
            val code =
                runCatching {
                        json
                            .decodeFromString<com.mirabelle.shared.dto.VideoImportErrorDto>(body)
                            .code
                    }
                    .getOrDefault("gateway_unavailable")
            throw VideoImportFailure(code)
        }
        return body
    }

    suspend fun imageSearchStatus(): com.mirabelle.shared.dto.ImageSearchStatusDto {
        val token = serviceToken()
        val response =
            http.get("${gateway.url}/v1/ai/v1/images/status") {
                header(HttpHeaders.Authorization, "Bearer ${token.value}")
            }
        if (response.status.value !in 200..299)
            throw com.mirabelle.server.images.ImageSearchFailure("gateway_unavailable")
        return response.body()
    }

    suspend fun searchImages(
        input: com.mirabelle.shared.dto.ImageSearchRequestDto
    ): com.mirabelle.shared.dto.ImageSearchResultsDto {
        val token = serviceToken()
        val response =
            http.post("${gateway.url}/v1/ai/v1/images/search") {
                header(HttpHeaders.Authorization, "Bearer ${token.value}")
                contentType(ContentType.Application.Json)
                setBody(
                    com.mirabelle.shared.dto.RemoteImageSearchRequestDto(tenant.tenantId, input)
                )
            }
        if (response.status.value !in 200..299) {
            val error =
                runCatching { response.body<com.mirabelle.shared.dto.ImageSearchErrorDto>() }
                    .getOrNull()
            throw com.mirabelle.server.images.ImageSearchFailure(
                error?.error ?: "gateway_unavailable",
                response.status.value,
            )
        }
        return response.body()
    }

    private suspend fun serviceToken(): CachedServiceToken {
        cachedToken
            ?.takeIf { it.expiresAt.isAfter(Instant.now().plusSeconds(15)) }
            ?.let {
                return it
            }
        return try {
            withTimeoutOrNull(SERVICE_TOKEN_TIMEOUT_MS) {
                tokenMutex.withLock {
                    cachedToken?.takeIf { it.expiresAt.isAfter(Instant.now().plusSeconds(15)) }
                        ?: exchangeServiceToken().also { cachedToken = it }
                }
            } ?: throw authenticationUnavailable()
        } catch (_: IOException) {
            currentCoroutineContext().ensureActive()
            throw authenticationUnavailable()
        }
    }

    private fun authenticationUnavailable() =
        WineEnrichmentServiceException(
            HttpStatusCode.ServiceUnavailable,
            "Mirabelle AI authentication is temporarily unavailable.",
        )

    private suspend fun exchangeServiceToken(): CachedServiceToken {
        val response =
            http.post("${gateway.url}/v1/ai/service-token") {
                header(HttpHeaders.Authorization, "Mirabelle-Origin ${tenant.originCredential}")
                contentType(ContentType.Application.Json)
                setBody(
                    RemoteAiServiceTokenRequestDto(
                        tenantId = tenant.tenantId,
                        audience = gateway.audience,
                    )
                )
            }
        if (response.status.value !in 200..299) {
            throw authenticationUnavailable()
        }
        val body = response.body<RemoteAiServiceTokenResponseDto>()
        return CachedServiceToken(body.accessToken, Instant.parse(body.expiresAt))
    }

    private fun mapGatewayStatus(status: HttpStatusCode): HttpStatusCode =
        when (status) {
            HttpStatusCode.PaymentRequired,
            HttpStatusCode.Forbidden -> HttpStatusCode.Forbidden
            HttpStatusCode.TooManyRequests -> HttpStatusCode.TooManyRequests
            HttpStatusCode.BadRequest -> HttpStatusCode.BadRequest
            else -> HttpStatusCode.ServiceUnavailable
        }

    private fun gatewayErrorMessage(code: String?): String =
        when (code) {
            "quota_exhausted" -> "Your monthly AI action quota has been used."
            "access_required" -> "Your account is not currently available for AI actions."
            "rate_limited" -> "Too many AI requests. Please wait and try again."
            "gateway_unavailable" -> "Mirabelle AI is temporarily paused."
            "request_in_progress" -> "This AI request is already in progress."
            else -> "Mirabelle AI is temporarily unavailable."
        }

    private data class CachedServiceToken(val value: String, val expiresAt: Instant)
}
