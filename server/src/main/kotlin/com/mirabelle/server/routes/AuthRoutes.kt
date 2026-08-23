package com.mirabelle.server.routes

import com.mirabelle.server.auth.AuthService
import com.mirabelle.server.auth.EXTERNAL_JWT_PROVIDER
import com.mirabelle.server.auth.LOGIN_KIND_NATIVE
import com.mirabelle.server.auth.LOGIN_KIND_WEB
import com.mirabelle.server.auth.OidcCallbackResult
import com.mirabelle.server.auth.ServerAuthMode
import com.mirabelle.shared.dto.OidcNativeStartRequestDto
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.AuthenticationStrategy
import io.ktor.server.auth.authenticate
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.route

fun Route.authRoutes(authService: AuthService) {
    route("/auth") {
        get("/session") { call.respond(authService.sessionStatus(call)) }

        get("/login") {
            when (authService.config.mode) {
                ServerAuthMode.Basic -> authService.respondUnauthenticated(call)
                ServerAuthMode.Disabled -> call.respondRedirect("/")
                ServerAuthMode.Oidc -> {
                    val returnTo = call.request.queryParameters["returnTo"]
                    val start = authService.startOidcLogin(LOGIN_KIND_WEB, returnTo)
                    call.respondRedirect(start.authorizationUrl)
                }
                ServerAuthMode.ExternalJwt -> call.respondUnsupportedAuthOperation()
            }
        }

        get("/callback") {
            val code =
                call.request.queryParameters["code"]
                    ?: return@get call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Missing OIDC code"),
                    )
            val state =
                call.request.queryParameters["state"]
                    ?: return@get call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Missing OIDC state"),
                    )
            val result =
                try {
                    authService.completeOidcCallback(state = state, code = code)
                } catch (e: Exception) {
                    return@get call.respond(
                        HttpStatusCode.Unauthorized,
                        mapOf("error" to (e.message ?: "OIDC login failed")),
                    )
                }
            when (result) {
                is OidcCallbackResult.Web -> {
                    authService.appendSessionCookie(call, result.token)
                    call.respondRedirect(result.returnTo)
                }
                OidcCallbackResult.Native ->
                    call.respondText(nativeCallbackHtml, contentType = ContentType.Text.Html)
            }
        }

        post("/native/start") {
            val request =
                try {
                    call.receive<OidcNativeStartRequestDto>()
                } catch (_: Exception) {
                    OidcNativeStartRequestDto()
                }
            val start =
                try {
                    authService.startOidcLogin(LOGIN_KIND_NATIVE, request.returnTo)
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to (e.message ?: "Could not start OIDC login")),
                    )
                }
            call.respond(start)
        }

        post("/native/exchange") {
            val state =
                try {
                    call.receive<com.mirabelle.shared.dto.OidcNativeExchangeRequestDto>().state
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to "Missing OIDC state"),
                    )
                }
            val token =
                try {
                    authService.exchangeNativeOidc(state)
                } catch (e: Exception) {
                    return@post call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to (e.message ?: "Could not exchange OIDC login")),
                    )
                }
            call.respond(token)
        }

        post("/logout") {
            authService.logout(call)
            authService.clearSessionCookie(call)
            call.respond(mapOf("ok" to true))
        }
    }
}

fun Route.externalAuthRoutes(authService: AuthService) {
    authenticate(EXTERNAL_JWT_PROVIDER, strategy = AuthenticationStrategy.Optional) {
        get("/auth/session") { call.respond(authService.sessionStatus(call)) }
    }
    route("/auth") {
        get("/login") { call.respondUnsupportedAuthOperation() }
        get("/callback") { call.respondUnsupportedAuthOperation() }
        post("/native/start") { call.respondUnsupportedAuthOperation() }
        post("/native/exchange") { call.respondUnsupportedAuthOperation() }
        post("/logout") { call.respondUnsupportedAuthOperation() }
    }
}

private suspend fun io.ktor.server.application.ApplicationCall.respondUnsupportedAuthOperation() {
    respond(HttpStatusCode.Conflict, mapOf("error" to "unsupported_auth_operation"))
}

private val nativeCallbackHtml =
    """
    <!doctype html>
    <html>
      <head><meta name="viewport" content="width=device-width, initial-scale=1"></head>
      <body style="font-family: system-ui, sans-serif; padding: 32px;">
        <h1>Mirabelle sign-in complete</h1>
        <p>You can return to Mirabelle and complete the sign-in.</p>
      </body>
    </html>
    """
        .trimIndent()
