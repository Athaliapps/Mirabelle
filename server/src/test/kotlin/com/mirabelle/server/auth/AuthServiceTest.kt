package com.mirabelle.server.auth

import com.mirabelle.server.db.tables.AuthLoginStatesTable
import com.mirabelle.server.db.tables.AuthSessionsTable
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class AuthServiceTest {
    private lateinit var sessionDao: AuthSessionDao

    @BeforeTest
    fun setUpDatabase() {
        val dbFile = File.createTempFile("mirabelle-auth-service-", ".db")
        dbFile.deleteOnExit()
        Database.connect(url = "jdbc:sqlite:${dbFile.absolutePath}", driver = "org.sqlite.JDBC")
        transaction { SchemaUtils.create(AuthSessionsTable, AuthLoginStatesTable) }
        sessionDao = AuthSessionDao(config())
    }

    @Test
    fun existingMirabelleBearerSessionStillAuthenticates() = testApplication {
        val session =
            sessionDao.createSession(LOGIN_KIND_WEB, "session-subject", "session@example.com", 600)
        application { authRoutes(FakeJwtAuthenticator()) }

        val response =
            client.get("/api/whoami") {
                header(HttpHeaders.Authorization, "Bearer ${session.token}")
            }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("session-subject:session@example.com", response.bodyAsText())
    }

    @Test
    fun existingMirabelleCookieSessionStillAuthenticates() = testApplication {
        val session =
            sessionDao.createSession(LOGIN_KIND_WEB, "cookie-subject", "cookie@example.com", 600)
        application { authRoutes(FakeJwtAuthenticator()) }

        val response =
            client.get("/api/whoami") {
                header(HttpHeaders.Cookie, "$SESSION_COOKIE=${session.token}")
            }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("cookie-subject:cookie@example.com", response.bodyAsText())
    }

    @Test
    fun validJwtAuthenticatesWhenVerifierAcceptsIt() = testApplication {
        application { authRoutes(FakeJwtAuthenticator()) }

        val response =
            client.get("/api/whoami") { header(HttpHeaders.Authorization, "Bearer jwt-token") }

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("jwt-subject:jwt@example.com", response.bodyAsText())
    }

    @Test
    fun jwtRejectedByVerifierReturnsUnauthorized() = testApplication {
        application { authRoutes(FakeJwtAuthenticator()) }

        val response =
            client.get("/api/whoami") { header(HttpHeaders.Authorization, "Bearer other-token") }

        assertEquals(HttpStatusCode.Unauthorized, response.status)
    }

    @Test
    fun logoutDoesNotRevokeExternallyManagedJwt() = testApplication {
        application { authRoutes(FakeJwtAuthenticator()) }

        val logoutResponse =
            client.post("/logout") { header(HttpHeaders.Authorization, "Bearer jwt-token") }
        val whoamiResponse =
            client.get("/api/whoami") { header(HttpHeaders.Authorization, "Bearer jwt-token") }

        assertEquals(HttpStatusCode.OK, logoutResponse.status)
        assertEquals(HttpStatusCode.OK, whoamiResponse.status)
        assertEquals("jwt-subject:jwt@example.com", whoamiResponse.bodyAsText())
    }

    private fun io.ktor.server.application.Application.authRoutes(
        jwtAuthenticator: OidcBearerAuthenticator
    ) {
        val authService =
            AuthService(
                config(),
                sessionDao,
                unusedOidcClient(),
                jwtAuthenticator,
                ExternalJwtAuthenticator(config(), UnusedExternalJwksClient),
            )
        routing {
            get("/api/whoami") {
                val user = authService.authenticate(call)
                if (user == null) {
                    call.respond(HttpStatusCode.Unauthorized)
                } else {
                    call.respondText("${user.subject}:${user.email.orEmpty()}")
                }
            }
            post("/logout") {
                authService.logout(call)
                call.respondText("ok")
            }
        }
    }

    private fun config(): ServerAuthConfig =
        ServerAuthConfig(
            mode = ServerAuthMode.Oidc,
            sessionSecret = "session-secret-with-at-least-32-bytes",
            sessionTtlSeconds = 3600,
            cookieSecure = false,
            publicBaseUrl = "https://mirabelle.example",
            oidc =
                OidcAuthConfig(
                    issuer = "https://authentik.example/application/o/shared",
                    clientId = "shared-client",
                    clientSecret = "client-secret",
                    redirectUriWeb = "https://mirabelle.example/auth/callback",
                    redirectUriNative = "https://mirabelle.example/auth/callback",
                    allowedSub = "interactive-user-subject",
                    allowedEmail = null,
                    scopes = "openid profile email",
                    jwtAllowedSubjects = setOf("jwt-subject"),
                ),
        )

    private fun unusedOidcClient(): OidcClient =
        OidcClient(config(), io.ktor.client.HttpClient(io.ktor.client.engine.okhttp.OkHttp))

    private class FakeJwtAuthenticator : OidcBearerAuthenticator {
        override suspend fun authenticate(token: String?): AuthenticatedUser? =
            token
                ?.takeIf { it == "jwt-token" }
                ?.let { AuthenticatedUser(subject = "jwt-subject", email = "jwt@example.com") }
    }

    private object UnusedExternalJwksClient : ExternalJwksClient {
        override suspend fun fetch(url: String): JsonWebKeySetDto = error("not used")
    }
}
