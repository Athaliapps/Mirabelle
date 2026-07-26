package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object AuthSessionsTable : Table("auth_sessions") {
    val id = varchar("id", 36)
    val tokenHash = varchar("token_hash", 64).uniqueIndex()
    val kind = varchar("kind", 16)
    val subject = varchar("subject", 255)
    val email = varchar("email", 320).nullable()
    val issuedAt = long("issued_at")
    val expiresAt = long("expires_at")
    val revokedAt = long("revoked_at").nullable()

    override val primaryKey = PrimaryKey(id)
}

object AuthLoginStatesTable : Table("auth_login_states") {
    val state = varchar("state", 96)
    val kind = varchar("kind", 16)
    val redirectUri = text("redirect_uri")
    val returnTo = text("return_to").nullable()
    val exchangeToken = text("exchange_token").nullable()
    val createdAt = long("created_at")
    val expiresAt = long("expires_at")
    val consumedAt = long("consumed_at").nullable()

    override val primaryKey = PrimaryKey(state)
}
