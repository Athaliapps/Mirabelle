package com.mirabelle.shared.auth

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class TokenRequest(
    @SerialName("grant_type") val grantType: String,
    @SerialName("client_id") val clientId: String,
    @SerialName("redirect_uri") val redirectUri: String? = null,
    val code: String? = null,
    @SerialName("code_verifier") val codeVerifier: String? = null,
    @SerialName("refresh_token") val refreshToken: String? = null,
    @SerialName("device_label") val deviceLabel: String? = null,
)

@Serializable
private data class TokenResponse(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String,
    @SerialName("expires_in") val expiresIn: Long,
    @SerialName("user_id") val userId: String,
    @SerialName("tenant_id") val tenantId: String,
    @SerialName("tenant_state") val tenantState: String,
)

@Serializable private data class OAuthError(val error: String = "service_unavailable")

@Serializable private data class RevokeRequest(val token: String)

/** Dedicated client without API credentials or redirects; JSON is the hosted public contract. */
class KtorHostedOAuthApi(
    private val client: HttpClient,
    private val config: HostedAuthConfig,
    private val now: () -> Long,
) : HostedOAuthApi {
    override suspend fun prepareGrant() {
        // /health is answered by the edge itself. The public login page reaches the identity
        // service and can safely be retried while its Machine/database wakes from sleep.
        repeat(3) { attempt ->
            try {
                val response = client.get("${config.identityOrigin}/login")
                if (response.status.value == 200) return
                if (response.status.value !in setOf(502, 503, 504)) {
                    throw HostedAuthFailure("service_unavailable")
                }
            } catch (failure: Exception) {
                if (failure is CancellationException || failure is HostedAuthFailure) throw failure
            }
            if (attempt < 2) delay(1_000L * (attempt + 1))
        }
        throw HostedAuthFailure("service_unavailable")
    }

    override suspend fun exchange(code: String, verifier: String): HostedTokens =
        grant(
            TokenRequest(
                "authorization_code",
                config.clientId,
                config.redirectUri,
                code,
                verifier,
                deviceLabel = "Mirabelle Android",
            )
        )

    override suspend fun refresh(token: String): HostedTokens =
        grant(TokenRequest("refresh_token", config.clientId, refreshToken = token))

    private suspend fun grant(request: TokenRequest): HostedTokens {
        val response =
            client.post("${config.identityOrigin}/v1/oauth/token") {
                contentType(ContentType.Application.Json)
                setBody(request)
            }
        if (response.status.value !in 200..299) {
            val code =
                runCatching { response.body<OAuthError>().error }
                    .getOrDefault("service_unavailable")
            throw HostedAuthFailure(code)
        }
        val grant = response.body<TokenResponse>()
        require(
            grant.tokenType == "Bearer" &&
                grant.expiresIn in 1..86400 &&
                grant.refreshToken.isNotBlank()
        )
        require(grant.userId.isNotBlank() && grant.tenantId.isNotBlank())
        return HostedTokens(
            grant.accessToken,
            grant.refreshToken,
            now() + grant.expiresIn * 1000,
            grant.userId,
            grant.tenantId,
            grant.tenantState,
        )
    }

    override suspend fun revoke(token: String) {
        val response =
            client.post("${config.identityOrigin}/v1/oauth/revoke") {
                contentType(ContentType.Application.Json)
                setBody(RevokeRequest(token))
            }
        if (response.status.value !in 200..299) throw HostedAuthFailure("service_unavailable")
    }
}
