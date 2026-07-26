package com.mirabelle.shared.usecase

import com.mirabelle.shared.repository.RecipeRepository

class MergeIngredientsUseCase(private val repository: RecipeRepository) {
    suspend operator fun invoke(sourceId: String, targetId: String) =
        repository.mergeIngredients(sourceId = sourceId, targetId = targetId)
}
