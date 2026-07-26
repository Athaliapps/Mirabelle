package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.repository.RecipeRepository

class GetRecipesUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(query: String? = null): List<RecipeDto> {
        return repository.getRecipes(query)
    }
}
