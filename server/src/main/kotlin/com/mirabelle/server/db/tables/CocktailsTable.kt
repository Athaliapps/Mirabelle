package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object CocktailsTable : Table("cocktails") {
    val id = varchar("id", 36)
    val name = varchar("name", 255)
    val description = text("description").default("")
    val rating = integer("rating").nullable()
    val notes = text("notes").default("")
    val imageId = varchar("image_id", 36).references(ImagesTable.id).nullable()

    override val primaryKey = PrimaryKey(id)
}

object CocktailIngredientsTable : Table("cocktail_ingredients") {
    val cocktailId = varchar("cocktail_id", 36).references(CocktailsTable.id)
    val sortOrder = integer("sort_order")
    val name = varchar("name", 255)
    val qty = double("qty")
    val unit = varchar("unit", 64)

    override val primaryKey = PrimaryKey(cocktailId, sortOrder)
}

object CocktailStepsTable : Table("cocktail_steps") {
    val cocktailId = varchar("cocktail_id", 36).references(CocktailsTable.id)
    val sortOrder = integer("sort_order")
    val text = text("text")

    override val primaryKey = PrimaryKey(cocktailId, sortOrder)
}
