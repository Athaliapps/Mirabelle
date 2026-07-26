package com.mirabelle.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class ArchiveManifestDto(
    val format: String = "MirabelleArchive",
    val version: Int = 3,
    val exportedAt: String,
    val appVersion: String = "0.1.0",
    val counts: ArchiveCountsDto,
)

@Serializable
data class ArchiveCountsDto(
    val recipes: Int,
    val wines: Int,
    val drinks: Int,
    val cocktails: Int = 0,
    val dinners: Int = 0,
    val shoppingSelections: Int = 0,
    val ingredients: Int = 0,
    val ingredientAliases: Int = 0,
    val measurementTokens: Int = 0,
    val cookingSessions: Int = 0,
    val media: Int = 0,
)

@Serializable
data class ArchiveImportSummaryDto(
    val createdRecipes: Int = 0,
    val createdWines: Int = 0,
    val createdDrinks: Int = 0,
    val createdCocktails: Int = 0,
    val createdDinners: Int = 0,
    val restoredShoppingState: Boolean = false,
    val importedIngredients: Int = 0,
    val importedIngredientAliases: Int = 0,
    val importedMeasurementTokens: Int = 0,
    val importedCookingSessions: Int = 0,
    val skippedItems: List<ArchiveImportSkippedItemDto> = emptyList(),
)

@Serializable
data class ArchiveImportSkippedItemDto(val type: String, val name: String, val reason: String)

@Serializable
enum class ImportModeDto {
    Merge,
    Replace,
}

@Serializable
data class WineArchiveDto(
    val schemaVersion: String = "mirabelle.wine.v1",
    val items: List<WineArchiveItemDto> = emptyList(),
)

@Serializable
data class WineArchiveItemDto(
    val id: String = "",
    val name: String,
    val producer: String,
    val region: String,
    val country: String,
    val type: String,
    val vintage: String,
    val rating: Int? = null,
    val color: String,
    val organo: OrganolepticDto,
    val nose: String,
    val palate: String,
    val pairings: String,
    val notes: String,
    val image: String? = null,
    val imageId: String? = null,
)

@Serializable
data class DrinkArchiveDto(
    val schemaVersion: String = "mirabelle.drink.v1",
    val items: List<DrinkArchiveItemDto> = emptyList(),
)

@Serializable
data class DrinkArchiveItemDto(
    val id: String = "",
    val name: String,
    val producer: String,
    val category: String,
    val origin: String,
    val abv: Double,
    val rating: Int? = null,
    val pairings: String,
    val notes: String,
    val image: String? = null,
    val imageId: String? = null,
)

@Serializable
data class CocktailArchiveDto(
    val schemaVersion: String = "mirabelle.cocktail.v1",
    val items: List<CocktailArchiveItemDto> = emptyList(),
)

@Serializable
data class CocktailArchiveItemDto(
    val id: String = "",
    val name: String,
    val description: String = "",
    val rating: Int? = null,
    val notes: String = "",
    val image: String? = null,
    val imageId: String? = null,
    val ingredients: List<CocktailIngredientDto> = emptyList(),
    val steps: List<CocktailStepDto> = emptyList(),
)

@Serializable
data class DinnerArchiveDto(
    val schemaVersion: String = "mirabelle.dinner.v1",
    val items: List<DinnerArchiveItemDto> = emptyList(),
)

@Serializable
data class DinnerArchiveItemDto(
    val id: String,
    val name: String,
    val servings: Int,
    val notes: String? = null,
    val courses: List<DinnerCourseArchiveItemDto> = emptyList(),
    val freeItems: List<DinnerFreeItemArchiveItemDto> = emptyList(),
)

@Serializable
data class DinnerCourseArchiveItemDto(
    val recipeId: String,
    val wineIds: List<String> = emptyList(),
    val drinkIds: List<String> = emptyList(),
    val position: Int,
)

@Serializable
data class DinnerFreeItemArchiveItemDto(
    val id: String,
    val name: String,
    val kind: DinnerFreeItemKindDto,
    val position: Int,
)

@Serializable
data class ShoppingArchiveDto(
    val schemaVersion: String = "mirabelle.shopping.v1",
    val state: ShoppingStateDto = ShoppingStateDto(),
)

@Serializable
data class IngredientArchiveDto(
    val schemaVersion: String = "mirabelle.ingredients.v1",
    val ingredients: List<IngredientArchiveItemDto> = emptyList(),
    val aliases: List<IngredientAliasArchiveItemDto> = emptyList(),
)

@Serializable
data class IngredientArchiveItemDto(val id: String, val name: String, val normalizedName: String)

@Serializable
data class IngredientAliasArchiveItemDto(val normalizedName: String, val ingredientId: String)

@Serializable
data class RecipeImportSettingsArchiveDto(
    val schemaVersion: String = "mirabelle.recipe-import-settings.v1",
    val measurementTokens: List<MeasurementTokenDto> = emptyList(),
)

@Serializable
data class CookingSessionArchiveDto(
    val schemaVersion: String = "mirabelle.cooking-sessions.v1",
    val items: List<CookingSessionArchiveItemDto> = emptyList(),
)

@Serializable
data class CookingSessionArchiveItemDto(
    val id: String,
    val sourceType: String,
    val sourceId: String,
    val servings: Int,
    val activeRecipeIndex: Int,
    val activeStepIndex: Int,
    val progress: UpdateCookingProgressRequestDto,
    val startedAt: String,
    val updatedAt: String,
    val completedAt: String? = null,
)
