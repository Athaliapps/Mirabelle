package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class DeleteRecipeUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(id: String) = repository.deleteRecipe(id)
}
