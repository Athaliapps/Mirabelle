package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object RecipesTable : Table("recipes") {
    val id = varchar("id", 36) // UUID string
    val name = varchar("name", 255)
    val time = integer("time") // cooking time in minutes
    val servings = integer("servings") // base serving count
    val rating = integer("rating").nullable() // null means the recipe is still "to test"
    val imageId = varchar("image_id", 36).references(ImagesTable.id).nullable()
    val sourceUrl = text("source_url").nullable()
    val imageSourceUrl = text("image_source_url").nullable()
    val imageOriginalUrl = text("image_original_url").nullable()
    val winePairingNotes = text("wine_pairing_notes").default("")

    override val primaryKey = PrimaryKey(id)
}
