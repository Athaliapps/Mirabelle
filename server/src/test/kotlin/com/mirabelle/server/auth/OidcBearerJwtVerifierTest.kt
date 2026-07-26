package com.mirabelle.server.auth

import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.RSAPublicKey
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.runBlocking

class OidcBearerJwtVerifierTest {
    private val keyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.genKeyPair()
    private val publicKey = keyPair.public as RSAPublicKey
    private val jwk =
        JsonWebKeyDto(
            kid = KeyId,
            kty = "RSA",
            alg = "RS256",
            use = "sig",
            n = publicKey.modulus.unsignedBase64Url(),
            e = publicKey.publicExponent.unsignedBase64Url(),
        )

    @Test
    fun acceptsValidJwtForAllowedSubject() = runBlocking {
        val verifier = verifier(allowedSubjects = setOf(AllowedSubject))
        val user =
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer",
                      "aud": "$Audience",
                      "sub": "$AllowedSubject",
                      "email": "SERVICE@EXAMPLE.COM",
                      "exp": ${epochSeconds() + 600}
                    }
                    """
                )
            )

        assertEquals(AuthenticatedUser(AllowedSubject, "service@example.com"), user)
    }

    @Test
    fun acceptsIssuerWithTrailingSlashFromAuthentik() = runBlocking {
        val verifier = verifier(allowedSubjects = setOf(AllowedSubject))
        val user =
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer/",
                      "aud": "$Audience",
                      "sub": "$AllowedSubject",
                      "exp": ${epochSeconds() + 600}
                    }
                    """
                )
            )

        assertEquals(AuthenticatedUser(AllowedSubject, null), user)
    }

    @Test
    fun emptyAllowedSubjectsDisablesJwtBearerAuth() = runBlocking {
        val verifier = verifier(allowedSubjects = emptySet())

        assertNull(
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer",
                      "aud": "$Audience",
                      "sub": "$AllowedSubject",
                      "exp": ${epochSeconds() + 600}
                    }
                    """
                )
            )
        )
    }

    @Test
    fun rejectsWrongIssuer() = runBlocking {
        val verifier = verifier()

        assertNull(
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "https://wrong.example/application/o/shared",
                      "aud": "$Audience",
                      "sub": "$AllowedSubject",
                      "exp": ${epochSeconds() + 600}
                    }
                    """
                )
            )
        )
    }

    @Test
    fun rejectsWrongAudience() = runBlocking {
        val verifier = verifier()

        assertNull(
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer",
                      "aud": "other-client",
                      "sub": "$AllowedSubject",
                      "exp": ${epochSeconds() + 600}
                    }
                    """
                )
            )
        )
    }

    @Test
    fun rejectsExpiredToken() = runBlocking {
        val verifier = verifier()

        assertNull(
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer",
                      "aud": "$Audience",
                      "sub": "$AllowedSubject",
                      "exp": ${epochSeconds() - 1}
                    }
                    """
                )
            )
        )
    }

    @Test
    fun rejectsFutureNotBeforeToken() = runBlocking {
        val verifier = verifier()

        assertNull(
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer",
                      "aud": "$Audience",
                      "sub": "$AllowedSubject",
                      "nbf": ${epochSeconds() + 600},
                      "exp": ${epochSeconds() + 1200}
                    }
                    """
                )
            )
        )
    }

    @Test
    fun rejectsMalformedToken() = runBlocking { assertNull(verifier().authenticate("not-a-jwt")) }

    @Test
    fun rejectsUnsignedAlgorithm() = runBlocking {
        val verifier = verifier()

        assertNull(
            verifier.authenticate(
                token(
                    claimsJson =
                        """
                        {
                          "iss": "$Issuer",
                          "aud": "$Audience",
                          "sub": "$AllowedSubject",
                          "exp": ${epochSeconds() + 600}
                        }
                        """,
                    headerJson = """{"alg":"none","kid":"$KeyId","typ":"JWT"}""",
                )
            )
        )
    }

    @Test
    fun rejectsInvalidSignature() = runBlocking {
        val verifier = verifier()
        val jwt =
            token(
                """
                {
                  "iss": "$Issuer",
                  "aud": "$Audience",
                  "sub": "$AllowedSubject",
                  "exp": ${epochSeconds() + 600}
                }
                """
            )

        assertNull(verifier.authenticate(jwt.substringBeforeLast('.') + ".invalid"))
    }

    @Test
    fun rejectsMissingSubject() = runBlocking {
        val verifier = verifier()

        assertNull(
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer",
                      "aud": "$Audience",
                      "exp": ${epochSeconds() + 600}
                    }
                    """
                )
            )
        )
    }

    @Test
    fun rejectsUnallowedSubject() = runBlocking {
        val verifier = verifier(allowedSubjects = setOf("different-subject"))

        assertNull(
            verifier.authenticate(
                token(
                    """
                    {
                      "iss": "$Issuer",
                      "aud": "$Audience",
                      "sub": "$AllowedSubject",
                      "exp": ${epochSeconds() + 600}
                    }
                    """
                )
            )
        )
    }

    private fun verifier(
        allowedSubjects: Set<String> = setOf(AllowedSubject)
    ): OidcBearerJwtVerifier =
        OidcBearerJwtVerifier(
            config =
                ServerAuthConfig(
                    mode = ServerAuthMode.Oidc,
                    sessionSecret = "session-secret-with-at-least-32-bytes",
                    sessionTtlSeconds = 3600,
                    cookieSecure = true,
                    publicBaseUrl = "https://mirabelle.example",
                    oidc =
                        OidcAuthConfig(
                            issuer = Issuer,
                            clientId = Audience,
                            clientSecret = "client-secret",
                            redirectUriWeb = "https://mirabelle.example/auth/callback",
                            redirectUriNative = "https://mirabelle.example/auth/callback",
                            allowedSub = "interactive-user-subject",
                            allowedEmail = null,
                            scopes = "openid profile email",
                            jwtAllowedSubjects = allowedSubjects,
                        ),
                ),
            metadataClient = FakeMetadataClient(jwk),
        )

    private fun token(claimsJson: String, headerJson: String = HeaderJson): String {
        val header = headerJson.trimIndent().base64Url()
        val claims = claimsJson.trimIndent().base64Url()
        val signingInput = "$header.$claims"
        val signature =
            Signature.getInstance("SHA256withRSA")
                .apply {
                    initSign(keyPair.private)
                    update(signingInput.toByteArray(Charsets.US_ASCII))
                }
                .sign()
                .base64Url()
        return "$signingInput.$signature"
    }

    private class FakeMetadataClient(private val jwk: JsonWebKeyDto) : OidcJwtMetadataClient {
        override suspend fun discovery(issuer: String): OidcJwtDiscoveryDto =
            OidcJwtDiscoveryDto(jwksUri = "$issuer/jwks")

        override suspend fun jwks(jwksUri: String): JsonWebKeySetDto =
            JsonWebKeySetDto(keys = listOf(jwk))
    }

    private fun String.base64Url(): String = encodeToByteArray().base64Url()

    private fun ByteArray.base64Url(): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(this)

    private fun BigInteger.unsignedBase64Url(): String {
        val bytes = toByteArray()
        val unsigned =
            if (bytes.size > 1 && bytes.first() == 0.toByte()) bytes.drop(1) else bytes.toList()
        return unsigned.toByteArray().base64Url()
    }

    private companion object {
        const val Issuer = "https://authentik.example/application/o/shared"
        const val Audience = "shared-client"
        const val AllowedSubject = "service-subject"
        const val KeyId = "test-key"
        val HeaderJson = """{"alg":"RS256","kid":"$KeyId","typ":"JWT"}"""
    }
}
