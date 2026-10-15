package com.mirabelle.server.routes

import com.mirabelle.server.ai.WineAiEnrichmentService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.routing.*
import io.ktor.server.testing.testApplication
import kotlin.test.*

class DrinkEnrichmentRoutesTest {
    @Test
    fun invalidRequestsDoNotCallProvider() = testApplication {
        var calls = 0
        val provider =
            HttpClient(
                MockEngine {
                    calls++
                    error("must not call")
                }
            )
        application {
            install(ContentNegotiation) { json() }
            routing {
                route("/api/drinks") {
                    drinkEnrichmentRoute(WineAiEnrichmentService(provider, apiKey = "test"))
                }
            }
        }
        for (body in
            listOf("not-json", "{}", """{"name":"Gin","notes":"${"x".repeat(12001)}"}""")) {
            assertEquals(
                HttpStatusCode.BadRequest,
                client
                    .post("/api/drinks/enrich") {
                        contentType(ContentType.Application.Json)
                        setBody(body)
                    }
                    .status,
            )
        }
        assertEquals(0, calls)
        provider.close()
    }

    @Test
    fun unavailableAiDoesNotWriteADrink() = testApplication {
        val provider = HttpClient(MockEngine { error("not configured") })
        application {
            install(ContentNegotiation) { json() }
            routing {
                route("/api/drinks") {
                    drinkEnrichmentRoute(WineAiEnrichmentService(provider, apiKey = null))
                }
            }
        }
        assertEquals(
            HttpStatusCode.ServiceUnavailable,
            client
                .post("/api/drinks/enrich") {
                    contentType(ContentType.Application.Json)
                    setBody("""{"name":"Gin"}""")
                }
                .status,
        )
        provider.close()
    }
}
