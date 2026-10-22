package com.mirabelle.shared.auth

import io.ktor.http.Url
import kotlin.test.*
import kotlinx.coroutines.*

class IosHostedSessionTest {
    private val config =
        HostedAuthConfig(
            "staging",
            "https://staging.mirabelle.cafe",
            "https://staging.mirabelle.cafe",
            "mirabelle-ios-staging",
            "com.mirabelle.app.ios.staging://oauth/callback",
        )
    private var now = 1_000_000L
    private var serial = 0

    private class Storage : HostedSessionStorage {
        var record: HostedSessionRecord? = null
        var failWrites = false
        var writesBeforeFailure: Int? = null

        override fun read() = record

        override fun write(record: HostedSessionRecord?) {
            check(!failWrites && writesBeforeFailure != 0) { "Keychain write failed" }
            writesBeforeFailure = writesBeforeFailure?.minus(1)
            this.record = record
        }
    }

    private inner class Api : HostedOAuthApi {
        var exchanges = 0
        var refreshes = 0

        override suspend fun exchange(code: String, verifier: String): HostedTokens {
            exchanges++
            return tokens("access", "refresh")
        }

        override suspend fun refresh(token: String): HostedTokens {
            refreshes++
            delay(5)
            return tokens("new-access", "new-refresh")
        }

        override suspend fun revoke(token: String) = Unit

        private fun tokens(access: String, refresh: String) =
            HostedTokens(access, refresh, now + 300_000, "ios-user", "ios-tenant", "active")
    }

    private fun session(store: Storage, api: Api, environment: HostedAuthConfig = config) =
        HostedSession(
            environment,
            store,
            api,
            { now },
            { "random-${++serial}".padEnd(43, 'x') },
            { "challenge" },
        )

    private suspend fun login(session: HostedSession) {
        val state = Url(session.startLogin()).parameters["state"]
        session.completeLogin("${config.redirectUri}?code=ios-code&state=$state")
    }

    @Test
    fun exactIosCallbackSurvivesRestartAndIsSingleUse() = runBlocking {
        val store = Storage()
        val api = Api()
        val first = session(store, api)
        val state = Url(first.startLogin()).parameters["state"]
        val callback = "${config.redirectUri}?code=one-use&state=$state"
        val restarted = session(store, api)
        restarted.completeLogin(callback)
        assertEquals("Bearer access", restarted.authorizationHeader(config.apiOrigin))
        assertFailsWith<HostedAuthFailure> { restarted.completeLogin(callback) }
        assertEquals(1, api.exchanges)
    }

    @Test
    fun invalidExpiredAndCancelledCallbacksDoNotExchange() = runBlocking {
        val store = Storage()
        val api = Api()
        val session = session(store, api)
        val state = Url(session.startLogin()).parameters["state"]
        for (url in
            listOf(
                "${config.redirectUri}?code=x&state=wrong",
                "com.mirabelle.app.ios.production://oauth/callback?code=x&state=$state",
                "${config.redirectUri}?code=x&state=$state&state=$state",
            )) {
            assertFailsWith<HostedAuthFailure> { session.completeLogin(url) }
        }
        now += 600_001
        assertFailsWith<HostedAuthFailure> {
            session.completeLogin("${config.redirectUri}?code=x&state=$state")
        }
        val next = Url(session.startLogin()).parameters["state"]
        session.cancelLogin()
        assertFailsWith<HostedAuthFailure> {
            session.completeLogin("${config.redirectUri}?code=x&state=$next")
        }
        assertEquals(0, api.exchanges)
    }

    @Test
    fun failedPersistenceCannotPublishLoginOrStartGrant() = runBlocking {
        val store = Storage()
        val api = Api()
        val session = session(store, api)
        val state = Url(session.startLogin()).parameters["state"]
        store.failWrites = true
        assertFailsWith<IllegalStateException> {
            session.completeLogin("${config.redirectUri}?code=x&state=$state")
        }
        assertNull(session.tokens.value)
        assertEquals(0, api.exchanges)
    }

    @Test
    fun failedTokenCommitDoesNotPublishOrReplayAuthorizationCode() = runBlocking {
        val store = Storage()
        val api = Api()
        val session = session(store, api)
        val state = Url(session.startLogin()).parameters["state"]
        store.writesBeforeFailure = 1
        val callback = "${config.redirectUri}?code=x&state=$state"
        assertFailsWith<IllegalStateException> { session.completeLogin(callback) }
        assertNull(session.tokens.value)
        assertNull(store.record)
        assertEquals(1, api.exchanges)
        store.writesBeforeFailure = null
        assertFailsWith<HostedAuthFailure> { session.completeLogin(callback) }
        assertEquals(1, api.exchanges)
    }

    @Test
    fun failedLocalLogoutCannotReportSuccessfulCredentialRemoval() = runBlocking {
        val store = Storage()
        val api = Api()
        val session = session(store, api)
        login(session)
        store.failWrites = true
        assertFailsWith<IllegalStateException> { session.logout() }
        assertNotNull(session.tokens.value)
        assertNotNull(store.record?.tokens)
        store.failWrites = false
        assertTrue(session.logout())
        assertNull(session.tokens.value)
        assertNull(store.record)
    }

    @Test
    fun concurrentIosReadsRotateOnceAndKeepEnvironmentsSeparate() = runBlocking {
        val store = Storage()
        val api = Api()
        val session = session(store, api)
        login(session)
        now += 300_001
        val headers = coroutineScope {
            List(12) {
                    async { session.authorizationHeader("${config.apiOrigin}/media/images/test") }
                }
                .awaitAll()
        }
        assertTrue(headers.all { it == "Bearer new-access" })
        assertEquals(1, api.refreshes)
        assertEquals("new-refresh", store.record?.tokens?.refreshToken)
        assertNull(session.authorizationHeader("https://foreign.test/media/images/test"))
        assertNull(session(store, api, config.copy(environment = "production")).tokens.value)
    }
}
