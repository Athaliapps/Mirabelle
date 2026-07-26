package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class ImportRecipeUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(url: String) = repository.importRecipe(url)
}
