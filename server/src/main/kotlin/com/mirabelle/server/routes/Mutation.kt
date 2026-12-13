package com.mirabelle.server.routes

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receive
import io.ktor.server.response.respond

internal suspend inline fun <reified T : Any, R> ApplicationCall.handleMutation(
    validate: (T) -> String?,
    save: (T) -> R,
    onSuccess: (R) -> Unit,
) {
    val input =
        try {
            receive<T>()
        } catch (e: Exception) {
            return invalidMutation(e.message.orEmpty())
        }
    validate(input)?.let {
        return invalidMutation(it)
    }
    val result =
        try {
            save(input)
        } catch (e: IllegalArgumentException) {
            return invalidMutation(e.message.orEmpty())
        }
    onSuccess(result)
}

private suspend fun ApplicationCall.invalidMutation(message: String) {
    respond(HttpStatusCode.BadRequest, mapOf("error" to message))
}
