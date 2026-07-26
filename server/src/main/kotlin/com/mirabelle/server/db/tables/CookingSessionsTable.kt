package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object CookingSessionsTable : Table("cooking_sessions") {
    val id = varchar("id", 36)
    val sourceType = varchar("source_type", 16)
    val sourceId = varchar("source_id", 36)
    val servings = integer("servings")
    val activeRecipeIndex = integer("active_recipe_index")
    val activeStepIndex = integer("active_step_index")
    val progressJson = text("progress_json")
    val startedAt = varchar("started_at", 64)
    val updatedAt = varchar("updated_at", 64)
    val completedAt = varchar("completed_at", 64).nullable()

    override val primaryKey = PrimaryKey(id)
}
