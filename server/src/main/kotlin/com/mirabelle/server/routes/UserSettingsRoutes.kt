package com.mirabelle.server.routes

import com.mirabelle.server.auth.AuthService
import com.mirabelle.server.auth.AuthenticatedUser
import com.mirabelle.server.db.dao.UserSettingsDao
import com.mirabelle.shared.dto.UpdateUserSettingsDto
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Routing
import io.ktor.server.routing.get
import io.ktor.server.routing.put
import io.ktor.server.routing.route

fun Routing.userSettingsRoutes(authService: AuthService, dao: UserSettingsDao) {
    route("/api/user-settings") {
        get {
            val user = call.authenticatedUser(authService) ?: return@get
            call.respond(dao.get(user.subject))
        }

        put {
            val user = call.authenticatedUser(authService) ?: return@put
            val request =
                try {
                    call.receive<UpdateUserSettingsDto>()
                } catch (e: Exception) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            val settings =
                try {
                    dao.save(subject = user.subject, language = request.language)
                } catch (e: IllegalArgumentException) {
                    return@put call.respond(
                        HttpStatusCode.BadRequest,
                        mapOf("error" to e.message.orEmpty()),
                    )
                }
            call.respond(settings)
        }
    }
}

private suspend fun ApplicationCall.authenticatedUser(
    authService: AuthService
): AuthenticatedUser? {
    val user = authService.authenticate(this)
    if (user == null) {
        authService.respondUnauthenticated(this)
    }
    return user
}
