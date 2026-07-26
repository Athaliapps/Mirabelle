package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object UserSettingsTable : Table("user_settings") {
    val userSubject = varchar("user_subject", 512)
    val language = varchar("language", 16).default("en")
    val updatedAt = long("updated_at")

    override val primaryKey = PrimaryKey(userSubject)
}
