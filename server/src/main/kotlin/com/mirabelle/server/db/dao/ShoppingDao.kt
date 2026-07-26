package com.mirabelle.server.db.dao

import com.mirabelle.server.db.tables.ShoppingStateTable
import com.mirabelle.shared.dto.CocktailShoppingGroupDto
import com.mirabelle.shared.dto.MergedShoppingListDto
import com.mirabelle.shared.dto.RecipeShoppingGroupDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingItemDto
import com.mirabelle.shared.dto.ShoppingListModeDto
import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.dto.ShoppingWineItemDto
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.jdbc.deleteAll
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

class ShoppingDao(
    private val recipeDao: RecipeDao,
    private val wineDao: WineDao,
    private val cocktailDao: CocktailDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun mergeSelections(
        recipes: List<SelectedRecipeDto>,
        cocktails: List<SelectedCocktailDto>,
        wines: List<SelectedWineDto>,
    ): MergedShoppingListDto {
        data class MergeKey(val ingredientId: String?, val name: String, val unit: String)

        val merged = mutableMapOf<MergeKey, MergeAccumulator>()
        val recipeGroups = mutableListOf<RecipeShoppingGroupDto>()
        val cocktailGroups = mutableListOf<CocktailShoppingGroupDto>()

        recipes.forEach { selection ->
            val recipe = recipeDao.getById(selection.recipeId) ?: return@forEach
            val baseServings = recipe.servings
            if (baseServings <= 0) return@forEach
            val ratio = selection.servings.toDouble() / baseServings.toDouble()
            val recipeItems = mutableListOf<ShoppingItemDto>()

            recipe.ingredients.forEach { ingredient ->
                val key =
                    MergeKey(
                        ingredientId = ingredient.ingredientId,
                        name = ingredient.name.lowercase().trim(),
                        unit = ingredient.unit.trim(),
                    )
                val scaledQty = ingredient.qty * ratio
                recipeItems +=
                    ShoppingItemDto(name = ingredient.name, qty = scaledQty, unit = ingredient.unit)

                val existing = merged[key]
                if (existing == null) {
                    merged[key] =
                        MergeAccumulator(
                            originalName = ingredient.name,
                            qty = scaledQty,
                            unit = ingredient.unit,
                        )
                } else {
                    existing.qty += scaledQty
                }
            }

            recipeGroups +=
                RecipeShoppingGroupDto(
                    recipeId = recipe.id,
                    recipeName = recipe.name,
                    items = recipeItems,
                )
        }

        cocktails.forEach { selection ->
            val cocktail = cocktailDao.getById(selection.cocktailId) ?: return@forEach
            val cocktailItems = mutableListOf<ShoppingItemDto>()

            cocktail.ingredients.forEach { ingredient ->
                val key =
                    MergeKey(
                        ingredientId = null,
                        name = ingredient.name.lowercase().trim(),
                        unit = ingredient.unit.trim(),
                    )
                cocktailItems +=
                    ShoppingItemDto(
                        name = ingredient.name,
                        qty = ingredient.qty,
                        unit = ingredient.unit,
                    )

                val existing = merged[key]
                if (existing == null) {
                    merged[key] =
                        MergeAccumulator(
                            originalName = ingredient.name,
                            qty = ingredient.qty,
                            unit = ingredient.unit,
                        )
                } else {
                    existing.qty += ingredient.qty
                }
            }

            cocktailGroups +=
                CocktailShoppingGroupDto(
                    cocktailId = cocktail.id,
                    cocktailName = cocktail.name,
                    items = cocktailItems,
                )
        }

        val items =
            merged.values
                .map { accumulator ->
                    ShoppingItemDto(
                        name = accumulator.originalName,
                        qty = accumulator.qty,
                        unit = accumulator.unit,
                    )
                }
                .sortedBy { it.name.lowercase() }

        val wineItems =
            wines
                .mapNotNull { selection ->
                    val wine = wineDao.getById(selection.wineId) ?: return@mapNotNull null
                    ShoppingWineItemDto(
                        wineId = wine.id,
                        name = wine.name,
                        producer = wine.producer,
                        vintage = wine.vintage,
                        bottles = selection.bottles.coerceAtLeast(1),
                    )
                }
                .sortedBy { it.name.lowercase() }

        return MergedShoppingListDto(
            items = items,
            recipeGroups = recipeGroups,
            cocktailGroups = cocktailGroups,
            wines = wineItems,
            totalItems = items.size + wineItems.size,
        )
    }

    fun getState(): ShoppingStateDto = transaction {
        val row =
            ShoppingStateTable.selectAll().firstOrNull() ?: return@transaction ShoppingStateDto()
        ShoppingStateDto(
            selectedRecipes = json.decodeFromString(row[ShoppingStateTable.selectedRecipes]),
            selectedCocktails = json.decodeFromString(row[ShoppingStateTable.selectedCocktails]),
            selectedWines = json.decodeFromString(row[ShoppingStateTable.selectedWines]),
            mode =
                runCatching { ShoppingListModeDto.valueOf(row[ShoppingStateTable.mode]) }
                    .getOrDefault(ShoppingListModeDto.Merged),
            checkedItems = json.decodeFromString(row[ShoppingStateTable.checkedItems]),
            removedItems = json.decodeFromString(row[ShoppingStateTable.removedItems]),
            extraItems = json.decodeFromString(row[ShoppingStateTable.extraItems]),
        )
    }

    fun saveState(state: ShoppingStateDto): ShoppingStateDto = transaction {
        ShoppingStateTable.deleteAll()
        ShoppingStateTable.insert {
            it[id] = 1
            it[selectedRecipes] = json.encodeToString(state.selectedRecipes)
            it[selectedCocktails] = json.encodeToString(state.selectedCocktails)
            it[selectedWines] = json.encodeToString(state.selectedWines)
            it[mode] = state.mode.name
            it[checkedItems] = json.encodeToString(state.checkedItems)
            it[removedItems] = json.encodeToString(state.removedItems)
            it[extraItems] = json.encodeToString(state.extraItems)
        }
        state
    }
}

private data class MergeAccumulator(val originalName: String, var qty: Double, val unit: String)
