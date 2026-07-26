package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object DrinksTable : Table("drinks") {
    val id = varchar("id", 36)
    val name = varchar("name", 255)
    val producer = varchar("producer", 255)
    val category = varchar("category", 80)
    val origin = varchar("origin", 120)
    val abv = double("abv")
    val rating = integer("rating").nullable()
    val pairings = text("pairings")
    val notes = text("notes")
    val imageId = varchar("image_id", 36).references(ImagesTable.id).nullable()

    override val primaryKey = PrimaryKey(id)
}
