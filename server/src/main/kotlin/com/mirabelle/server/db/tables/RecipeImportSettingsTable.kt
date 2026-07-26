package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object RecipeMeasurementTokensTable : Table("recipe_measurement_tokens") {
    val token = varchar("token", 64)
    val isDefault = bool("is_default")

    override val primaryKey = PrimaryKey(token)
}
