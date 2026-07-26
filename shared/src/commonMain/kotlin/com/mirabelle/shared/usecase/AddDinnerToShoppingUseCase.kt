package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.DinnerDto
import com.mirabelle.shared.dto.DrinkDto
import com.mirabelle.shared.dto.ExtraItemDto
import com.mirabelle.shared.dto.SelectedRecipeDto
import com.mirabelle.shared.dto.SelectedWineDto
import com.mirabelle.shared.dto.ShoppingStateDto
import com.mirabelle.shared.repository.ShoppingRepository

class AddDinnerToShoppingUseCase(private val repository: ShoppingRepository) {
    suspend operator fun invoke(dinner: DinnerDto): ShoppingStateDto {
        val current = repository.getState()
        val targetServings = dinner.servings.coerceAtLeast(1)
        val recipeIdsFromDinner = dinner.courses.map { it.recipe.id }.toSet()
        val wineIdsFromDinner =
            dinner.courses
                .flatMap { course -> course.wines.map { it.id } + listOfNotNull(course.wine?.id) }
                .toSet()

        // Override servings for any recipe already in the list that's also in the dinner.
        val overridden =
            current.selectedRecipes.map { selection ->
                if (selection.recipeId in recipeIdsFromDinner)
                    selection.copy(servings = targetServings)
                else selection
            }

        // Append recipes from the dinner that weren't already in the list.
        val existingIds = overridden.map { it.recipeId }.toSet()
        val additions =
            recipeIdsFromDinner
                .filterNot { it in existingIds }
                .map { recipeId ->
                    SelectedRecipeDto(recipeId = recipeId, servings = targetServings)
                }

        val selectedRecipes = overridden + additions
        val existingWineIds = current.selectedWines.map { it.wineId }.toSet()
        val selectedWines =
            current.selectedWines +
                wineIdsFromDinner
                    .filterNot { it in existingWineIds }
                    .map { wineId -> SelectedWineDto(wineId = wineId, bottles = 1) }
        val existingExtraNames = current.extraItems.map { it.name.trim().lowercase() }.toSet()
        val extraNames =
            dinner.freeItems.map { it.name.trim() } +
                dinner.courses.flatMap { course -> course.drinks.map { it.shoppingName() } }
        val freeExtras =
            extraNames
                .filter { it.isNotBlank() }
                .distinctBy { it.lowercase() }
                .filterNot { it.lowercase() in existingExtraNames }
                .map { ExtraItemDto(name = it) }

        return repository.saveState(
            current.copy(
                selectedRecipes = selectedRecipes,
                selectedWines = selectedWines,
                extraItems = current.extraItems + freeExtras,
            )
        )
    }

    private fun DrinkDto.shoppingName(): String =
        listOf(name.trim(), producer.trim()).filter { it.isNotBlank() }.joinToString(" · ")
}
