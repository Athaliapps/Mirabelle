package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object StepsTable : Table("steps") {
    val id = varchar("id", 36)
    val recipeId = varchar("recipe_id", 36).references(RecipesTable.id)
    val stepNumber = integer("step_number")
    val text = text("text") // use text() not varchar() for longer content

    override val primaryKey = PrimaryKey(id)
}
