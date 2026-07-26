package com.mirabelle.app.ui.shopping

import com.mirabelle.app.i18n.UiText
import com.mirabelle.shared.dto.CocktailDto
import com.mirabelle.shared.dto.ExtraItemDto
import com.mirabelle.shared.dto.MergedShoppingListDto
import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingListModeDto
import com.mirabelle.shared.dto.WineDto

data class ShoppingListUiState(
    val allRecipes: List<RecipeDto> = emptyList(),
    val allCocktails: List<CocktailDto> = emptyList(),
    val allWines: List<WineDto> = emptyList(),
    val selectedRecipes: List<SelectedRecipeDto> = emptyList(),
    val selectedCocktails: List<SelectedCocktailDto> = emptyList(),
    val selectedWines: List<SelectedWineDto> = emptyList(),
    val mode: ShoppingListModeDto = ShoppingListModeDto.Merged,
    val mergedList: MergedShoppingListDto? = null,
    val checkedItems: Set<String> = emptySet(),
    val removedItems: Set<String> = emptySet(),
    val extraItems: List<ExtraItemDto> = emptyList(),
    val isEditingRecipes: Boolean = false,
    val isEditingCocktails: Boolean = false,
    val isEditingWines: Boolean = false,
    val isLoading: Boolean = true,
    val error: UiText? = null,
)
