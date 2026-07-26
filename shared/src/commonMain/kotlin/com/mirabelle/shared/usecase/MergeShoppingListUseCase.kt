package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.MergedShoppingListDto
import com.mirabelle.shared.dto.SelectedCocktailDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.repository.ShoppingRepository

class MergeShoppingListUseCase(private val repository: ShoppingRepository) {
    suspend operator fun invoke(
        recipes: List<SelectedRecipeDto>,
        cocktails: List<SelectedCocktailDto> = emptyList(),
        wines: List<SelectedWineDto> = emptyList(),
    ): MergedShoppingListDto {
        return repository.mergeSelections(recipes = recipes, cocktails = cocktails, wines = wines)
    }
}
