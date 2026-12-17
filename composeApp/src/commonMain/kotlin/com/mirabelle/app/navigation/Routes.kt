package com.mirabelle.app.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {

    // Top-level tabs
    @Serializable data object RecipeList : Route

    @Serializable data object RecipeImages : Route

    @Serializable data object ShoppingList : Route

    @Serializable data object WineCellar : Route

    @Serializable data object DrinkCellar : Route

    @Serializable data object CocktailList : Route

    @Serializable data object DinnerList : Route

    @Serializable data object Settings : Route

    @Serializable data object IngredientManagement : Route

    @Serializable data object MeasurementTokens : Route

    // Detail screens (Phase 1+)
    @Serializable data class RecipeDetail(val id: String, val servings: Int? = null) : Route

    @Serializable data class WineDetail(val id: String) : Route

    @Serializable data class DrinkDetail(val id: String) : Route

    @Serializable data class CocktailDetail(val id: String) : Route

    @Serializable data class DinnerDetail(val id: String) : Route

    @Serializable data class RecipeCooking(val id: String, val servings: Int) : Route

    @Serializable data class DinnerCooking(val id: String) : Route

    @Serializable data class RecipeForm(val id: String? = null, val shareId: String? = null) : Route

    @Serializable data class WineForm(val id: String? = null) : Route

    @Serializable data class DrinkForm(val id: String? = null) : Route

    @Serializable data class CocktailForm(val id: String? = null) : Route

    @Serializable data class DinnerForm(val id: String? = null) : Route
}
