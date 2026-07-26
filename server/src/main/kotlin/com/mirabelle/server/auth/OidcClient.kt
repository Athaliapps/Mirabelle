package com.mirabelle.server.auth

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.http.parameters
import java.net.URLEncoder
import java.util.Base64
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

data class OidcUserClaims(val subject: String, val email: String?)

class OidcClient(private val config: ServerAuthConfig, private val httpClient: HttpClient) {
    private val json = Json { ignoreUnknownKeys = true }
    private var discovery: OidcDiscoveryDto? = null

    fun authorizationUrl(state: String, redirectUri: String): String {
        val oidc = requireOidc()
        val discovery = discovery ?: OidcDiscoveryDto.authorizationOnly(oidc.issuer)
        return buildString {
            append(discovery.authorizationEndpoint)
            append(if ('?' in discovery.authorizationEndpoint) '&' else '?')
            append("response_type=code")
            append("&client_id=${oidc.clientId.urlEncode()}")
            append("&redirect_uri=${redirectUri.urlEncode()}")
            append("&scope=${oidc.scopes.urlEncode()}")
            append("&state=${state.urlEncode()}")
        }
    }

    suspend fun primeDiscovery() {
        discovery()
    }

    suspend fun authenticate(code: String, redirectUri: String): OidcUserClaims {
        val oidc = requireOidc()
        val discovery = discovery()
        val token =
            httpClient
                .submitForm(
                    url = discovery.tokenEndpoint,
                    formParameters =
                        parameters {
                            append("grant_type", "authorization_code")
                            append("client_id", oidc.clientId)
                            append("client_secret", oidc.clientSecret)
                            append("code", code)
                            append("redirect_uri", redirectUri)
                        },
                )
                .body<OidcTokenResponseDto>()
        val claims = userClaims(discovery, token)
        val email = claims.email?.lowercase()
        val allowed =
            oidc.allowedSub?.let { it == claims.subject } == true ||
                oidc.allowedEmail?.let { it == email } == true
        require(allowed) { "OIDC user is not allowed" }
        return claims
    }

    private suspend fun userClaims(
        discovery: OidcDiscoveryDto,
        token: OidcTokenResponseDto,
    ): OidcUserClaims {
        if (!token.accessToken.isNullOrBlank() && !discovery.userinfoEndpoint.isNullOrBlank()) {
            val userinfo =
                runCatching {
                        httpClient
                            .get(discovery.userinfoEndpoint) { bearerAuth(token.accessToken) }
                            .body<JsonObject>()
                    }
                    .getOrNull()
            val subject = userinfo?.claimText("sub")
            if (!subject.isNullOrBlank()) {
                return OidcUserClaims(subject = subject, email = userinfo.claimText("email"))
            }
        }
        val idTokenClaims =
            token.idToken?.let(::decodeJwtPayload)
                ?: throw IllegalArgumentException("OIDC provider did not return user claims")
        validateIdToken(idTokenClaims)
        val subject =
            idTokenClaims.claimText("sub")
                ?: throw IllegalArgumentException("OIDC id_token is missing sub")
        return OidcUserClaims(subject = subject, email = idTokenClaims.claimText("email"))
    }

    private fun validateIdToken(claims: JsonObject) {
        val oidc = requireOidc()
        require(claims.claimText("iss") == oidc.issuer) { "OIDC issuer mismatch" }
        val audience =
            claims["aud"]
                ?.let { value ->
                    runCatching { value.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }
                        .getOrElse { listOfNotNull(value.jsonPrimitive.contentOrNull) }
                }
                .orEmpty()
        require(oidc.clientId in audience) { "OIDC audience mismatch" }
    }

    private suspend fun discovery(): OidcDiscoveryDto {
        discovery?.let {
            return it
        }
        val oidc = requireOidc()
        return httpClient
            .get("${oidc.issuer}/.well-known/openid-configuration")
            .body<OidcDiscoveryDto>()
            .also { discovery = it }
    }

    private fun requireOidc(): OidcAuthConfig =
        config.oidc ?: throw IllegalStateException("OIDC auth is not configured")

    private fun decodeJwtPayload(token: String): JsonObject {
        val payload =
            token.split('.').getOrNull(1) ?: throw IllegalArgumentException("Malformed JWT")
        val decoded = Base64.getUrlDecoder().decode(payload).decodeToString()
        return json.parseToJsonElement(decoded) as? JsonObject
            ?: throw IllegalArgumentException("Malformed JWT payload")
    }

    private fun String.urlEncode(): String = URLEncoder.encode(this, Charsets.UTF_8.name())
}

@Serializable
private data class OidcDiscoveryDto(
    @SerialName("authorization_endpoint") val authorizationEndpoint: String,
    @SerialName("token_endpoint") val tokenEndpoint: String = "",
    @SerialName("userinfo_endpoint") val userinfoEndpoint: String? = null,
) {
    companion object {
        fun authorizationOnly(issuer: String): OidcDiscoveryDto =
            OidcDiscoveryDto(authorizationEndpoint = "$issuer/authorize")
    }
}

@Serializable
private data class OidcTokenResponseDto(
    @SerialName("access_token") val accessToken: String? = null,
    @SerialName("id_token") val idToken: String? = null,
)

private fun JsonObject.claimText(name: String): String? =
    get(name)?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }
