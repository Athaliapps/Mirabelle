package com.mirabelle.server.auth

import com.mirabelle.server.db.tables.AuthLoginStatesTable
import com.mirabelle.server.db.tables.AuthSessionsTable
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

data class AuthenticatedUser(val subject: String, val email: String?)

data class IssuedAuthSession(val token: String, val expiresAt: Long)

data class PendingLoginState(
    val state: String,
    val kind: String,
    val redirectUri: String,
    val returnTo: String?,
    val exchangeToken: String?,
    val expiresAt: Long,
    val consumedAt: Long?,
)

class AuthSessionDao(private val config: ServerAuthConfig) {
    private val secureRandom = SecureRandom()

    fun createSession(
        kind: String,
        subject: String,
        email: String?,
        ttlSeconds: Long,
    ): IssuedAuthSession {
        val now = epochSeconds()
        val token = randomToken()
        val expiresAt = now + ttlSeconds
        transaction {
            AuthSessionsTable.insert {
                it[id] = UUID.randomUUID().toString()
                it[tokenHash] = token.sessionHash()
                it[AuthSessionsTable.kind] = kind
                it[AuthSessionsTable.subject] = subject
                it[AuthSessionsTable.email] = email
                it[issuedAt] = now
                it[AuthSessionsTable.expiresAt] = expiresAt
                it[revokedAt] = null
            }
        }
        return IssuedAuthSession(token = token, expiresAt = expiresAt)
    }

    fun findValidUser(token: String?): AuthenticatedUser? {
        if (token.isNullOrBlank()) return null
        val hash = token.sessionHash()
        val now = epochSeconds()
        return transaction {
            AuthSessionsTable.selectAll()
                .where {
                    (AuthSessionsTable.tokenHash eq hash) and
                        (AuthSessionsTable.revokedAt eq null) and
                        (AuthSessionsTable.expiresAt greater now)
                }
                .firstOrNull()
                ?.let {
                    AuthenticatedUser(
                        subject = it[AuthSessionsTable.subject],
                        email = it[AuthSessionsTable.email],
                    )
                }
        }
    }

    fun revoke(token: String?) {
        if (token.isNullOrBlank()) return
        val now = epochSeconds()
        val hash = token.sessionHash()
        transaction {
            AuthSessionsTable.update({ AuthSessionsTable.tokenHash eq hash }) {
                it[revokedAt] = now
            }
        }
    }

    fun createLoginState(kind: String, redirectUri: String, returnTo: String?): PendingLoginState {
        val now = epochSeconds()
        val state = randomToken()
        val expiresAt = now + 600
        transaction {
            AuthLoginStatesTable.insert {
                it[AuthLoginStatesTable.state] = state
                it[AuthLoginStatesTable.kind] = kind
                it[AuthLoginStatesTable.redirectUri] = redirectUri
                it[AuthLoginStatesTable.returnTo] = returnTo
                it[exchangeToken] = null
                it[createdAt] = now
                it[AuthLoginStatesTable.expiresAt] = expiresAt
                it[consumedAt] = null
            }
        }
        return PendingLoginState(
            state = state,
            kind = kind,
            redirectUri = redirectUri,
            returnTo = returnTo,
            exchangeToken = null,
            expiresAt = expiresAt,
            consumedAt = null,
        )
    }

    fun findLoginState(state: String): PendingLoginState? =
        transaction {
                AuthLoginStatesTable.selectAll()
                    .where { AuthLoginStatesTable.state eq state }
                    .firstOrNull()
                    ?.toPendingLoginState()
            }
            ?.takeIf { it.expiresAt > epochSeconds() }

    fun markWebLoginConsumed(state: String) {
        val now = epochSeconds()
        transaction {
            AuthLoginStatesTable.update({ AuthLoginStatesTable.state eq state }) {
                it[consumedAt] = now
            }
        }
    }

    fun completeNativeLogin(state: String, token: String) {
        val tokenHash = token.sessionHash()
        transaction {
            AuthLoginStatesTable.update({ AuthLoginStatesTable.state eq state }) {
                it[exchangeToken] = tokenHash
            }
        }
    }

    fun consumeNativeExchange(state: String): IssuedAuthSession? {
        val now = epochSeconds()
        return transaction {
            val row =
                AuthLoginStatesTable.selectAll()
                    .where { AuthLoginStatesTable.state eq state }
                    .firstOrNull() ?: return@transaction null
            val pending = row.toPendingLoginState()
            val exchangeTokenHash = pending.exchangeToken
            if (
                pending.kind != LOGIN_KIND_NATIVE ||
                    pending.expiresAt <= now ||
                    pending.consumedAt != null ||
                    exchangeTokenHash.isNullOrBlank()
            ) {
                return@transaction null
            }
            val sessionRow =
                AuthSessionsTable.selectAll()
                    .where { AuthSessionsTable.tokenHash eq exchangeTokenHash }
                    .firstOrNull() ?: return@transaction null
            val token = randomToken()
            val expiresAt = now + config.sessionTtlSeconds
            AuthLoginStatesTable.update({ AuthLoginStatesTable.state eq state }) {
                it[consumedAt] = now
                it[exchangeToken] = null
            }
            AuthSessionsTable.update({ AuthSessionsTable.tokenHash eq exchangeTokenHash }) {
                it[revokedAt] = now
            }
            AuthSessionsTable.insert {
                it[id] = UUID.randomUUID().toString()
                it[tokenHash] = token.sessionHash()
                it[kind] = LOGIN_KIND_NATIVE
                it[subject] = sessionRow[AuthSessionsTable.subject]
                it[email] = sessionRow[AuthSessionsTable.email]
                it[issuedAt] = now
                it[AuthSessionsTable.expiresAt] = expiresAt
                it[revokedAt] = null
            }
            IssuedAuthSession(token = token, expiresAt = expiresAt)
        }
    }

    private fun ResultRow.toPendingLoginState(): PendingLoginState =
        PendingLoginState(
            state = this[AuthLoginStatesTable.state],
            kind = this[AuthLoginStatesTable.kind],
            redirectUri = this[AuthLoginStatesTable.redirectUri],
            returnTo = this[AuthLoginStatesTable.returnTo],
            exchangeToken = this[AuthLoginStatesTable.exchangeToken],
            expiresAt = this[AuthLoginStatesTable.expiresAt],
            consumedAt = this[AuthLoginStatesTable.consumedAt],
        )

    private fun randomToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun String.sessionHash(): String = "$this:${config.sessionSecret.orEmpty()}".sha256Hex()

    private fun String.sha256Hex(): String =
        MessageDigest.getInstance("SHA-256").digest(encodeToByteArray()).joinToString("") {
            "%02x".format(it)
        }
}

const val LOGIN_KIND_WEB = "web"
const val LOGIN_KIND_NATIVE = "native"

fun epochSeconds(): Long = System.currentTimeMillis() / 1000
