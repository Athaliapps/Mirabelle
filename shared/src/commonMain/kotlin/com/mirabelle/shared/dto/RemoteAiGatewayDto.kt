package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

const val HOSTING_CONTRACT_VERSION = "v1"

/** Provider-neutral, typed contract between a hosted runtime and a remote AI gateway. */
@Serializable
data class RemoteAiWineEnrichmentRequestDto(
    val tenantId: String,
    val requestId: String,
    val input: WineEnrichmentRequestDto,
)

@Serializable
data class RemoteAiWineEnrichmentResponseDto(
    val result: WineEnrichmentResponseDto,
    val quota: RemoteAiQuotaDto,
)

@Serializable
data class RemoteAiQuotaDto(
    val limit: Int,
    val used: Int,
    val remaining: Int,
    val periodStart: String,
    val periodEnd: String,
)

@Serializable data class RemoteAiServiceTokenRequestDto(val tenantId: String, val audience: String)

@Serializable
data class RemoteAiServiceTokenResponseDto(
    val accessToken: String,
    val tokenType: String = "Bearer",
    val expiresAt: String,
    val scope: String,
)

@Serializable
data class RemoteAiGatewayErrorDto(
    val error: String,
    val retryable: Boolean = false,
    val quota: RemoteAiQuotaDto? = null,
)

@kotlinx.serialization.Serializable
data class RemoteAiCompletionRequestDto(
    val tenantId: String,
    val requestId: String,
    val operation: String,
    val messages: kotlinx.serialization.json.JsonArray,
    val responseFormat: kotlinx.serialization.json.JsonObject,
)

@kotlinx.serialization.Serializable
data class RemoteAiCompletionResponseDto(val content: String, val quota: RemoteAiQuotaDto)
