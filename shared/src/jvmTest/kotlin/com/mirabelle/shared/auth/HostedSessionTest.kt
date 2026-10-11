package com.mirabelle.shared.auth

import io.ktor.http.Url
import kotlin.test.*
import kotlinx.coroutines.*

class HostedSessionTest {
    private val config =
        HostedAuthConfig(
            "staging",
            "https://identity.test",
            "https://api.test",
            "android",
            "com.mirabelle.app.staging://oauth/callback",
        )
    private var time = 1_000_000L
    private var serial = 0
    private val grant
        get() = HostedTokens("access", "refresh", time + 300_000, "user", "tenant", "active")

    private class Store : HostedSessionStorage {
        var record: HostedSessionRecord? = null

        override fun read() = record

        override fun write(record: HostedSessionRecord?) {
            this.record = record
        }
    }

    private inner class Api : HostedOAuthApi {
        var refreshes = 0
        var exchanges = 0
        var revocations = 0
        var failure: Exception? = null
        var readinessFailure: Exception? = null
        var refreshed: HostedTokens? = null
        var exchanged: HostedTokens? = null
        var revokedToken: String? = null

        override suspend fun prepareGrant() {
            readinessFailure?.let { throw it }
        }

        override suspend fun exchange(code: String, verifier: String): HostedTokens {
            exchanges++
            return exchanged ?: grant
        }

        override suspend fun refresh(token: String): HostedTokens {
            refreshes++
            delay(10)
            failure?.let { throw it }
            return refreshed ?: grant.copy(accessToken = "new-access", refreshToken = "new-refresh")
        }

        override suspend fun revoke(token: String) {
            revocations++
            revokedToken = token
            failure?.let { throw it }
        }
    }

    private fun session(store: Store, api: Api, selected: HostedAuthConfig = config) =
        HostedSession(
            selected,
            store,
            api,
            { time },
            { "random-${++serial}".padEnd(43, 'x') },
            { "challenge" },
        )

    private suspend fun signIn(session: HostedSession) {
        val state = Url(session.startLogin()).parameters["state"]
        session.completeLogin("${config.redirectUri}?code=one-use&state=$state")
    }

    @Test
    fun `callback restores after process restart and cannot be replayed`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val first = session(store, api)
            val url = Url(first.startLogin())
            assertEquals("S256", url.parameters["code_challenge_method"])
            assertEquals("code", url.parameters["response_type"])
            val callback = "${config.redirectUri}?code=one-use&state=${url.parameters["state"]}"
            val restarted = session(store, api)
            restarted.completeLogin(callback)
            assertEquals(
                "Bearer access",
                restarted.authorizationHeader("https://api.test/api/recipes"),
            )
            assertFailsWith<HostedAuthFailure> { restarted.completeLogin(callback) }
            assertEquals(1, api.exchanges)
        }

    @Test
    fun `invalid state origin duplicate parameters and expired callbacks never exchange`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            val state = Url(session.startLogin()).parameters["state"]
            for (callback in
                listOf(
                    "${config.redirectUri}?code=x&state=wrong",
                    "other://oauth/callback?code=x&state=$state",
                    "${config.redirectUri}?code=x&state=$state&state=$state",
                    "${config.redirectUri}?code=x&state=$state#fragment",
                )) assertFailsWith<HostedAuthFailure> { session.completeLogin(callback) }
            time += 600_001
            assertFailsWith<HostedAuthFailure> {
                session.completeLogin("${config.redirectUri}?code=x&state=$state")
            }
            assertEquals(0, api.exchanges)
        }

    @Test
    fun `cancelled and duplicate code callbacks cannot issue tokens`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            val state = Url(session.startLogin()).parameters["state"]
            assertFailsWith<HostedAuthFailure> {
                session.completeLogin("${config.redirectUri}?code=x&code=y&state=$state")
            }
            signIn(session)
            val next = Url(session.startLogin()).parameters["state"]
            session.cancelLogin()
            assertFailsWith<HostedAuthFailure> {
                session.completeLogin("${config.redirectUri}?code=x&state=$next")
            }
            assertEquals(1, api.exchanges)
        }

    @Test
    fun `concurrent requests rotate once and restart uses the new tokens`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            signIn(session)
            time += 250_000
            val headers = coroutineScope {
                List(20) { async { session.authorizationHeader("https://api.test/api/recipes") } }
                    .awaitAll()
            }
            assertTrue(headers.all { it == "Bearer new-access" })
            assertEquals(1, api.refreshes)
            assertEquals("new-refresh", store.record?.tokens?.refreshToken)
            assertEquals(
                "Bearer new-access",
                session(store, api).authorizationHeader("https://api.test/api/recipes"),
            )
            assertEquals(1, api.refreshes)
        }

    @Test
    fun `credentials never reach a foreign origin and environments do not share sessions`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            signIn(session)
            for (url in
                listOf(
                    "https://evil.test/media/images/a",
                    "https://api.test.evil.test/api",
                    "http://api.test/api",
                    "https://api.test:444/api",
                    "https://user@api.test/api",
                )) {
                assertNull(session.authorizationHeader(url))
            }
            assertNull(session(store, api, config.copy(environment = "production")).tokens.value)
            assertFailsWith<IllegalArgumentException> {
                config.copy(identityOrigin = "http://identity.test")
            }
        }

    @Test
    fun `lost rotation response preserves credentials but never replays refresh`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            signIn(session)
            time += 300_001
            api.failure = java.io.IOException("offline")
            assertFailsWith<HostedAuthFailure> { session.authorizationHeader(config.apiOrigin) }
            assertNotNull(store.record?.tokens)
            assertEquals(true, store.record?.refreshInFlight)
            val restarted = session(store, api)
            assertFailsWith<HostedAuthFailure> { restarted.authorizationHeader(config.apiOrigin) }
            assertEquals(HostedAuthFailure("refresh_interrupted").message, restarted.failure.value)
            assertEquals(1, api.refreshes)
        }

    @Test
    fun `readiness failure preserves a refresh token for a later safe attempt`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            signIn(session)
            time += 300_001
            api.readinessFailure = HostedAuthFailure("service_unavailable")
            assertFailsWith<HostedAuthFailure> { session.authorizationHeader(config.apiOrigin) }
            assertEquals(false, store.record?.refreshInFlight)
            assertEquals("refresh", store.record?.tokens?.refreshToken)
            assertEquals(0, api.refreshes)
            api.readinessFailure = null
            assertEquals("Bearer new-access", session.authorizationHeader(config.apiOrigin))
            assertEquals(1, api.refreshes)
        }

    @Test
    fun `reauthentication retires the previous session without discarding a durable new login`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            signIn(session)
            api.exchanged = grant.copy(refreshToken = "replacement")
            api.failure = java.io.IOException("cleanup unavailable")
            signIn(session)
            assertEquals("refresh", api.revokedToken)
            assertEquals("replacement", store.record?.tokens?.refreshToken)
            assertEquals("Bearer access", session.authorizationHeader(config.apiOrigin))
        }

    @Test
    fun `revoked refresh clears credentials and stale responses cannot clear a new login`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            signIn(session)
            session.rejectAccess("Bearer stale")
            assertNotNull(session.tokens.value)
            time += 300_001
            api.failure = HostedAuthFailure("invalid_session")
            assertFailsWith<HostedAuthFailure> { session.authorizationHeader(config.apiOrigin) }
            assertNull(session.tokens.value)
            assertNull(store.record?.tokens)
        }

    @Test
    fun `suspension persists rotated token and offline logout clears local session`() =
        runBlocking<Unit> {
            val store = Store()
            val api = Api()
            val session = session(store, api)
            signIn(session)
            time += 300_001
            api.refreshed =
                grant.copy(
                    accessToken = null,
                    refreshToken = "suspended-refresh",
                    tenantState = "suspended",
                )
            assertFailsWith<HostedAuthFailure> { session.authorizationHeader(config.apiOrigin) }
            assertEquals("suspended-refresh", store.record?.tokens?.refreshToken)
            api.failure = java.io.IOException("offline")
            assertFalse(session.logout())
            assertNull(store.record?.tokens)
            assertNull(session.tokens.value)
            assertEquals(1, api.revocations)
        }
}
