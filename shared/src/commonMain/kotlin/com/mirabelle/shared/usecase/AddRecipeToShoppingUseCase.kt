package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.repository.ShoppingRepository

class AddRecipeToShoppingUseCase(private val repository: ShoppingRepository) {
    suspend operator fun invoke(recipe: RecipeDto, servings: Int) {
        val current = repository.getState()
        val targetServings = servings.coerceAtLeast(1)
        val existing = current.selectedRecipes.map { it.recipeId }.toSet()
        val selectedRecipes =
            if (recipe.id in existing) {
                current.selectedRecipes.map { selection ->
                    if (selection.recipeId == recipe.id) selection.copy(servings = targetServings)
                    else selection
                }
            } else {
                current.selectedRecipes +
                    SelectedRecipeDto(recipeId = recipe.id, servings = targetServings)
            }

        repository.saveState(current.copy(selectedRecipes = selectedRecipes))
    }
}
