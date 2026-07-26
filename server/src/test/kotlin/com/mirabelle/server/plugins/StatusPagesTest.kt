package com.mirabelle.server.plugins

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.install
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlinx.serialization.json.Json

class StatusPagesTest {
    @Test
    fun unexpectedErrorsReturnSanitizedResponseWithRequestId() = testApplication {
        application {
            configureObservability()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            configureStatusPages()
            routing { get("/boom") { error("jdbc:sqlite:/Users/example/secret.db exploded") } }
        }

        val response =
            client.get("/boom") {
                header(HttpHeaders.Authorization, "Bearer super-secret-token")
                header(HttpHeaders.Cookie, "mirabelle_session=super-secret-cookie")
            }

        val body = response.bodyAsText()
        assertEquals(HttpStatusCode.InternalServerError, response.status)
        assertNotNull(response.headers["X-Request-ID"])
        assertContains(body, "Internal server error")
        assertFalse(body.contains("jdbc:sqlite"))
        assertFalse(body.contains("super-secret"))
    }

    @Test
    fun validationErrorsRemainUserFacingWhenSafe() = testApplication {
        application {
            configureObservability()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            configureStatusPages()
            routing { get("/bad") { throw IllegalArgumentException("Enter a valid URL") } }
        }

        val response = client.get("/bad")

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertContains(response.bodyAsText(), "Enter a valid URL")
    }

    @Test
    fun unsafeValidationErrorsUseGenericMessage() = testApplication {
        application {
            configureObservability()
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            configureStatusPages()
            routing {
                get("/unsafe") {
                    throw IllegalArgumentException("Authorization: Bearer super-secret-token")
                }
            }
        }

        val response = client.get("/unsafe")
        val body = response.bodyAsText()

        assertEquals(HttpStatusCode.BadRequest, response.status)
        assertContains(body, "Bad request")
        assertFalse(body.contains("super-secret-token"))
    }
}
