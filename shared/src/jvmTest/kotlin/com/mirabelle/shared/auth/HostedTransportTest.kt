package com.mirabelle.shared.auth

import com.mirabelle.shared.di.SessionCredentials
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.json
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json

class HostedTransportTest {
    private val config =
        HostedAuthConfig(
            "test",
            "https://identity.test",
            "https://api.test",
            "android",
            "com.mirabelle.app.test://oauth/callback",
        )

    @Test
    fun `token JSON contract carries PKCE and persists account metadata`() =
        runBlocking<Unit> {
            var calls = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        calls++
                        assertEquals("https://identity.test/v1/oauth/token", request.url.toString())
                        assertNull(request.headers[HttpHeaders.Authorization])
                        val body = (request.body as io.ktor.http.content.TextContent).text
                        assertTrue(
                            "authorization_code" in body &&
                                "verifier" in body &&
                                "redirect_uri" in body
                        )
                        respond(
                            """{"access_token":"access","refresh_token":"refresh","token_type":"Bearer","expires_in":300,"user_id":"u","tenant_id":"t","tenant_state":"active"}""",
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val tokens = KtorHostedOAuthApi(client, config) { 1000L }.exchange("code", "verifier")
            assertEquals(301000L, tokens.expiresAtMillis)
            assertEquals("t", tokens.tenantId)
            assertEquals(1, calls)
            client.close()
        }

    @Test
    fun `cold service probes retry reads before sending one refresh request`() =
        runBlocking<Unit> {
            var probes = 0
            var refreshes = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        assertNull(request.headers[HttpHeaders.Authorization])
                        if (request.method == HttpMethod.Get) {
                            assertEquals("https://identity.test/login", request.url.toString())
                            probes++
                            respond(
                                "",
                                if (probes == 1) HttpStatusCode.ServiceUnavailable
                                else HttpStatusCode.OK,
                            )
                        } else {
                            refreshes++
                            assertEquals(2, probes)
                            val body = (request.body as io.ktor.http.content.TextContent).text
                            assertTrue("refresh_token" in body && "old-refresh" in body)
                            assertFalse("code_verifier" in body)
                            respond(
                                """{"access_token":"new-access","refresh_token":"new-refresh","token_type":"Bearer","expires_in":300,"user_id":"u","tenant_id":"t","tenant_state":"active"}""",
                                headers = headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        }
                    }
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val api = KtorHostedOAuthApi(client, config) { 1000L }
            api.prepareGrant()
            assertEquals("new-refresh", api.refresh("old-refresh").refreshToken)
            assertEquals(1, refreshes)
            client.close()
        }

    @Test
    fun `API writes are never replayed and foreign requests carry no token`() =
        runBlocking<Unit> {
            var record: HostedSessionRecord? =
                HostedSessionRecord(
                    "test",
                    config.identityOrigin,
                    config.apiOrigin,
                    config.clientId,
                    HostedTokens("access", "refresh", 999999L, "u", "t", "active"),
                )
            val session =
                HostedSession(
                    config,
                    object : HostedSessionStorage {
                        override fun read() = record

                        override fun write(next: HostedSessionRecord?) {
                            record = next
                        }
                    },
                    object : HostedOAuthApi {
                        override suspend fun exchange(
                            code: String,
                            verifier: String,
                        ): HostedTokens = error("not expected")

                        override suspend fun refresh(token: String): HostedTokens =
                            error("not expected")

                        override suspend fun revoke(token: String) = Unit
                    },
                    { 1000L },
                    { "random" },
                    { "hash" },
                )
            var writes = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.url.host == "api.test") {
                            assertEquals(
                                "Bearer access",
                                request.headers[HttpHeaders.Authorization],
                            )
                            writes++
                            respond("{}", HttpStatusCode.Unauthorized)
                        } else {
                            assertNull(request.headers[HttpHeaders.Authorization])
                            respond("{}")
                        }
                    }
                ) {
                    install(SessionCredentials)
                    followRedirects = false
                }
            HostedAuthRuntime.initialize(session)
            try {
                client.get("https://foreign.test/media/images/x")
                client.post("https://api.test/api/recipes") { setBody("write") }
                assertEquals(1, writes)
                assertNull(record?.tokens)
            } finally {
                HostedAuthRuntime.initialize(null)
                client.close()
            }
        }
}
