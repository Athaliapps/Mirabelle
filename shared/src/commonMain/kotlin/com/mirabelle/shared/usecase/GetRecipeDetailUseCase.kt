package com.mirabelle.shared.usecase

import com.mirabelle.shared.dto.RecipeDto
import com.mirabelle.shared.repository.RecipeRepository

class GetRecipeDetailUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(id: String): RecipeDto {
        return repository.getRecipeById(id)
    }
}
