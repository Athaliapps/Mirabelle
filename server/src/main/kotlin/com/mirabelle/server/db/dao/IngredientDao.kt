package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.IngredientAliasesTable
import com.mirabelle.server.db.tables.IngredientsTable
import com.mirabelle.server.db.tables.RecipeIngredientsTable
import com.mirabelle.shared.dto.IngredientDto
import org.jetbrains.exposed.v1.core.*
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

class IngredientDao {
    fun search(query: String?): List<IngredientDto> = transaction {
        val normalizedQuery = query?.let(IngredientNames::normalize).orEmpty()
        var ingredientsQuery = IngredientsTable.selectAll()

        if (normalizedQuery.isNotBlank()) {
            ingredientsQuery =
                ingredientsQuery.where { IngredientsTable.normalizedName like "%$normalizedQuery%" }
        }

        ingredientsQuery.orderBy(IngredientsTable.name.lowerCase()).map {
            IngredientDto(id = it[IngredientsTable.id], name = it[IngredientsTable.name])
        }
    }

    fun merge(sourceId: String, targetId: String): IngredientDto = transaction {
        require(sourceId != targetId) { "Choose two different ingredients" }

        val source =
            IngredientsTable.selectAll().where { IngredientsTable.id eq sourceId }.firstOrNull()
                ?: throw IllegalArgumentException("Source ingredient not found")

        val target =
            IngredientsTable.selectAll().where { IngredientsTable.id eq targetId }.firstOrNull()
                ?: throw IllegalArgumentException("Target ingredient not found")

        RecipeIngredientsTable.update({ RecipeIngredientsTable.ingredientId eq sourceId }) {
            it[ingredientId] = targetId
        }
        val aliases =
            IngredientAliasesTable.selectAll()
                .where { IngredientAliasesTable.ingredientId eq sourceId }
                .map { it[IngredientAliasesTable.normalizedName] }
        IngredientAliasesTable.deleteWhere { ingredientId eq sourceId }
        (aliases + source[IngredientsTable.normalizedName]).distinct().forEach { alias ->
            upsertAlias(normalizedName = alias, ingredientId = targetId)
        }
        IngredientsTable.deleteWhere { id eq sourceId }

        IngredientDto(id = target[IngredientsTable.id], name = target[IngredientsTable.name])
    }

    fun updateDisplayName(id: String, name: String): IngredientDto = transaction {
        val displayName = name.trim()
        require(displayName.isNotBlank()) { "Ingredient name is required" }
        val updated =
            IngredientsTable.update({ IngredientsTable.id eq id }) {
                it[IngredientsTable.name] = displayName
            }
        require(updated > 0) { "Ingredient not found" }
        IngredientDto(id = id, name = displayName)
    }

    private fun upsertAlias(normalizedName: String, ingredientId: String) {
        IngredientAliasesTable.deleteWhere {
            IngredientAliasesTable.normalizedName eq normalizedName
        }
        IngredientAliasesTable.insert {
            it[IngredientAliasesTable.normalizedName] = normalizedName
            it[IngredientAliasesTable.ingredientId] = ingredientId
        }
    }
}
