package com.mirabelle.server.auth

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.security.spec.RSAPublicKeySpec
import java.util.Base64
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

interface OidcBearerAuthenticator {
    suspend fun authenticate(token: String?): AuthenticatedUser?
}

interface OidcJwtMetadataClient {
    suspend fun discovery(issuer: String): OidcJwtDiscoveryDto

    suspend fun jwks(jwksUri: String): JsonWebKeySetDto
}

class HttpOidcJwtMetadataClient(private val httpClient: HttpClient) : OidcJwtMetadataClient {
    override suspend fun discovery(issuer: String): OidcJwtDiscoveryDto =
        httpClient.get("$issuer/.well-known/openid-configuration").body()

    override suspend fun jwks(jwksUri: String): JsonWebKeySetDto = httpClient.get(jwksUri).body()
}

class OidcBearerJwtVerifier(
    private val config: ServerAuthConfig,
    private val metadataClient: OidcJwtMetadataClient,
) : OidcBearerAuthenticator {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile private var discoveryCache: OidcJwtDiscoveryDto? = null
    @Volatile private var jwksCache: CachedJwks? = null

    override suspend fun authenticate(token: String?): AuthenticatedUser? =
        runCatching { authenticateChecked(token) }.getOrNull()

    private suspend fun authenticateChecked(token: String?): AuthenticatedUser? {
        val oidc = config.oidc ?: return null
        if (oidc.jwtAllowedSubjects.isEmpty() || token.isNullOrBlank()) return null

        val jwt = ParsedJwt.parse(token, json) ?: return null
        val algorithm = jwt.header.claimText("alg") ?: return null
        val signatureAlgorithm = algorithm.signatureAlgorithmName() ?: return null
        val subject = jwt.claims.claimText("sub") ?: return null

        if (subject !in oidc.jwtAllowedSubjects) return null
        if (!jwt.claims.claimText("iss").issuerMatches(oidc.issuer)) return null
        if (oidc.jwtAudience !in jwt.claims.audiences()) return null
        if (!jwt.claims.hasValidTimeWindow()) return null
        if (!verifySignature(jwt, algorithm, signatureAlgorithm)) return null

        return AuthenticatedUser(
            subject = subject,
            email = jwt.claims.claimText("email")?.lowercase(),
        )
    }

    private suspend fun verifySignature(
        jwt: ParsedJwt,
        algorithm: String,
        signatureAlgorithm: String,
    ): Boolean {
        val keyId = jwt.header.claimText("kid")
        val candidates = signingKeys(keyId, algorithm)
        return candidates.any { jwk ->
            runCatching {
                    val publicKey = jwk.rsaPublicKey()
                    val verifier =
                        Signature.getInstance(signatureAlgorithm).apply {
                            initVerify(publicKey)
                            update(jwt.signingInput.toByteArray(Charsets.US_ASCII))
                        }
                    verifier.verify(jwt.signature)
                }
                .getOrDefault(false)
        }
    }

    private suspend fun signingKeys(keyId: String?, algorithm: String): List<JsonWebKeyDto> {
        val cached = jwks(forceRefresh = false).signingKeys(keyId, algorithm)
        if (cached.isNotEmpty() || keyId.isNullOrBlank()) return cached
        return jwks(forceRefresh = true).signingKeys(keyId, algorithm)
    }

    private suspend fun discovery(): OidcJwtDiscoveryDto {
        discoveryCache?.let {
            return it
        }
        val issuer = config.oidc?.issuer ?: error("OIDC auth is not configured")
        return metadataClient.discovery(issuer).also { discoveryCache = it }
    }

    private suspend fun jwks(forceRefresh: Boolean): JsonWebKeySetDto {
        val now = epochSeconds()
        if (!forceRefresh) {
            jwksCache
                ?.takeIf { it.expiresAt > now }
                ?.let {
                    return it.jwks
                }
        }
        val jwks = metadataClient.jwks(discovery().jwksUri)
        jwksCache = CachedJwks(jwks = jwks, expiresAt = now + JwksCacheSeconds)
        return jwks
    }

    private fun JsonWebKeySetDto.signingKeys(
        keyId: String?,
        algorithm: String,
    ): List<JsonWebKeyDto> =
        keys.filter { jwk ->
            jwk.kty == "RSA" &&
                !jwk.n.isNullOrBlank() &&
                !jwk.e.isNullOrBlank() &&
                (jwk.use == null || jwk.use == "sig") &&
                (jwk.alg == null || jwk.alg == algorithm) &&
                (keyId.isNullOrBlank() || jwk.kid == keyId)
        }

    private fun JsonWebKeyDto.rsaPublicKey(): RSAPublicKey {
        val modulus = BigInteger(1, n!!.base64UrlDecode())
        val exponent = BigInteger(1, e!!.base64UrlDecode())
        val spec = RSAPublicKeySpec(modulus, exponent)
        return KeyFactory.getInstance("RSA").generatePublic(spec) as RSAPublicKey
    }

    private fun String.signatureAlgorithmName(): String? =
        when (this) {
            "RS256" -> "SHA256withRSA"
            "RS384" -> "SHA384withRSA"
            "RS512" -> "SHA512withRSA"
            else -> null
        }

    private fun JsonObject.hasValidTimeWindow(): Boolean {
        val now = epochSeconds()
        val expiresAt = longClaim("exp") ?: return false
        val notBefore = longClaim("nbf")
        return expiresAt > now && (notBefore == null || notBefore <= now)
    }

    private fun JsonObject.audiences(): Set<String> {
        val audience = this["aud"] ?: return emptySet()
        return runCatching { audience.jsonArray.mapNotNull { it.jsonPrimitive.contentOrNull } }
            .getOrElse { listOfNotNull(audience.jsonPrimitive.contentOrNull) }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()
    }

    private fun JsonObject.claimText(name: String): String? =
        get(name)?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotBlank() }

    private fun JsonObject.longClaim(name: String): Long? = get(name)?.jsonPrimitive?.longOrNull

    private fun String?.issuerMatches(configuredIssuer: String): Boolean =
        this?.trimEnd('/') == configuredIssuer.trimEnd('/')

    private fun String.base64UrlDecode(): ByteArray = Base64.getUrlDecoder().decode(this)

    private data class ParsedJwt(
        val header: JsonObject,
        val claims: JsonObject,
        val signingInput: String,
        val signature: ByteArray,
    ) {
        companion object {
            fun parse(token: String, json: Json): ParsedJwt? {
                val parts = token.split('.')
                if (parts.size != 3 || parts.any { it.isBlank() }) return null
                val header =
                    json.decodeJsonObject(parts[0].base64UrlDecode().decodeToString())
                        ?: return null
                val claims =
                    json.decodeJsonObject(parts[1].base64UrlDecode().decodeToString())
                        ?: return null
                return ParsedJwt(
                    header = header,
                    claims = claims,
                    signingInput = "${parts[0]}.${parts[1]}",
                    signature = parts[2].base64UrlDecode(),
                )
            }

            private fun Json.decodeJsonObject(value: String): JsonObject? =
                runCatching { parseToJsonElement(value) as? JsonObject }.getOrNull()

            private fun String.base64UrlDecode(): ByteArray = Base64.getUrlDecoder().decode(this)
        }
    }

    private data class CachedJwks(val jwks: JsonWebKeySetDto, val expiresAt: Long)

    private companion object {
        const val JwksCacheSeconds = 300L
    }
}

@Serializable data class OidcJwtDiscoveryDto(@SerialName("jwks_uri") val jwksUri: String)

@Serializable data class JsonWebKeySetDto(val keys: List<JsonWebKeyDto> = emptyList())

@Serializable
data class JsonWebKeyDto(
    val kid: String? = null,
    val kty: String? = null,
    val alg: String? = null,
    val use: String? = null,
    val n: String? = null,
    val e: String? = null,
    val crv: String? = null,
    val x: String? = null,
    val y: String? = null,
)
