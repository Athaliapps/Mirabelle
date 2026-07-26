package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object ShoppingStateTable : Table("shopping_state") {
    val id = integer("id").default(1)
    val selectedRecipes = text("selected_recipes").default("[]")
    val selectedCocktails = text("selected_cocktails").default("[]")
    val selectedWines = text("selected_wines").default("[]")
    val mode = varchar("mode", 20).default("Merged")
    val checkedItems = text("checked_items").default("[]")
    val removedItems = text("removed_items").default("[]")
    val extraItems = text("extra_items").default("[]")

    override val primaryKey = PrimaryKey(id)
}
