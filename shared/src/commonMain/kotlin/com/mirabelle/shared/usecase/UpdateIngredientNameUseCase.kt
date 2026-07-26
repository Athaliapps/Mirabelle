package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class UpdateIngredientNameUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(id: String, name: String) =
        repository.updateIngredientName(id, name)
}
