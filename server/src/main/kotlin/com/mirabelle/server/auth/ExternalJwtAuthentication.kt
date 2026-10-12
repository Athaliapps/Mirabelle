package com.mirabelle.server.auth

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.auth0.jwt.exceptions.JWTVerificationException
import com.auth0.jwt.interfaces.JWTVerifier
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.http.isSuccess
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.auth.Authentication
import io.ktor.server.auth.AuthenticationContext
import io.ktor.server.auth.AuthenticationFailedCause
import io.ktor.server.auth.AuthenticationProvider
import io.ktor.server.auth.jwt.JWTCredential
import io.ktor.server.request.httpMethod
import io.ktor.server.response.respond
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val EXTERNAL_JWT_PROVIDER = "external-jwt"
const val EXTERNAL_SESSION_COOKIE = "__Host-mirabelle_session"
const val EXTERNAL_ORIGIN_CREDENTIAL_HEADER = "X-Mirabelle-Origin-Credential"

data class TenantPrincipal(
    val subject: String,
    val tenantId: String,
    val sessionId: String,
    val tokenId: String,
    val entitlementVersion: Long,
) {
    val pseudonym: String
        get() =
            MessageDigest.getInstance("SHA-256")
                .digest(tenantId.encodeToByteArray())
                .take(6)
                .joinToString("") { "%02x".format(it) }
}

interface ExternalJwksClient {
    suspend fun fetch(url: String): JsonWebKeySetDto
}

class HttpExternalJwksClient(private val httpClient: HttpClient) : ExternalJwksClient {
    override suspend fun fetch(url: String): JsonWebKeySetDto {
        val response =
            httpClient.get(url) { timeout { requestTimeoutMillis = JWKS_REQUEST_TIMEOUT_MILLIS } }
        if (!response.status.isSuccess()) throw JwksHttpFailure(response.status.value)
        return response.body()
    }
}

class ExternalJwtAuthenticator(
    private val config: ServerAuthConfig,
    private val jwksClient: ExternalJwksClient,
    private val clock: () -> Long = ::epochSeconds,
) {
    private val refreshMutex = Mutex()
    @Volatile private var cache: CachedEcKeys? = null
    @Volatile private var lastUnknownKeyRefreshAt = Long.MIN_VALUE
    private val diagnostics = JwksRefreshDiagnostics(clock)
    private var unknownKeyRefreshUnavailable = false
    private var retryRefreshAfter = Long.MIN_VALUE

    fun credentialHeader(call: ApplicationCall): HttpAuthHeader? =
        externalCredentialHeader(call, config.publicBaseUrl, config.externalJwt?.originCredential)

    suspend fun verifier(header: HttpAuthHeader, onUnavailable: () -> Unit = {}): JWTVerifier? =
        runCatching {
                val external = config.externalJwt ?: return null
                val token = header.bearerBlob() ?: return null
                val decoded = JWT.decode(token)
                if (decoded.algorithm != EXPECTED_ALGORITHM || decoded.keyId.isNullOrBlank()) {
                    return null
                }
                val publicKey = signingKey(decoded.keyId) ?: return null
                JWT.require(Algorithm.ECDSA256(publicKey, null))
                    .withIssuer(external.issuer)
                    .withAudience(external.audience)
                    .acceptLeeway(CLOCK_SKEW_SECONDS)
                    .withClaimPresence("sub")
                    .withClaimPresence("tenant_id")
                    .withClaimPresence("sid")
                    .withClaimPresence("jti")
                    .withClaimPresence("iat")
                    .withClaimPresence("nbf")
                    .withClaimPresence("exp")
                    .withClaimPresence("entitlement_version")
                    .build()
            }
            .onFailure {
                if (it is CancellationException) throw it
                if (it is SigningKeysUnavailable) onUnavailable()
            }
            .getOrNull()

    fun principal(credential: JWTCredential): TenantPrincipal? {
        val external = config.externalJwt ?: return null
        val subject = credential.subject.nonBlank() ?: return null
        val tenantId = credential["tenant_id"].nonBlank() ?: return null
        val sessionId = credential["sid"].nonBlank() ?: return null
        val tokenId = credential.jwtId.nonBlank() ?: return null
        val issuedAt = credential.issuedAt?.time?.div(1_000) ?: return null
        val notBefore = credential.notBefore?.time?.div(1_000) ?: return null
        val expiresAt = credential.expiresAt?.time?.div(1_000) ?: return null
        val entitlementVersion =
            credential.payload.getClaim("entitlement_version").asLong()?.takeIf { it >= 0 }
                ?: return null
        val now = clock()

        if (tenantId != external.tenantId) return null
        if (issuedAt > now + CLOCK_SKEW_SECONDS) return null
        if (notBefore > now + CLOCK_SKEW_SECONDS) return null
        if (expiresAt <= issuedAt) return null
        if (expiresAt - issuedAt > MAX_ACCESS_TOKEN_LIFETIME_SECONDS) return null

        return TenantPrincipal(
            subject = subject,
            tenantId = tenantId,
            sessionId = sessionId,
            tokenId = tokenId,
            entitlementVersion = entitlementVersion,
        )
    }

    suspend fun readiness(): Boolean =
        if (config.mode != ServerAuthMode.ExternalJwt) {
            true
        } else {
            try {
                refresh(force = false)?.keys?.isNotEmpty() == true
            } catch (_: SigningKeysUnavailable) {
                false
            }
        }

    private suspend fun signingKey(keyId: String): ECPublicKey? {
        cache
            ?.takeIf { it.expiresAt > clock() }
            ?.keys
            ?.get(keyId)
            ?.let {
                return it
            }
        val current = refresh(force = false)
        current?.keys?.get(keyId)?.let {
            return it
        }
        if (current == null) return null
        return refresh(force = true, observed = current)?.keys?.get(keyId)
    }

    private suspend fun refresh(force: Boolean, observed: CachedEcKeys? = null): CachedEcKeys? =
        refreshMutex.withLock {
            val now = clock()
            if (!force) {
                cache
                    ?.takeIf { it.expiresAt > now }
                    ?.let {
                        return@withLock it
                    }
            } else {
                cache
                    ?.takeIf { it !== observed && it.expiresAt > now }
                    ?.let {
                        return@withLock it
                    }
                if (lastUnknownKeyRefreshAt > now - UNKNOWN_KEY_REFRESH_COOLDOWN_SECONDS) {
                    if (unknownKeyRefreshUnavailable) throw SigningKeysUnavailable()
                    return@withLock cache?.takeIf { it.expiresAt > now }
                }
                lastUnknownKeyRefreshAt = now
            }
            // A batch of previews must share failures too, rather than queue one network
            // timeout per image. Still-valid cached keys above remain usable during the cooldown.
            if (now < retryRefreshAfter) throw SigningKeysUnavailable()
            val external = config.externalJwt ?: return@withLock null
            val started = System.nanoTime()
            fun elapsedMillis() = (System.nanoTime() - started) / 1_000_000
            val keys =
                runCatching { jwksClient.fetch(external.jwksUrl).validEs256Keys() }
                    .getOrElse {
                        if (it is CancellationException) throw it
                        diagnostics.failed(
                            it,
                            elapsedMillis(),
                            cache?.expiresAt?.let { it > now } == true,
                        )
                        if (force) unknownKeyRefreshUnavailable = true
                        retryRefreshAfter = clock() + FAILED_REFRESH_COOLDOWN_SECONDS
                        throw SigningKeysUnavailable()
                    }
            if (keys.isEmpty()) {
                diagnostics.failed(
                    null,
                    elapsedMillis(),
                    cache?.expiresAt?.let { it > now } == true,
                )
                if (force) unknownKeyRefreshUnavailable = true
                retryRefreshAfter = clock() + FAILED_REFRESH_COOLDOWN_SECONDS
                throw SigningKeysUnavailable()
            }
            retryRefreshAfter = Long.MIN_VALUE
            unknownKeyRefreshUnavailable = false
            diagnostics.recovered(elapsedMillis(), keys.size)
            CachedEcKeys(keys = keys, expiresAt = now + JWKS_CACHE_SECONDS).also { cache = it }
        }

    private fun JsonWebKeySetDto.validEs256Keys(): Map<String, ECPublicKey> =
        keys
            .mapNotNull { jwk ->
                val keyId = jwk.kid.nonBlank() ?: return@mapNotNull null
                if (
                    jwk.kty != "EC" ||
                        jwk.crv != "P-256" ||
                        jwk.alg != EXPECTED_ALGORITHM ||
                        (jwk.use != null && jwk.use != "sig") ||
                        jwk.x.isNullOrBlank() ||
                        jwk.y.isNullOrBlank()
                ) {
                    return@mapNotNull null
                }
                runCatching { keyId to jwk.ecPublicKey() }.getOrNull()
            }
            .toMap()

    private fun JsonWebKeyDto.ecPublicKey(): ECPublicKey {
        val xBytes = x!!.base64UrlDecode()
        val yBytes = y!!.base64UrlDecode()
        require(xBytes.size == P256_COORDINATE_BYTES && yBytes.size == P256_COORDINATE_BYTES) {
            "Invalid P-256 coordinate length"
        }
        val parameters =
            AlgorithmParameters.getInstance("EC").apply { init(ECGenParameterSpec("secp256r1")) }
        val point = ECPoint(BigInteger(1, xBytes), BigInteger(1, yBytes))
        return KeyFactory.getInstance("EC")
            .generatePublic(
                ECPublicKeySpec(
                    point,
                    parameters.getParameterSpec(java.security.spec.ECParameterSpec::class.java),
                )
            ) as ECPublicKey
    }

    private data class CachedEcKeys(val keys: Map<String, ECPublicKey>, val expiresAt: Long)

    private companion object {
        const val EXPECTED_ALGORITHM = "ES256"
        const val CLOCK_SKEW_SECONDS = 60L
        const val MAX_ACCESS_TOKEN_LIFETIME_SECONDS = 300L
        const val JWKS_CACHE_SECONDS = 300L
        const val UNKNOWN_KEY_REFRESH_COOLDOWN_SECONDS = 10L
        const val FAILED_REFRESH_COOLDOWN_SECONDS = 10L
        const val P256_COORDINATE_BYTES = 32
    }
}

fun Application.configureExternalJwtAuthentication(authenticator: ExternalJwtAuthenticator) {
    install(Authentication) { register(ExternalJwtAuthenticationProvider(authenticator)) }
}

private class ExternalJwtAuthenticationProvider(
    private val authenticator: ExternalJwtAuthenticator
) : AuthenticationProvider(object : Config(EXTERNAL_JWT_PROVIDER) {}) {
    override suspend fun onAuthenticate(context: AuthenticationContext) {
        val header = authenticator.credentialHeader(context.call)
        var unavailable = false
        val verifier = header?.let { authenticator.verifier(it) { unavailable = true } }
        val principal =
            try {
                header?.bearerBlob()?.let { token ->
                    verifier?.verify(token)?.let { authenticator.principal(JWTCredential(it)) }
                }
            } catch (_: JWTVerificationException) {
                null
            }
        if (principal != null) {
            context.principal(name, principal)
            return
        }
        val cause =
            when {
                unavailable -> AuthenticationFailedCause.Error("Signing keys unavailable")
                header == null -> AuthenticationFailedCause.NoCredentials
                else -> AuthenticationFailedCause.InvalidCredentials
            }
        context.challenge(EXTERNAL_JWT_PROVIDER, cause) { challenge, call ->
            if (unavailable) {
                call.response.headers.append(HttpHeaders.RetryAfter, "10")
                call.respond(
                    HttpStatusCode.ServiceUnavailable,
                    mapOf("error" to "authentication_unavailable"),
                )
            } else {
                call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "invalid_token"))
            }
            challenge.complete()
        }
    }
}

private fun externalCredentialHeader(
    call: ApplicationCall,
    publicBaseUrl: String?,
    expectedOriginCredential: String?,
): HttpAuthHeader? {
    val authorization =
        call.request.headers[HttpHeaders.Authorization]
            ?.trim()
            ?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
            ?.substringAfter(' ')
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { HttpAuthHeader.Single("Bearer", it) }
    val cookie = call.request.cookies[EXTERNAL_SESSION_COOKIE]?.takeIf { it.isNotBlank() }
    if (authorization != null && cookie != null && authorization.bearerBlob() != cookie) {
        return HttpAuthHeader.Single("Bearer", INVALID_CREDENTIAL)
    }
    if (authorization == null && cookie == null) return null
    if (
        !constantTimeEquals(
            call.request.headers[EXTERNAL_ORIGIN_CREDENTIAL_HEADER],
            expectedOriginCredential,
        )
    ) {
        return HttpAuthHeader.Single("Bearer", INVALID_CREDENTIAL)
    }
    if (authorization != null) return authorization
    if (cookie != null && call.request.httpMethod.requiresCsrfOrigin()) {
        val origin = call.request.headers[HttpHeaders.Origin]?.trimEnd('/')
        if (origin == null || origin != publicBaseUrl?.trimEnd('/')) {
            return HttpAuthHeader.Single("Bearer", INVALID_CREDENTIAL)
        }
    }
    return cookie?.let { HttpAuthHeader.Single("Bearer", it) }
}

private fun constantTimeEquals(provided: String?, expected: String?): Boolean {
    if (provided == null || expected == null) return false
    return MessageDigest.isEqual(provided.encodeToByteArray(), expected.encodeToByteArray())
}

private fun HttpMethod.requiresCsrfOrigin(): Boolean =
    this != HttpMethod.Get && this != HttpMethod.Head && this != HttpMethod.Options

private fun HttpAuthHeader.bearerBlob(): String? =
    (this as? HttpAuthHeader.Single)
        ?.takeIf { it.authScheme.equals("Bearer", true) }
        ?.blob
        ?.takeIf { it.isNotBlank() }

private fun String?.nonBlank(): String? = this?.trim()?.takeIf { it.isNotBlank() }

private fun String.base64UrlDecode(): ByteArray = Base64.getUrlDecoder().decode(this)

private const val INVALID_CREDENTIAL = "invalid"
internal const val JWKS_REQUEST_TIMEOUT_MILLIS = 5_000L

// The challenge classification belongs to this call, never to shared authenticator state.
private class SigningKeysUnavailable : Exception("Signing keys unavailable")
