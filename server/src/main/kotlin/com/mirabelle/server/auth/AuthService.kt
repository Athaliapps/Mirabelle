package com.mirabelle.server.auth

import com.mirabelle.shared.dto.AuthModeDto
import com.mirabelle.shared.dto.AuthSessionStatusDto
import com.mirabelle.shared.dto.AuthTokenResponseDto
import com.mirabelle.shared.dto.OidcNativeStartResponseDto
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.principal
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import java.security.MessageDigest
import java.util.Base64

class AuthService(
    val config: ServerAuthConfig,
    private val sessionDao: AuthSessionDao,
    private val oidcClient: OidcClient,
    private val oidcBearerAuthenticator: OidcBearerAuthenticator,
    private val externalJwtAuthenticator: ExternalJwtAuthenticator,
) {
    fun isPublic(call: ApplicationCall): Boolean {
        val path = call.request.path()
        return call.request.httpMethod == HttpMethod.Options ||
            path == "/health" ||
            path == "/ready" ||
            path.startsWith("/auth/")
    }

    suspend fun authenticate(call: ApplicationCall): AuthenticatedUser? =
        when (config.mode) {
            ServerAuthMode.Disabled -> AuthenticatedUser(subject = "local-dev", email = null)
            ServerAuthMode.Basic -> authenticateBasic(call)
            ServerAuthMode.Oidc -> authenticateOidc(call)
            ServerAuthMode.ExternalJwt ->
                call.principal<TenantPrincipal>()?.let {
                    AuthenticatedUser(subject = it.subject, email = null)
                }
        }

    suspend fun respondUnauthenticated(call: ApplicationCall) {
        when (config.mode) {
            ServerAuthMode.Basic -> {
                call.response.header(HttpHeaders.WWWAuthenticate, """Basic realm="Mirabelle"""")
                call.respond(
                    HttpStatusCode.Unauthorized,
                    mapOf("error" to "Authentication required"),
                )
            }
            ServerAuthMode.Oidc -> {
                val path = call.request.path()
                if (
                    call.request.httpMethod == HttpMethod.Get &&
                        !path.startsWith("/api/") &&
                        !path.startsWith("/media/")
                ) {
                    call.respondRedirect("/auth/login?returnTo=${path.safeReturnTo().urlQuery()}")
                } else {
                    call.respond(
                        HttpStatusCode.Unauthorized,
                        mapOf("error" to "Authentication required"),
                    )
                }
            }
            ServerAuthMode.Disabled -> call.respond(HttpStatusCode.Unauthorized)
            ServerAuthMode.ExternalJwt ->
                call.respond(HttpStatusCode.Unauthorized, mapOf("error" to "invalid_token"))
        }
    }

    suspend fun sessionStatus(call: ApplicationCall): AuthSessionStatusDto {
        val user = authenticate(call)
        return AuthSessionStatusDto(
            mode =
                when (config.mode) {
                    ServerAuthMode.Disabled -> AuthModeDto.Disabled
                    ServerAuthMode.Basic -> AuthModeDto.Basic
                    ServerAuthMode.Oidc -> AuthModeDto.Oidc
                    ServerAuthMode.ExternalJwt -> AuthModeDto.ExternalJwt
                },
            authenticated = user != null,
            subject = user?.subject,
            email = user?.email,
            accountManagementUrl =
                config.accountManagementUrl.takeIf {
                    config.accountManagementEnabled &&
                        user != null &&
                        config.mode == ServerAuthMode.ExternalJwt
                },
        )
    }

    fun basicAuthenticated(header: String?): AuthenticatedUser? =
        basicCredentials(header)
            ?.takeIf { (username, password) ->
                val basic = config.basic ?: return null
                constantTimeEquals(username, basic.username) &&
                    constantTimeEquals(password, basic.password)
            }
            ?.let { (username, _) -> AuthenticatedUser(subject = username, email = null) }

    suspend fun startOidcLogin(kind: String, returnTo: String?): OidcNativeStartResponseDto {
        require(config.mode == ServerAuthMode.Oidc) { "OIDC auth is not enabled" }
        oidcClient.primeDiscovery()
        val oidc = config.oidc ?: error("OIDC auth is not configured")
        val redirectUri =
            if (kind == LOGIN_KIND_WEB) oidc.redirectUriWeb else oidc.redirectUriNative
        val loginState =
            sessionDao.createLoginState(
                kind = kind,
                redirectUri = redirectUri,
                returnTo = returnTo?.safeReturnTo(),
            )
        return OidcNativeStartResponseDto(
            authorizationUrl = oidcClient.authorizationUrl(loginState.state, redirectUri),
            state = loginState.state,
        )
    }

    suspend fun completeOidcCallback(state: String, code: String): OidcCallbackResult {
        require(config.mode == ServerAuthMode.Oidc) { "OIDC auth is not enabled" }
        val loginState =
            sessionDao.findLoginState(state) ?: throw IllegalArgumentException("Invalid OIDC state")
        require(loginState.consumedAt == null) { "OIDC state has already been used" }
        val claims = oidcClient.authenticate(code = code, redirectUri = loginState.redirectUri)
        val session =
            sessionDao.createSession(
                kind = loginState.kind,
                subject = claims.subject,
                email = claims.email,
                ttlSeconds = config.sessionTtlSeconds,
            )
        return if (loginState.kind == LOGIN_KIND_NATIVE) {
            sessionDao.completeNativeLogin(state, session.token)
            OidcCallbackResult.Native
        } else {
            sessionDao.markWebLoginConsumed(state)
            OidcCallbackResult.Web(
                token = session.token,
                expiresAt = session.expiresAt,
                returnTo = loginState.returnTo.safeReturnTo(),
            )
        }
    }

    fun exchangeNativeOidc(state: String): AuthTokenResponseDto {
        require(config.mode == ServerAuthMode.Oidc) { "OIDC auth is not enabled" }
        val session =
            sessionDao.consumeNativeExchange(state)
                ?: throw IllegalArgumentException("OIDC login is not complete")
        return AuthTokenResponseDto(token = session.token, expiresAt = session.expiresAt)
    }

    fun logout(call: ApplicationCall) {
        when (config.mode) {
            ServerAuthMode.Oidc -> {
                val bearer = bearerToken(call)
                if (sessionDao.findValidUser(bearer) != null) {
                    sessionDao.revoke(bearer)
                }
                cookieToken(call)?.let(sessionDao::revoke)
            }
            ServerAuthMode.Basic,
            ServerAuthMode.Disabled,
            ServerAuthMode.ExternalJwt -> Unit
        }
    }

    suspend fun readiness(): Boolean = externalJwtAuthenticator.readiness()

    fun appendSessionCookie(call: ApplicationCall, token: String) {
        val secure = if (config.cookieSecure) "; Secure" else ""
        call.response.header(
            HttpHeaders.SetCookie,
            "$SESSION_COOKIE=$token; Path=/; HttpOnly; Max-Age=${config.sessionTtlSeconds}; SameSite=Lax$secure",
        )
    }

    fun clearSessionCookie(call: ApplicationCall) {
        call.response.header(
            HttpHeaders.SetCookie,
            "$SESSION_COOKIE=; Path=/; HttpOnly; Max-Age=0; SameSite=Lax",
        )
    }

    private fun authenticateBasic(call: ApplicationCall): AuthenticatedUser? =
        basicAuthenticated(call.request.headers[HttpHeaders.Authorization])

    private suspend fun authenticateOidc(call: ApplicationCall): AuthenticatedUser? {
        val bearer = bearerToken(call)
        return sessionDao.findValidUser(bearer)
            ?: oidcBearerAuthenticator.authenticate(bearer)
            ?: sessionDao.findValidUser(cookieToken(call))
    }

    private fun bearerToken(call: ApplicationCall): String? =
        call.request.headers[HttpHeaders.Authorization]
            ?.trim()
            ?.takeIf { it.startsWith("Bearer ", ignoreCase = true) }
            ?.substringAfter(' ')
            ?.trim()
            ?.takeIf { it.isNotBlank() }

    private fun cookieToken(call: ApplicationCall): String? = call.request.cookies[SESSION_COOKIE]

    private fun basicCredentials(header: String?): Pair<String, String>? {
        val encoded =
            header
                ?.trim()
                ?.takeIf { it.startsWith("Basic ", ignoreCase = true) }
                ?.substringAfter(' ')
                ?.trim() ?: return null
        val decoded =
            runCatching { Base64.getDecoder().decode(encoded).decodeToString() }.getOrNull()
                ?: return null
        val username = decoded.substringBefore(':', missingDelimiterValue = "")
        val password = decoded.substringAfter(':', missingDelimiterValue = "")
        return username.takeIf { it.isNotEmpty() }?.let { it to password }
    }

    private fun constantTimeEquals(actual: String, expected: String): Boolean =
        MessageDigest.isEqual(actual.encodeToByteArray(), expected.encodeToByteArray())

    private fun String?.safeReturnTo(): String =
        this?.takeIf { it.startsWith("/") && !it.startsWith("//") && !it.startsWith("/auth/") }
            ?: "/"

    private fun String.urlQuery(): String = java.net.URLEncoder.encode(this, Charsets.UTF_8.name())
}

sealed interface OidcCallbackResult {
    data class Web(val token: String, val expiresAt: Long, val returnTo: String) :
        OidcCallbackResult

    data object Native : OidcCallbackResult
}

const val SESSION_COOKIE = "mirabelle_session"
