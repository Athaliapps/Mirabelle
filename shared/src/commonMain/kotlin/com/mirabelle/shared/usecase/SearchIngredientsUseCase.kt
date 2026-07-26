package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.IngredientDto
import com.mirabelle.shared.repository.RecipeRepository

class SearchIngredientsUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(query: String? = null): List<IngredientDto> {
        return repository.searchIngredients(query)
    }
}
