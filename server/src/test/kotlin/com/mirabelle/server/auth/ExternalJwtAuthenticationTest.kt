package com.mirabelle.server.auth

import ch.qos.logback.classic.Logger
import ch.qos.logback.classic.spi.ILoggingEvent
import ch.qos.logback.core.read.ListAppender
import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import com.mirabelle.server.plugins.configureSerialization
import com.mirabelle.server.routes.externalAuthRoutes
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.cookie
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.auth.HttpAuthHeader
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.auth.authenticate
import io.ktor.server.auth.principal
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.math.BigInteger
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.slf4j.LoggerFactory

class ExternalJwtAuthenticationTest {
    private val keyPair = ecKeyPair()
    private val rotatedKeyPair = ecKeyPair()
    private val now: Long
        get() = epochSeconds()

    @Test
    fun bearerAndSecureCookieProduceTheSameTenantPrincipal() = testApplication {
        val authenticator = authenticator(FakeJwksClient(jwk(KeyId, keyPair)))
        application { testExternalAuth(authenticator) }
        val token = token()

        val bearer =
            client.get("/protected") {
                originCredential()
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        val cookie =
            client.get("/protected") {
                originCredential()
                cookie(EXTERNAL_SESSION_COOKIE, token)
            }

        assertEquals(HttpStatusCode.OK, bearer.status)
        assertEquals(bearer.bodyAsText(), cookie.bodyAsText())
        assertEquals("$Subject:$TenantId:$SessionId:7", bearer.bodyAsText())
    }

    @Test
    fun rejectsCrossTenantAndConflictingCredentials() = testApplication {
        val authenticator = authenticator(FakeJwksClient(jwk(KeyId, keyPair)))
        application { testExternalAuth(authenticator) }
        val valid = token()
        val otherTenant = token(tenantId = OtherTenantId)

        assertEquals(
            HttpStatusCode.Unauthorized,
            client
                .get("/protected") {
                    originCredential()
                    header(HttpHeaders.Authorization, "Bearer $otherTenant")
                }
                .status,
        )
        assertEquals(
            HttpStatusCode.Unauthorized,
            client
                .get("/protected") {
                    originCredential()
                    header(HttpHeaders.Authorization, "Bearer $valid")
                    cookie(EXTERNAL_SESSION_COOKIE, otherTenant)
                }
                .status,
        )
    }

    @Test
    fun rejectsValidJwtWhenEdgeOriginCredentialIsMissingOrWrong() = testApplication {
        val authenticator = authenticator(FakeJwksClient(jwk(KeyId, keyPair)))
        application { testExternalAuth(authenticator) }
        val token = token()

        val missing =
            client.get("/protected") { header(HttpHeaders.Authorization, "Bearer $token") }
        val wrong =
            client.get("/protected") {
                originCredential("wrong-origin-credential-at-least-32-bytes")
                header(HttpHeaders.Authorization, "Bearer $token")
            }
        val accepted =
            client.get("/protected") {
                originCredential()
                header(HttpHeaders.Authorization, "Bearer $token")
            }

        assertEquals(HttpStatusCode.Unauthorized, missing.status)
        assertEquals(HttpStatusCode.Unauthorized, wrong.status)
        assertEquals(HttpStatusCode.OK, accepted.status)
    }

    @Test
    fun cookieMutationsRequireExactPublicOriginButBearerMutationsDoNot() = testApplication {
        val authenticator = authenticator(FakeJwksClient(jwk(KeyId, keyPair)))
        application { testExternalAuth(authenticator) }
        val token = token()

        val missingOrigin =
            client.post("/protected") {
                originCredential()
                cookie(EXTERNAL_SESSION_COOKIE, token)
            }
        val wrongOrigin =
            client.post("/protected") {
                originCredential()
                cookie(EXTERNAL_SESSION_COOKIE, token)
                header(HttpHeaders.Origin, "https://wrong.mirabelle.test")
            }
        val correctOrigin =
            client.post("/protected") {
                originCredential()
                cookie(EXTERNAL_SESSION_COOKIE, token)
                header(HttpHeaders.Origin, "https://tenant.mirabelle.test")
            }
        val bearer =
            client.post("/protected") {
                originCredential()
                header(HttpHeaders.Authorization, "Bearer $token")
            }

        assertEquals(HttpStatusCode.Unauthorized, missingOrigin.status)
        assertEquals(HttpStatusCode.Unauthorized, wrongOrigin.status)
        assertEquals(HttpStatusCode.OK, correctOrigin.status)
        assertEquals(HttpStatusCode.OK, bearer.status)
    }

    @Test
    fun rejectsWrongIssuerAudienceSignatureAlgorithmAndTimes() = testApplication {
        val authenticator = authenticator(FakeJwksClient(jwk(KeyId, keyPair)))
        application { testExternalAuth(authenticator) }
        val tokens =
            listOf(
                token(issuer = "https://wrong.mirabelle.test"),
                token(audience = "wrong-audience"),
                token(signingKey = rotatedKeyPair),
                token(issuedAt = now - 500, expiresAt = now + 200),
                token(notBefore = now + 120),
                token(expiresAt = now - 61),
                JWT.create()
                    .withKeyId(KeyId)
                    .withIssuer(Issuer)
                    .withAudience(Audience)
                    .withSubject(Subject)
                    .withExpiresAt(Date((now + 300) * 1_000))
                    .sign(Algorithm.HMAC256("not-an-ec-key")),
            )

        tokens.forEach { candidate ->
            assertEquals(
                HttpStatusCode.Unauthorized,
                client
                    .get("/protected") {
                        originCredential()
                        header(HttpHeaders.Authorization, "Bearer $candidate")
                    }
                    .status,
            )
        }
    }

    @Test
    fun rejectsMissingRequiredClaimsAndNegativeEntitlementVersion() = testApplication {
        val authenticator = authenticator(FakeJwksClient(jwk(KeyId, keyPair)))
        application { testExternalAuth(authenticator) }
        val missingSession = token(sessionId = null)
        val invalidEntitlement = token(entitlementVersion = -1)

        listOf(missingSession, invalidEntitlement).forEach { candidate ->
            assertEquals(
                HttpStatusCode.Unauthorized,
                client
                    .get("/protected") {
                        originCredential()
                        header(HttpHeaders.Authorization, "Bearer $candidate")
                    }
                    .status,
            )
        }
    }

    @Test
    fun externalSessionIsOptionalAndLocalLoginOperationsAreStableUnsupported() =
        assertExternalSessionAccountManagement(enabled = true)

    @Test
    fun authenticatedExternalSessionOmitsAccountManagementWhenDisabled() =
        assertExternalSessionAccountManagement(enabled = false)

    private fun assertExternalSessionAccountManagement(enabled: Boolean) = testApplication {
        val config =
            config()
                .copy(
                    accountManagementEnabled = enabled,
                    accountManagementUrl = "https://accounts.hosting.test/account",
                )
        val authenticator = authenticator(FakeJwksClient(jwk(KeyId, keyPair)))
        val upstreamClient = HttpClient(OkHttp)
        val authService =
            AuthService(
                config = config,
                sessionDao = AuthSessionDao(config),
                oidcClient = OidcClient(config, upstreamClient),
                oidcBearerAuthenticator = RejectingOidcBearerAuthenticator,
                externalJwtAuthenticator = authenticator,
            )
        application {
            configureSerialization()
            configureExternalJwtAuthentication(authenticator)
            routing { externalAuthRoutes(authService) }
        }

        val anonymousSession = client.get("/auth/session")
        val authenticatedSession =
            client.get("/auth/session") {
                originCredential()
                header(HttpHeaders.Authorization, "Bearer ${token()}")
            }
        val login = client.get("/auth/login")

        assertEquals(HttpStatusCode.OK, anonymousSession.status)
        assertEquals(
            false,
            Json.parseToJsonElement(anonymousSession.bodyAsText())
                .jsonObject["authenticated"]!!
                .jsonPrimitive
                .boolean,
        )
        assertEquals(HttpStatusCode.OK, authenticatedSession.status)
        assertEquals(
            true,
            Json.parseToJsonElement(authenticatedSession.bodyAsText())
                .jsonObject["authenticated"]!!
                .jsonPrimitive
                .boolean,
        )
        assertNull(
            Json.parseToJsonElement(anonymousSession.bodyAsText())
                .jsonObject["accountManagementUrl"]
                ?.jsonPrimitive
                ?.contentOrNull
        )
        assertEquals(
            if (enabled) "https://accounts.hosting.test/account" else null,
            Json.parseToJsonElement(authenticatedSession.bodyAsText())
                .jsonObject["accountManagementUrl"]
                ?.jsonPrimitive
                ?.contentOrNull,
        )
        assertEquals(HttpStatusCode.Conflict, login.status)
        assertEquals(
            "unsupported_auth_operation",
            Json.parseToJsonElement(login.bodyAsText()).jsonObject["error"]!!.jsonPrimitive.content,
        )
        upstreamClient.close()
    }

    @Test
    fun unknownKeyRefreshesTheJwksOnceForRotation() = runBlocking {
        val client = FakeJwksClient(jwk(KeyId, keyPair))
        val authenticator = authenticator(client)
        val first = HttpAuthHeader.Single("Bearer", token())

        assertNotNull(authenticator.verifier(first))
        client.keySet = jwk(RotatedKeyId, rotatedKeyPair)
        val rotated =
            HttpAuthHeader.Single(
                "Bearer",
                token(keyId = RotatedKeyId, signingKey = rotatedKeyPair),
            )

        assertNotNull(authenticator.verifier(rotated))
        assertEquals(2, client.fetchCount.get())
    }

    @Test
    fun refreshDiagnosticsAreBoundedSanitizedAndRecoverWithoutAcceptingExpiredKeys() = runBlocking {
        var clock = now
        var mode = "http"
        val sensitive = "DO_NOT_LOG_provider_body_or_credentials"
        val logger = LoggerFactory.getLogger(ExternalJwtAuthenticator::class.java) as Logger
        val appender = ListAppender<ILoggingEvent>().apply { start() }
        logger.addAppender(appender)
        val http =
            HttpClient(
                MockEngine {
                    when (mode) {
                        "tls" -> throw javax.net.ssl.SSLException(sensitive)
                        "dns" -> throw java.net.UnknownHostException(sensitive)
                        "timeout" -> throw java.net.SocketTimeoutException(sensitive)
                        "network" -> throw java.io.IOException(sensitive)
                    }
                    respond(
                        when (mode) {
                            "malformed" -> sensitive
                            "empty" -> "{\"keys\":[]}"
                            else ->
                                Json.encodeToString(
                                    JsonWebKeySetDto.serializer(),
                                    jwk(KeyId, keyPair),
                                )
                        },
                        if (mode == "http") HttpStatusCode.ServiceUnavailable
                        else HttpStatusCode.OK,
                        headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                }
            ) {
                install(ContentNegotiation) { json() }
            }
        try {
            val auth = ExternalJwtAuthenticator(config(), HttpExternalJwksClient(http)) { clock }
            val header = HttpAuthHeader.Single("Bearer", token())
            // Even a valid key body from a failed HTTP response must not establish trust.
            repeat(3) {
                assertFalse(auth.readiness())
                clock += 10
            }
            assertEquals(1, appender.list.count { it.level.toString() == "WARN" })
            assertTrue(
                appender.list.single().formattedMessage.contains("category=http http_status=503")
            )

            mode = "good"
            clock += 10
            assertTrue(auth.readiness())
            assertNotNull(auth.verifier(header))
            assertTrue(appender.list.last().formattedMessage.contains("jwks_refresh_recovered"))
            assertTrue(appender.list.last().formattedMessage.contains("suppressed=2"))

            // An unknown-key refresh failure preserves only still-valid cached keys.
            clock += 31
            mode = "http"
            assertNull(auth.verifier(HttpAuthHeader.Single("Bearer", token(keyId = RotatedKeyId))))
            assertTrue(appender.list.last().formattedMessage.contains("cache_usable=true"))
            assertNotNull(auth.verifier(header))

            clock += 301
            for ((failure, category) in
                listOf(
                    "malformed" to "invalid_payload",
                    "tls" to "tls",
                    "dns" to "dns",
                    "timeout" to "timeout",
                    "network" to "network",
                    "empty" to "no_usable_keys",
                )) {
                mode = failure
                clock += 31
                assertFalse(auth.readiness())
                assertTrue(appender.list.last().formattedMessage.contains("category=$category"))
                assertTrue(appender.list.last().formattedMessage.contains("cache_usable=false"))
                assertNull(auth.verifier(header))
            }
            mode = "good"
            clock += 10
            assertTrue(auth.readiness())
            assertNotNull(auth.verifier(header))
            assertTrue(appender.list.last().formattedMessage.contains("jwks_refresh_recovered"))
            val messages = appender.list.joinToString("\n") { it.formattedMessage }
            assertFalse(messages.contains(sensitive))
            assertFalse(messages.contains("https://"))
            assertFalse(messages.contains(OriginCredential))
            assertFalse(messages.contains(token()))
            assertTrue(appender.list.all { it.throwableProxy == null })
        } finally {
            http.close()
            logger.detachAppender(appender)
            appender.stop()
        }
    }

    @Test
    fun expiredCacheFailsClosedWhenJwksCannotBeRefreshed() = runBlocking {
        var clock = now
        val client = FakeJwksClient(jwk(KeyId, keyPair))
        val authenticator = ExternalJwtAuthenticator(config(), client) { clock }
        val header = HttpAuthHeader.Single("Bearer", token())

        assertNotNull(authenticator.verifier(header))
        clock += 301
        client.failure = true

        assertNull(authenticator.verifier(header))
    }

    @Test
    fun signingKeyOutagesAreRetryablePerRequestWithoutGrantingAccess() = testApplication {
        var currentTime = now
        var unavailable = true
        val source =
            object : ExternalJwksClient {
                override suspend fun fetch(url: String): JsonWebKeySetDto {
                    if (unavailable)
                        throw java.net.SocketTimeoutException("private upstream detail")
                    return jwk(KeyId, keyPair)
                }
            }
        val authenticator = ExternalJwtAuthenticator(config(), source) { currentTime }
        application { testExternalAuth(authenticator) }
        val valid = token()
        suspend fun request(value: String = valid, origin: String = OriginCredential) =
            client.get("/protected") {
                originCredential(origin)
                header(HttpHeaders.Authorization, "Bearer $value")
            }
        fun assertUnavailable(response: io.ktor.client.statement.HttpResponse) {
            assertEquals(HttpStatusCode.ServiceUnavailable, response.status)
            assertEquals("10", response.headers[HttpHeaders.RetryAfter])
        }

        val cold = request()
        assertUnavailable(cold)
        assertEquals(
            kotlinx.serialization.json.Json.parseToJsonElement(
                "{\"error\":\"authentication_unavailable\"}"
            ),
            kotlinx.serialization.json.Json.parseToJsonElement(cold.bodyAsText()),
        )
        // The previous request's outage cannot turn missing/invalid credentials into an outage.
        assertEquals(HttpStatusCode.Unauthorized, client.get("/protected").status)
        assertEquals(HttpStatusCode.Unauthorized, request("not-a-jwt").status)
        assertEquals(HttpStatusCode.Unauthorized, request(origin = "wrong-origin").status)

        unavailable = false
        currentTime += 10
        assertEquals(HttpStatusCode.OK, request().status)
        assertEquals(
            HttpStatusCode.Unauthorized,
            request(token(signingKey = rotatedKeyPair)).status,
        )
        assertEquals(HttpStatusCode.Unauthorized, request(token(tenantId = OtherTenantId)).status)
        // A failed rotation lookup does not poison usable cached keys for other requests.
        unavailable = true
        val unknown = token(keyId = RotatedKeyId, signingKey = rotatedKeyPair)
        assertUnavailable(request(unknown))
        assertUnavailable(request(unknown)) // cooldown preserves the unavailable classification
        assertEquals(HttpStatusCode.OK, request().status)
        currentTime += 301
        assertUnavailable(request()) // expired keys are never accepted during the outage
        unavailable = false
        currentTime += 10
        assertEquals(HttpStatusCode.OK, request().status)
        assertEquals(HttpStatusCode.Unauthorized, request(unknown).status)
    }

    @Test
    fun concurrentColdRequestsShareOneJwksFetch() = runBlocking {
        val client = FakeJwksClient(jwk(KeyId, keyPair), delayMillis = 25)
        val authenticator = authenticator(client)
        val header = HttpAuthHeader.Single("Bearer", token())

        val verifiers = (1..20).map { async { authenticator.verifier(header) } }.awaitAll()

        assertEquals(20, verifiers.count { it != null })
        assertEquals(1, client.fetchCount.get())
    }

    @Test
    fun concurrentFailedRefreshesShareOneTimeoutAndRecoverAfterCooldown() = runBlocking {
        var clock = now
        val client = FakeJwksClient(jwk(KeyId, keyPair), delayMillis = 25)
        client.failure = true
        val authenticator = ExternalJwtAuthenticator(config(), client) { clock }
        val header = HttpAuthHeader.Single("Bearer", token())
        val unavailable = AtomicInteger()

        val results =
            (1..100)
                .map { async { authenticator.verifier(header) { unavailable.incrementAndGet() } } }
                .awaitAll()

        assertTrue(results.all { it == null })
        assertEquals(100, unavailable.get())
        assertEquals(1, client.fetchCount.get())
        client.failure = false
        assertNull(authenticator.verifier(header))
        clock += 10
        assertNotNull(authenticator.verifier(header))
        assertEquals(2, client.fetchCount.get())
    }

    @Test
    fun concurrentUnknownKeyRotationSharesOneForcedRefresh() = runBlocking {
        val client = FakeJwksClient(jwk(KeyId, keyPair), delayMillis = 25)
        val authenticator = authenticator(client)
        assertNotNull(authenticator.verifier(HttpAuthHeader.Single("Bearer", token())))
        client.keySet = jwk(RotatedKeyId, rotatedKeyPair)
        val rotated =
            HttpAuthHeader.Single(
                "Bearer",
                token(keyId = RotatedKeyId, signingKey = rotatedKeyPair),
            )

        val verifiers = (1..20).map { async { authenticator.verifier(rotated) } }.awaitAll()

        assertEquals(20, verifiers.count { it != null })
        assertEquals(2, client.fetchCount.get())
    }

    private fun io.ktor.server.application.Application.testExternalAuth(
        authenticator: ExternalJwtAuthenticator
    ) {
        configureSerialization()
        configureExternalJwtAuthentication(authenticator)
        routing {
            authenticate(EXTERNAL_JWT_PROVIDER) {
                get("/protected") {
                    val principal = assertNotNull(call.principal<TenantPrincipal>())
                    call.respondText(
                        "${principal.subject}:${principal.tenantId}:${principal.sessionId}:${principal.entitlementVersion}"
                    )
                }
                post("/protected") { call.respondText("ok") }
            }
        }
    }

    private fun authenticator(client: ExternalJwksClient): ExternalJwtAuthenticator =
        ExternalJwtAuthenticator(config(), client) { now }

    private fun config(): ServerAuthConfig =
        ServerAuthConfig(
            mode = ServerAuthMode.ExternalJwt,
            sessionSecret = null,
            sessionTtlSeconds = 600,
            cookieSecure = true,
            publicBaseUrl = "https://tenant.mirabelle.test",
            externalJwt =
                ExternalJwtAuthConfig(
                    tenantId = TenantId,
                    issuer = Issuer,
                    audience = Audience,
                    jwksUrl = "https://identity.hosting.test/jwks",
                    originCredential = OriginCredential,
                ),
        )

    private fun HttpRequestBuilder.originCredential(value: String = OriginCredential) {
        header(EXTERNAL_ORIGIN_CREDENTIAL_HEADER, value)
    }

    private fun token(
        tenantId: String = TenantId,
        issuer: String = Issuer,
        audience: String = Audience,
        sessionId: String? = SessionId,
        entitlementVersion: Long = 7,
        issuedAt: Long = now - 5,
        notBefore: Long = now - 5,
        expiresAt: Long = now + 295,
        keyId: String = KeyId,
        signingKey: KeyPair = keyPair,
    ): String {
        val builder =
            JWT.create()
                .withKeyId(keyId)
                .withIssuer(issuer)
                .withAudience(audience)
                .withSubject(Subject)
                .withJWTId(TokenId)
                .withClaim("tenant_id", tenantId)
                .withClaim("entitlement_version", entitlementVersion)
                .withIssuedAt(Date(issuedAt * 1_000))
                .withNotBefore(Date(notBefore * 1_000))
                .withExpiresAt(Date(expiresAt * 1_000))
        sessionId?.let { builder.withClaim("sid", it) }
        return builder.sign(Algorithm.ECDSA256(null, signingKey.private as ECPrivateKey))
    }

    private fun jwk(keyId: String, pair: KeyPair): JsonWebKeySetDto {
        val publicKey = pair.public as ECPublicKey
        return JsonWebKeySetDto(
            keys =
                listOf(
                    JsonWebKeyDto(
                        kid = keyId,
                        kty = "EC",
                        alg = "ES256",
                        use = "sig",
                        crv = "P-256",
                        x = publicKey.w.affineX.fixedUnsigned(32).base64Url(),
                        y = publicKey.w.affineY.fixedUnsigned(32).base64Url(),
                    )
                )
        )
    }

    private class FakeJwksClient(var keySet: JsonWebKeySetDto, private val delayMillis: Long = 0) :
        ExternalJwksClient {
        val fetchCount = AtomicInteger()
        var failure = false

        override suspend fun fetch(url: String): JsonWebKeySetDto {
            fetchCount.incrementAndGet()
            if (delayMillis > 0) delay(delayMillis)
            if (failure) error("temporary JWKS failure")
            return keySet
        }
    }

    private object RejectingOidcBearerAuthenticator : OidcBearerAuthenticator {
        override suspend fun authenticate(token: String?): AuthenticatedUser? = null
    }

    private fun BigInteger.fixedUnsigned(size: Int): ByteArray {
        val raw =
            toByteArray().let {
                if (it.size > size) it.copyOfRange(it.size - size, it.size) else it
            }
        return ByteArray(size - raw.size) + raw
    }

    private fun ByteArray.base64Url(): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(this)

    private fun ecKeyPair(): KeyPair =
        KeyPairGenerator.getInstance("EC")
            .apply { initialize(ECGenParameterSpec("secp256r1")) }
            .generateKeyPair()

    private companion object {
        const val TenantId = "018f3b3f-47ca-7f89-88aa-35f747a7a321"
        const val OriginCredential = "origin-credential-for-tests-32-bytes-minimum"
        const val OtherTenantId = "018f3b3f-47ca-7f89-88aa-35f747a7a322"
        const val Issuer = "https://identity.hosting.test"
        const val Audience = "mirabelle-tenant"
        const val Subject = "user-123"
        const val SessionId = "session-123"
        const val TokenId = "token-123"
        const val KeyId = "key-1"
        const val RotatedKeyId = "key-2"
    }
}
