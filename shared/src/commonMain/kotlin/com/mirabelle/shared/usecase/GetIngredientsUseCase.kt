package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class GetIngredientsUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke() = repository.searchIngredients(query = null)
}
