package com.mirabelle.shared.auth

import io.ktor.http.URLBuilder
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

/** Public client configuration only. Tenant selection belongs to the authenticated gateway. */
data class HostedAuthConfig(
    val environment: String,
    val identityOrigin: String,
    val apiOrigin: String,
    val clientId: String,
    val redirectUri: String,
) {
    init {
        listOf(identityOrigin, apiOrigin).forEach {
            val url = Url(it)
            require(url.protocol.name == "https" && url.encodedPath in listOf("", "/"))
            require(
                url.user.isNullOrEmpty() &&
                    url.password.isNullOrEmpty() &&
                    url.parameters.isEmpty() &&
                    url.fragment.isEmpty()
            )
        }
        require(environment.isNotBlank() && clientId.isNotBlank())
    }

    val accountUrl: String
        get() = "$identityOrigin/account"

    fun acceptsApiUrl(value: String): Boolean = sameOrigin(value, apiOrigin)
}

fun sameOrigin(value: String, origin: String): Boolean =
    runCatching {
            val url = Url(value)
            val expected = Url(origin)
            url.protocol == expected.protocol &&
                url.host == expected.host &&
                url.port == expected.port &&
                url.user.isNullOrEmpty() &&
                url.password.isNullOrEmpty()
        }
        .getOrDefault(false)

@Serializable
data class HostedTokens(
    val accessToken: String?,
    val refreshToken: String,
    val expiresAtMillis: Long,
    val userId: String,
    val tenantId: String,
    val tenantState: String,
)

@Serializable
data class PendingAuthorization(val state: String, val verifier: String, val startedAtMillis: Long)

@Serializable
data class HostedSessionRecord(
    val environment: String,
    val identityOrigin: String,
    val apiOrigin: String,
    val clientId: String,
    val tokens: HostedTokens? = null,
    val pending: PendingAuthorization? = null,
    val refreshInFlight: Boolean = false,
)

interface HostedSessionStorage {
    fun read(): HostedSessionRecord?

    /** Must durably replace the whole record before returning. */
    fun write(record: HostedSessionRecord?)
}

interface HostedOAuthApi {
    /** Read-only readiness check; failure must not consume a code or refresh token. */
    suspend fun prepareGrant() = Unit

    suspend fun exchange(code: String, verifier: String): HostedTokens

    suspend fun refresh(token: String): HostedTokens

    suspend fun revoke(token: String)
}

class HostedAuthFailure(val code: String) :
    RuntimeException(
        when (code) {
            "invalid_session",
            "invalid_grant",
            "session_reuse_detected",
            "session_revoked" -> "Your session has ended. Please sign in again."
            "tenant_not_active",
            "tenant_suspended" -> "Your account is not active. Open account management for details."
            "email_not_verified" -> "Verify your email, then sign in again."
            "invalid_callback" ->
                "This sign-in link is invalid or expired. Please start sign-in again."
            "refresh_interrupted" ->
                "Session renewal was interrupted. Sign in again to reconnect safely."
            "rate_limited" -> "Too many attempts. Please wait before trying again."
            else -> "Mirabelle could not connect. Check your connection and try again."
        }
    )

class HostedSession(
    val config: HostedAuthConfig,
    private val storage: HostedSessionStorage,
    private val api: HostedOAuthApi,
    private val now: () -> Long,
    private val randomToken: () -> String,
    private val sha256Base64Url: (String) -> String,
) {
    private val mutex = Mutex()

    private fun empty() =
        HostedSessionRecord(
            config.environment,
            config.identityOrigin,
            config.apiOrigin,
            config.clientId,
        )

    private var record =
        storage.read()?.takeIf {
            it.environment == config.environment &&
                it.identityOrigin == config.identityOrigin &&
                it.apiOrigin == config.apiOrigin &&
                it.clientId == config.clientId
        } ?: empty()
    private val mutableTokens = MutableStateFlow(record.tokens)
    val tokens = mutableTokens.asStateFlow()
    private val mutableFailure = MutableStateFlow<String?>(null)
    val failure = mutableFailure.asStateFlow()

    private fun save(next: HostedSessionRecord) {
        storage.write(next.takeUnless { it.tokens == null && it.pending == null })
        record = next
        mutableTokens.value = next.tokens
    }

    suspend fun startLogin(): String =
        mutex.withLock {
            val pending = PendingAuthorization(randomToken(), randomToken(), now())
            save(record.copy(pending = pending))
            mutableFailure.value = null
            URLBuilder("${config.identityOrigin}/v1/oauth/authorize")
                .apply {
                    parameters.append("response_type", "code")
                    parameters.append("client_id", config.clientId)
                    parameters.append("redirect_uri", config.redirectUri)
                    parameters.append("code_challenge", sha256Base64Url(pending.verifier))
                    parameters.append("code_challenge_method", "S256")
                    parameters.append("state", pending.state)
                }
                .buildString()
        }

    suspend fun cancelLogin() = mutex.withLock { save(record.copy(pending = null)) }

    suspend fun completeLogin(callback: String) =
        mutex.withLock {
            val pending = record.pending ?: throw HostedAuthFailure("invalid_callback")
            val url =
                runCatching { Url(callback) }.getOrNull()
                    ?: throw HostedAuthFailure("invalid_callback")
            val target = Url(config.redirectUri)
            if (
                url.protocol != target.protocol ||
                    url.host != target.host ||
                    url.port != target.port ||
                    url.encodedPath != target.encodedPath ||
                    url.fragment.isNotEmpty() ||
                    !url.user.isNullOrEmpty() ||
                    !url.password.isNullOrEmpty() ||
                    url.parameters.getAll("state") != listOf(pending.state) ||
                    now() - pending.startedAtMillis !in 0..600_000
            )
                throw HostedAuthFailure("invalid_callback")
            api.prepareGrant()
            // Consume before exchange; a duplicated callback or interrupted exchange must never
            // replay a code.
            save(record.copy(pending = null))
            if (url.parameters["error"] != null) throw HostedAuthFailure("invalid_callback")
            val code =
                url.parameters.getAll("code")?.singleOrNull()?.takeIf { it.isNotBlank() }
                    ?: throw HostedAuthFailure("invalid_callback")
            val previousRefreshToken = record.tokens?.refreshToken
            val grant = api.exchange(code, pending.verifier)
            save(record.copy(tokens = grant, refreshInFlight = false))
            mutableFailure.value = null
            if (previousRefreshToken != null && previousRefreshToken != grant.refreshToken) {
                try {
                    api.revoke(previousRefreshToken)
                } catch (failure: Exception) {
                    if (failure is CancellationException) throw failure
                    // The new session is already durable. A cleanup outage must not discard it.
                }
            }
        }

    suspend fun authorizationHeader(url: String): String? {
        if (!config.acceptsApiUrl(url)) return null
        return mutex.withLock {
            var current = record.tokens ?: return@withLock null
            if (current.expiresAtMillis <= now() + 60_000) {
                if (record.refreshInFlight) {
                    val failure = HostedAuthFailure("refresh_interrupted")
                    mutableFailure.value = failure.message
                    throw failure
                }
                // Wake a sleeping identity service before starting the non-repeatable operation.
                // A failed read-only probe leaves the refresh token safe to use on a later retry.
                api.prepareGrant()
                // A durable journal prevents replay after process death or a lost rotation
                // response.
                save(record.copy(refreshInFlight = true))
                try {
                    val next = api.refresh(current.refreshToken)
                    check(next.userId == current.userId && next.tenantId == current.tenantId) {
                        "Session identity changed"
                    }
                    save(record.copy(tokens = next, refreshInFlight = false))
                    current = next
                    mutableFailure.value = null
                } catch (failure: Exception) {
                    if (failure is HostedAuthFailure && failure.code in TERMINAL_ERRORS) {
                        save(empty())
                        mutableFailure.value = failure.message
                    } else if (failure !is CancellationException) {
                        mutableFailure.value = HostedAuthFailure("refresh_interrupted").message
                    }
                    if (failure is CancellationException) throw failure
                    if (failure is HostedAuthFailure && failure.code in TERMINAL_ERRORS) {
                        throw failure
                    }
                    throw HostedAuthFailure("refresh_interrupted")
                }
            }
            current.accessToken?.let { "Bearer $it" }
                ?: throw HostedAuthFailure("tenant_not_active")
        }
    }

    suspend fun rejectAccess(header: String?) =
        mutex.withLock {
            // An old response must not invalidate credentials installed by a newer login/refresh.
            if (header != null && header == record.tokens?.accessToken?.let { "Bearer $it" }) {
                save(empty())
                mutableFailure.value = HostedAuthFailure("session_revoked").message
            }
        }

    suspend fun logout(): Boolean =
        mutex.withLock {
            val token = record.tokens?.refreshToken
            save(empty())
            mutableFailure.value = null
            if (token == null) return@withLock true
            try {
                api.revoke(token)
                true
            } catch (failure: Exception) {
                if (failure is CancellationException) throw failure
                false
            }
        }

    companion object {
        private val TERMINAL_ERRORS =
            setOf("invalid_session", "invalid_grant", "session_reuse_detected", "session_revoked")
    }
}

/** Installed by native shells before DI. */
object HostedAuthRuntime {
    var session: HostedSession? = null
        private set

    fun initialize(session: HostedSession?) {
        this.session = session
    }

    val browserResults =
        kotlinx.coroutines.channels.Channel<String>(kotlinx.coroutines.channels.Channel.BUFFERED)

    val callbacks =
        kotlinx.coroutines.channels.Channel<String>(kotlinx.coroutines.channels.Channel.BUFFERED)
}
