package com.mirabelle.server.db.tables

import org.jetbrains.exposed.v1.core.Table

object IngredientsTable : Table("ingredients") {
    val id = varchar("id", 36)
    val name = varchar("name", 255)
    val normalizedName = varchar("normalized_name", 255).uniqueIndex()

    override val primaryKey = PrimaryKey(id)
}

object IngredientAliasesTable : Table("ingredient_aliases") {
    val normalizedName = varchar("normalized_name", 255)
    val ingredientId = varchar("ingredient_id", 36).references(IngredientsTable.id)

    override val primaryKey = PrimaryKey(normalizedName)
}

object RecipeIngredientsTable : Table("recipe_ingredients") {
    val id = varchar("id", 36)
    val recipeId = varchar("recipe_id", 36).references(RecipesTable.id)
    val ingredientId = varchar("ingredient_id", 36).references(IngredientsTable.id)
    val qty = double("qty") // e.g. 2.0, 0.5
    val unit = varchar("unit", 50) // e.g. "g", "ml", "tbsp", ""
    val sortOrder = integer("sort_order") // display position

    override val primaryKey = PrimaryKey(id)
}
