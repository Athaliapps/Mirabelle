package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable data class SelectedRecipeDto(val recipeId: String, val servings: Int)

@Serializable data class SelectedCocktailDto(val cocktailId: String)

@Serializable data class SelectedWineDto(val wineId: String, val bottles: Int)

@Serializable
data class MergeRequestDto(
    val recipes: List<SelectedRecipeDto>,
    val cocktails: List<SelectedCocktailDto> = emptyList(),
    val wines: List<SelectedWineDto> = emptyList(),
)

@Serializable
data class MergedShoppingListDto(
    val items: List<ShoppingItemDto>,
    val recipeGroups: List<RecipeShoppingGroupDto> = emptyList(),
    val cocktailGroups: List<CocktailShoppingGroupDto> = emptyList(),
    val wines: List<ShoppingWineItemDto> = emptyList(),
    val totalItems: Int,
)

@Serializable
data class RecipeShoppingGroupDto(
    val recipeId: String,
    val recipeName: String,
    val items: List<ShoppingItemDto>,
)

@Serializable
data class CocktailShoppingGroupDto(
    val cocktailId: String,
    val cocktailName: String,
    val items: List<ShoppingItemDto>,
)

@Serializable data class ShoppingItemDto(val name: String, val qty: Double, val unit: String)

@Serializable
data class ShoppingWineItemDto(
    val wineId: String,
    val name: String,
    val producer: String,
    val vintage: String,
    val bottles: Int,
)

@Serializable
enum class ShoppingListModeDto {
    Merged,
    PerRecipe,
}

@Serializable
data class ShoppingStateDto(
    val selectedRecipes: List<SelectedRecipeDto> = emptyList(),
    val selectedCocktails: List<SelectedCocktailDto> = emptyList(),
    val selectedWines: List<SelectedWineDto> = emptyList(),
    val mode: ShoppingListModeDto = ShoppingListModeDto.Merged,
    val checkedItems: Set<String> = emptySet(),
    val removedItems: Set<String> = emptySet(),
    val extraItems: List<ExtraItemDto> = emptyList(),
)

@Serializable data class ExtraItemDto(val name: String, val checked: Boolean = false)
