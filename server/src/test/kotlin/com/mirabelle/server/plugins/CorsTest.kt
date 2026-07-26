package com.mirabelle.server.plugins

import io.ktor.client.request.header
import io.ktor.client.request.options
import io.ktor.http.HttpHeaders
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CorsTest {
    @Test
    fun localDevCorsAllowsDynamicLocalhostPorts() = testApplication {
        application {
            configureCors(allowedOrigins = null)
            routing { get("/auth/session") { call.respondText("{}") } }
        }

        val response = preflight(origin = "http://localhost:56363")

        assertEquals("http://localhost:56363", response.headers[allowOriginHeader])
    }

    @Test
    fun localDevCorsAllowsLoopbackAddressPorts() = testApplication {
        application {
            configureCors(allowedOrigins = null)
            routing { get("/auth/session") { call.respondText("{}") } }
        }

        val response = preflight(origin = "http://127.0.0.1:56363")

        assertEquals("http://127.0.0.1:56363", response.headers[allowOriginHeader])
    }

    @Test
    fun localDevCorsRejectsNonLoopbackOrigins() = testApplication {
        application {
            configureCors(allowedOrigins = null)
            routing { get("/auth/session") { call.respondText("{}") } }
        }

        val response = preflight(origin = "http://example.com:56363")

        assertNull(response.headers[allowOriginHeader])
    }

    @Test
    fun configuredCorsOriginsStayStrict() = testApplication {
        application {
            configureCors(allowedOrigins = "https://mirabelle.example")
            routing { get("/auth/session") { call.respondText("{}") } }
        }

        val configuredResponse = preflight(origin = "https://mirabelle.example")
        val localDevResponse = preflight(origin = "http://localhost:56363")

        assertEquals("https://mirabelle.example", configuredResponse.headers[allowOriginHeader])
        assertNull(localDevResponse.headers[allowOriginHeader])
    }

    private suspend fun io.ktor.server.testing.ApplicationTestBuilder.preflight(origin: String) =
        client.options("/auth/session") {
            header(HttpHeaders.Origin, origin)
            header("Access-Control-Request-Method", "GET")
        }

    private companion object {
        const val allowOriginHeader = "Access-Control-Allow-Origin"
    }
}
